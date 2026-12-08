package ar.ezpes.tvlevel;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.media.audiofx.DynamicsProcessing;
import android.media.audiofx.Visualizer;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.util.Log;

/**
 * Owns the global effect and the automatic gain control.
 *
 * The effect is DynamicsProcessing on audio session 0 (the device output mix), so every app that
 * plays through Android goes through it — the TV's own apps included. A foreground service keeps the
 * process (and with it the effect, which lives inside audioserver but dies with its owner) alive
 * while the owner watches something else.
 *
 * On top of the platform's fixed thresholds there is a slow closed loop: a Visualizer reads the
 * output mix, and the controller trims the chain's input gain towards a target. That is the
 * long-term levelling a compressor alone cannot do — a quiet channel and a loud advert end up at the
 * same place — and because the trim sits before the compressors and the limiter, the ceiling still
 * holds.
 */
public final class LevelerService extends Service {

    private static final String TAG = "TVLevel";
    private static final String CHANNEL_ID = "tvlevel";
    private static final int NOTIFICATION_ID = 51;

    public static final String ACTION_START = "ar.ezpes.tvlevel.START";
    public static final String ACTION_STOP = "ar.ezpes.tvlevel.STOP";
    public static final String ACTION_BYPASS = "ar.ezpes.tvlevel.BYPASS";
    public static final String ACTION_FLOATING = "ar.ezpes.tvlevel.FLOATING";
    public static final String EXTRA_PROFILE = "profile";

    static final String PREFS = "tvlevel";
    static final String KEY_RUNNING = "running";
    static final String KEY_PROFILE = "profile";
    static final String KEY_TARGET = "target_db";
    static final String KEY_BOOT = "start_on_boot";

    /** Read by the activity; the service is the only writer. */
    static volatile boolean running;
    static volatile boolean bypassed;
    static volatile String profile = Profiles.IDS[0];
    static volatile String status = "Detenido";
    static volatile float rmsDb = -70f;
    static volatile float peakDb = -70f;
    static volatile float agcTrimDb = 0f;
    static volatile boolean agcActive;

    static volatile LevelerService instance;
    private final android.os.Handler mainHandler =
            new android.os.Handler(android.os.Looper.getMainLooper());
    private DynamicsProcessing processor;
    private Visualizer visualizer;
    private Thread agcThread;
    private volatile boolean agcRunning;
    private volatile long lastAudioMs;

    public DynamicsProcessing getProcessor() { return processor; }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        WebMonitorServer.start();
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID, "Procesador de audio", NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(ch);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? null : intent.getAction();

        // Actions that just toggle state on an already-running service don't need startForeground.
        if (ACTION_BYPASS.equals(action)) {
            toggleBypass();
            return START_STICKY;
        }
        if (ACTION_FLOATING.equals(action)) {
            showFloating();
            return START_STICKY;
        }
        if (ACTION_STOP.equals(action)) {
            stopEverything();
            return START_NOT_STICKY;
        }

        // Real start: activate a profile (first boot, or explicit profile change).
        // Only call startForeground if not already running.
        if (!running) {
            startForeground(NOTIFICATION_ID, notification("Procesando audio de la TV"));
        }
        String wanted = intent == null ? null : intent.getStringExtra(EXTRA_PROFILE);
        if (wanted == null) {
            wanted = prefs().getString(KEY_PROFILE, Profiles.IDS[0]);
        }
        activate(wanted);
        return START_STICKY;
    }

    // ---------------------------------------------------------------- effect

    /** Called by the accessibility service when the learned button is pressed. */
    static void togglePanelFromAccessibility() {
        LevelerService s = instance;
        if (s != null) {
            s.mainHandler.post(s::toggleFloating);
        }
    }

    private void toggleFloating() {
        Log.i(TAG, "toggleFloating, visible=" + (floating != null));
        if (floating != null) {
            hideFloating();
        } else {
            showFloating();
        }
    }

    private void activate(String profileId) {
        profile = profileId;
        bypassed = false;
        float trim = Profiles.profileTrim(profileId);
        try {
            release();
            DynamicsProcessing.Config config = Profiles.build(profileId, trim);
            processor = new DynamicsProcessing(0, 0, config);
            processor.setEnabled(true);
            running = true;
            status = "Activo · " + Profiles.name(profileId) + " · sesión 0";
            prefs().edit().putBoolean(KEY_RUNNING, true).putString(KEY_PROFILE, profileId).apply();
            startAgc();
            updateNotification("Activo · " + Profiles.name(profileId));
            Log.i(TAG, "effect attached: " + profileId + " trim=" + trim);
        } catch (Throwable t) {
            release();
            running = false;
            status = "No disponible · " + t.getClass().getSimpleName()
                    + (t.getMessage() == null ? "" : ": " + t.getMessage());
            updateNotification("No se pudo activar el efecto");
            Log.e(TAG, "attach failed", t);
        }
    }

    private void toggleBypass() {
        if (processor == null) {
            activate(profile);
            return;
        }
        try {
            bypassed = !bypassed;
            processor.setEnabled(!bypassed);
            status = bypassed ? "Bypass · audio sin procesar" : "Activo · " + Profiles.name(profile);
            updateNotification(bypassed ? "Bypass" : "Activo · " + Profiles.name(profile));
            updateFloating();
        } catch (Throwable t) {
            status = "Bypass falló · " + t.getClass().getSimpleName();
        }
    }

    private void release() {
        if (processor != null) {
            try {
                processor.setEnabled(false);
            } catch (Throwable ignored) {
            }
            try {
                processor.release();
            } catch (Throwable ignored) {
            }
            processor = null;
        }
    }

    private void stopEverything() {
        hideFloating();
        release();
        running = false;
        bypassed = false;
        status = "Detenido";
        prefs().edit().putBoolean(KEY_RUNNING, false).apply();
        stopForeground(true);
        stopSelf();
    }

    // ---------------------------------------------------------------- automatic gain control

    private void startAgc() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            agcActive = false;
            status = status + " · sin permiso de audio: nivelación automática apagada";
            return;
        }
        stopAgc();
        try {
            visualizer = new Visualizer(0);
            int[] range = Visualizer.getCaptureSizeRange();
            int size = range[0];  // use minimum capture size to ensure compatibility
            if (visualizer.setCaptureSize(size) != Visualizer.SUCCESS) {
                throw new IllegalStateException("capture size rechazado: " + size);
            }
            visualizer.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                @Override
                public void onWaveFormDataCapture(Visualizer v, byte[] waveform, int rate) {
                    measure(waveform);
                }

                @Override
                public void onFftDataCapture(Visualizer v, byte[] fft, int rate) {
                }
            }, 10000, true, false);
            visualizer.setEnabled(true);
            agcActive = true;
            agcRunning = true;
            agcThread = new Thread(this::agcLoop, "tvlevel-agc");
            agcThread.start();
        } catch (Throwable t) {
            agcActive = false;
            Log.w(TAG, "visualizer unavailable: " + t);
            status = status + " · medidor no disponible";
        }
    }

    private void stopAgc() {
        agcRunning = false;
        Thread t = agcThread;
        agcThread = null;
        if (t != null) {
            try {
                t.join(800);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
        if (visualizer != null) {
            try {
                visualizer.setEnabled(false);
            } catch (Throwable ignored) {
            }
            try {
                visualizer.release();
            } catch (Throwable ignored) {
            }
            visualizer = null;
        }
    }

    /** 8-bit waveform from the output mix -> RMS and peak in dBFS. */
    private void measure(byte[] waveform) {
        double sum = 0;
        int peak = 0;
        for (byte sample : waveform) {
            int v = (sample & 0xFF) - 128;
            peak = Math.max(peak, Math.abs(v));
            sum += (double) v * v;
        }
        double rms = waveform.length == 0 ? 0 : Math.sqrt(sum / waveform.length) / 128.0;
        rmsDb = (float) Math.max(-70, 20 * Math.log10(rms + 1e-6));
        peakDb = (float) Math.max(-70, 20 * Math.log10(peak / 128.0 + 1e-6));
        if (rmsDb > -55f) {
            lastAudioMs = System.currentTimeMillis();
        }
    }

    /**
     * Slow leveller targeting the user-configured level (KEY_TARGET).
     *
     * The AGC aims for the user-configured target (default -18 dBFS, adjustable from -26 to -10).
     * It maintains a slow reference of the program level (~25 s) and corrects deviations > 2.5 dB.
     * CRITICAL: AGC ONLY RAISES gain, never lowers it. This prevents "ducking" on loud spikes
     * (trailers, explosions) which was causing the volume to drop and not recover.
     * When signal is above target, AGC does nothing (limiter handles peaks).
     * Gain extra decays very slowly back to 0 over silence.
     */
    private void agcLoop() {
        float ref = 0f;
        while (agcRunning) {
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
            if (processor == null || bypassed) {
                continue;
            }
            boolean audio = System.currentTimeMillis() - lastAudioMs < 1500;
            if (!audio) {
                ref = 0f;      // forget the reference over silence
                // Slowly decay extra gain back to 0 when silent
                if (agcTrimDb > 0f) {
                    agcTrimDb = Math.max(0f, agcTrimDb - 0.1f);
                    float total = Profiles.profileTrim(profile) + agcTrimDb;
                    try {
                        processor.setInputGainbyChannel(0, total);
                        processor.setInputGainbyChannel(1, total);
                    } catch (Throwable ignored) {}
                }
                continue;
            }
            float rms = rmsDb;
            if (rms < -60f) {
                continue;
            }
            // Reference: about 25 s of program, so speech and music seasons out and only slow drift
            // is corrected.
            ref = ref == 0f ? rms : ref + (rms - ref) * 0.04f;
            // Target from user preference (KEY_TARGET, default -18 dBFS)
            int target = prefs().getInt(KEY_TARGET, -18);
            // Error is how far the reference is BELOW the target (only care if too quiet)
            float error = target - ref;
            if (error <= 2.5f) {
                // Signal is at or above target, or within deadband: do not lower gain
                // Slowly decay any extra gain back toward 0
                if (agcTrimDb > 0f) {
                    agcTrimDb = Math.max(0f, agcTrimDb - 0.05f);
                    float total = Profiles.profileTrim(profile) + agcTrimDb;
                    try {
                        processor.setInputGainbyChannel(0, total);
                        processor.setInputGainbyChannel(1, total);
                    } catch (Throwable ignored) {}
                }
                continue;
            }
            // Signal is too quiet: raise gain slowly (max +0.35 dB per 500ms)
            float step = Math.min(0.35f, error * 0.12f);
            float next = Math.min(2f, agcTrimDb + step);  // clamp to +2 dB max extra
            if (next <= agcTrimDb) {
                continue;
            }
            agcTrimDb = next;
            float total = Profiles.profileTrim(profile) + agcTrimDb;
            try {
                processor.setInputGainbyChannel(0, total);
                processor.setInputGainbyChannel(1, total);
            } catch (Throwable t) {
                Log.w(TAG, "agc set failed: " + t);
            }
            Log.i(TAG, String.format("agc rms=%.1f ref=%.1f target=%d trim=%.1f total=%.1f", rms, ref, target, agcTrimDb, total));
        }
    }

    // ---------------------------------------------------------------- meter updates for panel

    private void startMeterUpdates() {
        mainHandler.removeCallbacks(meterUpdateRunnable);
        if (floating != null) {
            floating.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                @Override
                public void onGlobalLayout() {
                    floating.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                    mainHandler.post(meterUpdateRunnable);
                }
            });
        }
    }

    private void stopMeterUpdates() {
        mainHandler.removeCallbacks(meterUpdateRunnable);
    }

    private final Runnable meterUpdateRunnable = new Runnable() {
        @Override
        public void run() {
            if (floating == null || gainFillView == null || rmsFillView == null) {
                mainHandler.postDelayed(this, 100);
                return;
            }
            // Update RMS fill: map -70..0 dBFS to width
            float rms = Math.max(-70f, Math.min(0f, rmsDb));
            int rmsPercent = (int) ((rms + 70f) * 100f / 70f);
            float peak = Math.max(-70f, Math.min(0f, peakDb));
            int peakPercent = (int) ((peak + 70f) * 100f / 70f);

            // Update Gain Reduction fill (estimate):
            // Only show GR when there's actual audio above threshold
            int grPercent = 0;
            if (rmsDb > -60f) {
                float totalGain = Profiles.profileTrim(profile) + agcTrimDb;
                int target = prefs().getInt(KEY_TARGET, -18);
                float ref = rmsDb > -60f ? rmsDb : 0f;
                float aboveTarget = Math.max(0f, ref - target);
                float grDb = Math.min(20f, aboveTarget * 1.5f + Math.max(0f, -totalGain));
                grPercent = (int) (grDb * 100f / 20f);
            }

            // Get container width to calculate pixel width
            ViewGroup gainContainer = (ViewGroup) gainFillView.getParent();
            ViewGroup rmsContainer = (ViewGroup) rmsFillView.getParent();
            if (gainContainer != null && rmsContainer != null) {
                int gainWidth = gainContainer.getWidth();
                int rmsWidth = rmsContainer.getWidth();
                android.util.Log.d("TVLevel", "meter update: gainW=" + gainWidth + " rmsW=" + rmsWidth + " gr%=" + grPercent + " rms%=" + rmsPercent);
                if (gainWidth > 0 && rmsWidth > 0) {
                    // Set fill widths based on percentage (FrameLayout.LayoutParams)
                    android.widget.FrameLayout.LayoutParams gainLp = (android.widget.FrameLayout.LayoutParams) gainFillView.getLayoutParams();
                    gainLp.width = gainWidth * grPercent / 100;
                    gainFillView.setLayoutParams(gainLp);
                    gainFillView.requestLayout();

                    android.widget.FrameLayout.LayoutParams rmsLp = (android.widget.FrameLayout.LayoutParams) rmsFillView.getLayoutParams();
                    rmsLp.width = rmsWidth * rmsPercent / 100;
                    rmsFillView.setLayoutParams(rmsLp);
                    rmsFillView.requestLayout();

                    android.widget.FrameLayout.LayoutParams peakLp = (android.widget.FrameLayout.LayoutParams) peakFillView.getLayoutParams();
                    peakLp.width = rmsWidth * Math.max(rmsPercent, peakPercent) / 100;
                    peakFillView.setLayoutParams(peakLp);
                    peakFillView.requestLayout();
                } else {
                    android.util.Log.d("TVLevel", "meter update: container width still 0, retrying");
                }
            }

            // AGC status label
            if (agcStatusLbl != null) {
                if (bypassed) {
                    agcStatusLbl.setText("AGC: OFF");
                } else if (agcActive) {
                    if (Math.abs(agcTrimDb) > 0.5f) {
                        agcStatusLbl.setText(agcTrimDb > 0 ? "AGC: ▲" : "AGC: ▼");
                    } else {
                        agcStatusLbl.setText("AGC: —");
                    }
                } else {
                    agcStatusLbl.setText("AGC: N/A");
                }
            }

            mainHandler.postDelayed(this, 100);
        }
    };

    // ---------------------------------------------------------------- floating control

    private WindowManager wm;
    private View floating;
    private TextView floatingStatus;
    private TextView floatingTarget;
    private View gainFillView;
    private View rmsFillView;
    private View peakFillView;
    private TextView agcStatusLbl;
    private static final long PANEL_TIMEOUT_MS = 0;   // 0 = never auto-hide
    private final Runnable autoHide = this::hideFloating;

    private android.graphics.drawable.GradientDrawable createPillBackground() {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(0xFF00C896);  // teal accent
        d.setCornerRadius(dp(20));
        return d;
    }

    private void showFloating() {
        if (!Settings.canDrawOverlays(this)) {
            status = status + " · falta 'Mostrar sobre otras apps' para el control flotante";
            return;
        }
        if (floating != null) {
            updateFloating();
            return;
        }
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);

        // Compact modern panel
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(createPanelBackground());
        panel.setPadding(dp(10), dp(8), dp(10), dp(8));
        panel.setFocusable(true);
        panel.setFocusableInTouchMode(true);
        panel.setDescendantFocusability(android.view.ViewGroup.FOCUS_AFTER_DESCENDANTS);
        panel.setOnKeyListener((v, keyCode, event) -> {
            resetPanelTimer();
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK
                    && event.getAction() == android.view.KeyEvent.ACTION_UP) {
                hideFloating();
                return true;
            }
            return false;
        });

        // Header: status pill (compact)
        floatingStatus = new TextView(this);
        floatingStatus.setTextColor(0xFFFFFFFF);
        floatingStatus.setTextSize(11);
        floatingStatus.setTypeface(null, android.graphics.Typeface.BOLD);
        floatingStatus.setGravity(android.view.Gravity.CENTER);
        floatingStatus.setPadding(dp(8), dp(4), dp(8), dp(4));
        floatingStatus.setBackground(createPillBackground());
        LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        statusLp.gravity = android.view.Gravity.CENTER_HORIZONTAL;
        statusLp.bottomMargin = dp(6);
        panel.addView(floatingStatus, statusLp);

        // Meters section: Gain Reduction + RMS level - simple colored Views for overlay reliability
        android.graphics.drawable.GradientDrawable trackBg = new android.graphics.drawable.GradientDrawable();
        trackBg.setColor(0xFF2A2F35);
        trackBg.setCornerRadius(dp(4));

        // Compression meter (red)
        TextView gainLbl = new TextView(this);
        gainLbl.setTextColor(0xFF888888);
        gainLbl.setTextSize(9);
        gainLbl.setGravity(android.view.Gravity.CENTER);
        gainLbl.setText("Compresión");

        View gainTrack = new View(this);
        gainTrack.setBackground(trackBg);
        gainTrack.setMinimumHeight(dp(14));
        gainTrack.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(14)));

        View gainFill = new View(this);
        android.graphics.drawable.GradientDrawable fillRed = new android.graphics.drawable.GradientDrawable();
        fillRed.setColor(0xFFFF4444);
        fillRed.setCornerRadius(dp(4));
        gainFill.setBackground(fillRed);
        gainFill.setMinimumHeight(dp(14));
        gainFill.setLayoutParams(new FrameLayout.LayoutParams(dp(90), dp(14), Gravity.LEFT | Gravity.CENTER_VERTICAL));

        // RMS meter (teal) with peak indicator
        TextView rmsLbl = new TextView(this);
        rmsLbl.setTextColor(0xFF888888);
        rmsLbl.setTextSize(9);
        rmsLbl.setGravity(android.view.Gravity.CENTER);
        rmsLbl.setText("Nivel");

        View rmsTrack = new View(this);
        rmsTrack.setBackground(trackBg);
        rmsTrack.setMinimumHeight(dp(14));
        rmsTrack.setLayoutParams(new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(14)));

        View rmsFill = new View(this);
        android.graphics.drawable.GradientDrawable fillTeal = new android.graphics.drawable.GradientDrawable();
        fillTeal.setColor(0xFF00C896);
        fillTeal.setCornerRadius(dp(4));
        rmsFill.setBackground(fillTeal);
        rmsFill.setMinimumHeight(dp(14));
        rmsFill.setLayoutParams(new FrameLayout.LayoutParams(dp(90), dp(14), Gravity.LEFT | Gravity.CENTER_VERTICAL));

        View peakFill = new View(this);
        android.graphics.drawable.GradientDrawable fillGray = new android.graphics.drawable.GradientDrawable();
        fillGray.setColor(0xFF888888);
        fillGray.setCornerRadius(dp(4));
        peakFill.setBackground(fillGray);
        peakFill.setMinimumHeight(dp(14));
        peakFill.setLayoutParams(new FrameLayout.LayoutParams(dp(90), dp(14), Gravity.LEFT | Gravity.CENTER_VERTICAL));

        // AGC status indicator
        TextView agcLbl = new TextView(this);
        agcLbl.setTextColor(0xFF888888);
        agcLbl.setTextSize(9);
        agcLbl.setGravity(android.view.Gravity.CENTER);
        agcLbl.setText("AGC: —");
        LinearLayout agcRow = new LinearLayout(this);
        agcRow.setOrientation(LinearLayout.HORIZONTAL);
        agcRow.setGravity(android.view.Gravity.CENTER);
        agcRow.setPadding(dp(0), dp(4), dp(0), dp(0));
        agcRow.addView(agcLbl, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(18)));

        // Stack: gain track contains gain fill; rms track contains rms fill + peak fill
        FrameLayout gainContainer = new FrameLayout(this);
        gainContainer.setMinimumWidth(dp(180));
        gainContainer.addView(gainTrack);
        gainContainer.addView(gainFill);
        gainFill.bringToFront();
        FrameLayout rmsContainer = new FrameLayout(this);
        rmsContainer.setMinimumWidth(dp(180));
        rmsContainer.addView(rmsTrack);
        rmsContainer.addView(rmsFill);
        rmsContainer.addView(peakFill);
        rmsFill.bringToFront();
        peakFill.bringToFront();

        LinearLayout meters = new LinearLayout(this);
        meters.setOrientation(LinearLayout.VERTICAL);
        meters.setPadding(dp(4), dp(4), dp(4), dp(4));
        LinearLayout.LayoutParams metersLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f);
        metersLp.setMargins(dp(2), 0, dp(2), 0);
        panel.addView(meters, metersLp);

        LinearLayout gainRowWrap = new LinearLayout(this);
        gainRowWrap.setOrientation(LinearLayout.HORIZONTAL);
        gainRowWrap.setGravity(android.view.Gravity.CENTER_VERTICAL);
        gainRowWrap.setWeightSum(3f);
        gainRowWrap.addView(gainLbl, new LinearLayout.LayoutParams(0, dp(20), 1f));
        gainRowWrap.addView(gainContainer, new LinearLayout.LayoutParams(dp(180), dp(20)));
        meters.addView(gainRowWrap);

        LinearLayout rmsRowWrap = new LinearLayout(this);
        rmsRowWrap.setOrientation(LinearLayout.HORIZONTAL);
        rmsRowWrap.setGravity(android.view.Gravity.CENTER_VERTICAL);
        rmsRowWrap.setWeightSum(3f);
        rmsRowWrap.addView(rmsLbl, new LinearLayout.LayoutParams(0, dp(20), 1f));
        rmsRowWrap.addView(rmsContainer, new LinearLayout.LayoutParams(dp(180), dp(20)));
        meters.addView(rmsRowWrap);

        meters.addView(agcRow);

        gainFillView = gainFill;
        rmsFillView = rmsFill;
        peakFillView = peakFill;
        agcStatusLbl = agcLbl;

        // Main row: Profile | Target (wider) | A/B  -- weightSum=4 gives target 50% width
        LinearLayout mainRow = new LinearLayout(this);
        mainRow.setOrientation(LinearLayout.HORIZONTAL);
        mainRow.setGravity(Gravity.CENTER_VERTICAL);
        mainRow.setWeightSum(4f);

        // Profile button (weight 1)
        Button profileBtn = createModernButton("Perfil", this::cycleProfile);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(36), 1f);
        lp.setMargins(dp(2), 0, dp(2), 0);
        mainRow.addView(profileBtn, lp);

        // Target level control (weight 2 = double width)
        LinearLayout targetWrap = new LinearLayout(this);
        targetWrap.setOrientation(LinearLayout.HORIZONTAL);
        targetWrap.setGravity(Gravity.CENTER_VERTICAL);

        Button minusBtn = createModernButton("−", () -> nudgeTarget(-1));
        minusBtn.setTag("minus");
        LinearLayout.LayoutParams minusLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        targetWrap.addView(minusBtn, minusLp);

        floatingTarget = new TextView(this);
        floatingTarget.setTextColor(0xFFFFFFFF);
        floatingTarget.setTextSize(13);
        floatingTarget.setTypeface(null, android.graphics.Typeface.BOLD);
        floatingTarget.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams targetLp = new LinearLayout.LayoutParams(0, dp(36), 1f);
        targetLp.setMargins(dp(4), 0, dp(4), 0);
        targetWrap.addView(floatingTarget, targetLp);

        Button plusBtn = createModernButton("+", () -> nudgeTarget(+1));
        plusBtn.setTag("plus");
        LinearLayout.LayoutParams plusLp = new LinearLayout.LayoutParams(dp(36), dp(36));
        targetWrap.addView(plusBtn, plusLp);

        LinearLayout.LayoutParams targetWrapLp = new LinearLayout.LayoutParams(0, dp(36), 2f);
        targetWrapLp.setMargins(dp(2), 0, dp(2), 0);
        mainRow.addView(targetWrap, targetWrapLp);

        // A/B Bypass button (weight 1)
        Button bypassBtn = createModernButton(bypassed ? "ON" : "OFF", this::toggleBypass);
        bypassBtn.setTag("bypass");
        LinearLayout.LayoutParams bypassLp = new LinearLayout.LayoutParams(0, dp(36), 1f);
        bypassLp.setMargins(dp(2), 0, dp(2), 0);
        mainRow.addView(bypassBtn, bypassLp);

        panel.addView(mainRow);

        // Hide button (compact)
        Button hideBtn = createModernButton("Ocultar", this::hideFloating);
        hideBtn.setAlpha(0.7f);
        LinearLayout.LayoutParams hideLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(32));
        hideLp.topMargin = dp(4);
        panel.addView(hideBtn, hideLp);

        WindowManager.LayoutParams wlp = new WindowManager.LayoutParams(
                dp(320),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        wlp.gravity = Gravity.TOP | Gravity.END;
        wlp.x = dp(12);
        wlp.y = dp(36);
        floating = panel;
        try {
            wm.addView(floating, wlp);
            updateFloating();
            resetPanelTimer();
            panel.requestFocus();
            focusFirst(panel);
            startMeterUpdates();
            Log.i(TAG, "panel shown, focus=" + (panel.findFocus() != null));
        } catch (Throwable t) {
            floating = null;
            status = status + " · no se pudo mostrar el control";
            Log.w(TAG, "overlay failed: " + t);
        }
    }

    private android.graphics.drawable.GradientDrawable createPanelBackground() {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(0xF01A1F2E);  // dark slate with 94% opacity
        d.setCornerRadius(dp(16));
        d.setStroke(dp(1), 0x30FFFFFF);  // subtle white border
        // Shadow via layer (elevation not reliable on overlay)
        return d;
    }

    private Button createModernButton(String text, Runnable action) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(11);
        b.setTextColor(0xFFFFFFFF);
        b.setTypeface(null, android.graphics.Typeface.BOLD);
        b.setFocusable(true);
        b.setFocusableInTouchMode(true);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(dp(6), 0, dp(6), 0);
        b.setBackground(createButtonBackground());
        b.setOnFocusChangeListener((v, hasFocus) -> {
            android.graphics.drawable.GradientDrawable bg = (android.graphics.drawable.GradientDrawable) v.getBackground();
            if (hasFocus) {
                bg.setColor(0xFF00C896);  // teal accent
                ((Button) v).setTextColor(0xFF0B0B0D);
            } else {
                bg.setColor(0xFF2A2F35);
                ((Button) v).setTextColor(0xFFFFFFFF);
            }
        });
        b.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK
                    && event.getAction() == android.view.KeyEvent.ACTION_UP) {
                hideFloating();
                return true;
            }
            return false;
        });
        b.setOnClickListener(v -> {
            action.run();
            updateFloating();
            resetPanelTimer();
        });
        return b;
    }

    private android.graphics.drawable.GradientDrawable createButtonBackground() {
        android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
        d.setColor(0xFF2A2F35);
        d.setCornerRadius(dp(8));
        return d;
    }

    /** Creates a horizontal progress drawable with visible track and colored progress. */
    private android.graphics.drawable.LayerDrawable createProgressDrawable(int progressColor, android.graphics.drawable.Drawable trackBg) {
        android.graphics.drawable.ShapeDrawable progress = new android.graphics.drawable.ShapeDrawable(new android.graphics.drawable.shapes.RoundRectShape(new float[]{4,4,4,4,4,4,4,4}, null, null));
        progress.getPaint().setColor(progressColor);
        android.graphics.drawable.LayerDrawable ld = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{
            trackBg,  // background track
            new android.graphics.drawable.ClipDrawable(progress, android.view.Gravity.LEFT, android.graphics.drawable.ClipDrawable.HORIZONTAL)
        });
        ld.setId(0, android.R.id.background);
        ld.setId(1, android.R.id.progress);
        return ld;
    }

    private void resetPanelTimer() {
        mainHandler.removeCallbacks(autoHide);
        if (PANEL_TIMEOUT_MS > 0) {
            mainHandler.postDelayed(autoHide, PANEL_TIMEOUT_MS);
        }
    }

    private void focusFirst(android.view.ViewGroup group) {
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof Button) {
                child.requestFocus();
                return;
            }
            if (child instanceof android.view.ViewGroup
                    && ((android.view.ViewGroup) child).requestFocus()) {
                return;
            }
        }
    }

    private void nudgeTarget(int delta) {
        int current = prefs().getInt(KEY_TARGET, -18);
        int next = Math.max(-26, Math.min(-10, current + delta));
        if (next == current) return;
        prefs().edit().putInt(KEY_TARGET, next).apply();
        updateFloating();
    }

    private void updateFloating() {
        if (floatingStatus != null) {
            floatingStatus.setText((bypassed ? "BYPASS" : "ACTIVO") + "  ·  " + Profiles.name(profile));
        }
        if (floatingTarget != null) {
            floatingTarget.setText(prefs().getInt(KEY_TARGET, -18) + " dB");
        }
        // Update bypass button text if present
        if (floating != null) {
            View bypassView = findViewByTag(floating, "bypass");
            if (bypassView instanceof Button) {
                ((Button) bypassView).setText(bypassed ? "ON" : "OFF");
            }
        }
    }

    private View findViewByTag(View root, String tag) {
        if (root == null) return null;
        if (tag.equals(root.getTag())) return root;
        if (root instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findViewByTag(group.getChildAt(i), tag);
                if (found != null) return found;
            }
        }
        return null;
    }

    private void hideFloating() {
        mainHandler.removeCallbacks(autoHide);
        stopMeterUpdates();
        if (floating != null && wm != null) {
            try {
                wm.removeView(floating);
            } catch (Throwable ignored) {
            }
        }
        floating = null;
        floatingStatus = null;
        floatingTarget = null;
        gainFillView = null;
        rmsFillView = null;
        peakFillView = null;
        agcStatusLbl = null;
    }

    private void cycleProfile() {
        int index = 0;
        for (int i = 0; i < Profiles.IDS.length; i++) {
            if (Profiles.IDS[i].equals(profile)) {
                index = i;
            }
        }
        activate(Profiles.IDS[(index + 1) % Profiles.IDS.length]);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    // ---------------------------------------------------------------- notification

    private Notification notification(String text) {
        Intent open = new Intent(this, MainActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) {
            flags |= PendingIntent.FLAG_IMMUTABLE;
        }
        Notification.Builder b = new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(text)
                .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
                .setContentIntent(PendingIntent.getActivity(this, 0, open, flags))
                .setOngoing(true)
                .addAction(0, "Bypass",
                        PendingIntent.getService(this, 1,
                                new Intent(this, LevelerService.class).setAction(ACTION_BYPASS), flags))
                .addAction(0, "Control",
                        PendingIntent.getService(this, 3,
                                new Intent(this, LevelerService.class).setAction(ACTION_FLOATING), flags))
                .addAction(0, "Detener",
                        PendingIntent.getService(this, 2,
                                new Intent(this, LevelerService.class).setAction(ACTION_STOP), flags));
        return b.build();
    }

    private void updateNotification(String text) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.notify(NOTIFICATION_ID, notification(text));
        }
    }

    private android.content.SharedPreferences prefs() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    @Override
    public void onDestroy() {
        if (instance == this) {
            instance = null;
        }
        WebMonitorServer.stop();
        hideFloating();
        release();
        running = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
