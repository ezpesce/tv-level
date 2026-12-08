package ar.ezpes.tvlevel;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Button;
import android.widget.TextView;

/**
 * One screen, three choices, one knob.
 *
 * The previous build spread six profiles, five sliders, an advanced panel and a floating control
 * across the TV; here the owner picks a character, sets how loud the levelling should land, and
 * compares with bypass. Everything else is a number in Profiles.
 */
public class MainActivity extends Activity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView status;
    private TextView target;
    private MeterView meter;
    private Button bypass;
    private Button[] profileButtons;

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            refresh();
            handler.postDelayed(this, 400);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        status = findViewById(R.id.status);
        target = findViewById(R.id.target);
        meter = findViewById(R.id.meter);
        bypass = findViewById(R.id.bypass);
        profileButtons = new Button[]{
                findViewById(R.id.p1), findViewById(R.id.p2), findViewById(R.id.p3)};

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
        }

        // Solicitar permiso para dibujar sobre otras apps (panel flotante)
        final int OVERLAY_PERMISSION_REQUEST = 42;
        if (!Settings.canDrawOverlays(this)) {
            new AlertDialog.Builder(this)
                    .setTitle("Permiso requerido")
                    .setMessage("El panel flotante necesita permiso para 'Dibujar sobre otras apps'.\n\n" +
                                "Presiona Aceptar para ir a configuración y activarlo.")
                    .setPositiveButton("Aceptar", (d, w) -> {
                        Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + getPackageName()));
                        startActivityForResult(intent, OVERLAY_PERMISSION_REQUEST);
                    })
                    .setNegativeButton("Luego", null)
                    .show();
        }

        for (int i = 0; i < Profiles.IDS.length; i++) {
            final String id = Profiles.IDS[i];
            profileButtons[i].setText(Profiles.NAMES[i]);
            profileButtons[i].setOnClickListener(v -> start(LevelerService.ACTION_START, id));
        }

        findViewById(R.id.minus).setOnClickListener(v -> nudgeTarget(-1));
        findViewById(R.id.plus).setOnClickListener(v -> nudgeTarget(+1));
        bypass.setOnClickListener(v -> start(LevelerService.ACTION_BYPASS, null));
        findViewById(R.id.floating).setOnClickListener(v -> start(LevelerService.ACTION_FLOATING, null));

        findViewById(R.id.learn).setOnClickListener(v -> {
            if (!RecallAccessibilityService.isConnected()) {
                status.setText(R.string.need_accessibility);
                // Straight to the screen that fixes it.
                try {
                    startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS));
                } catch (Throwable ignored) {
                }
                return;
            }
            RecallAccessibilityService.startLearning();
            status.setText(R.string.press_button);
        });
        findViewById(R.id.panel).setOnClickListener(v ->
                LevelerService.togglePanelFromAccessibility());
        findViewById(R.id.stop).setOnClickListener(v -> start(LevelerService.ACTION_STOP, null));

        // `--ei low/mid/high <tenths>` sets the zone compressors straight from adb (testing).
        android.content.Intent in = getIntent();
        if (in != null && (in.hasExtra("low") || in.hasExtra("mid") || in.hasExtra("high"))) {
            android.content.SharedPreferences p = prefs();
            if (in.hasExtra("low")) p.edit().putInt("comp_low", in.getIntExtra("low", 0)).apply();
            if (in.hasExtra("mid")) p.edit().putInt("comp_mid", in.getIntExtra("mid", 0)).apply();
            if (in.hasExtra("high")) p.edit().putInt("comp_high", in.getIntExtra("high", 0)).apply();
        }

        // `--es learn 1` puts the service in learning mode without touching the screen (used to
        // verify the shortcut from adb).
        if (getIntent() != null && getIntent().hasExtra("learn")
                && RecallAccessibilityService.isConnected()) {
            RecallAccessibilityService.startLearning();
            status.setText(R.string.press_button);
        }

        // Opening the app is what starts it: no hidden state to discover.
        // A profile passed on the intent (adb --es profile dialog, or the tile) is applied even when the
        // service is already running, so switching profiles does not require a restart.
        String wanted = in == null ? null : in.getStringExtra(LevelerService.EXTRA_PROFILE);
        if (wanted != null) {
            prefs().edit().putString(LevelerService.KEY_PROFILE, wanted).apply();
        }
        if (!LevelerService.running) {
            start(LevelerService.ACTION_START, prefs().getString(LevelerService.KEY_PROFILE, Profiles.IDS[0]));
        } else if (wanted != null) {
            start(LevelerService.ACTION_START, wanted);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            // Re-attach so the AGC and the meter can start with the permission in place.
            start(LevelerService.ACTION_START, prefs().getString(LevelerService.KEY_PROFILE, Profiles.IDS[0]));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        final int OVERLAY_PERMISSION_REQUEST = 42;
        if (requestCode == OVERLAY_PERMISSION_REQUEST) {
            if (!Settings.canDrawOverlays(this)) {
                // Usuario no concedió el permiso, podríamos mostrar un toast o volver a pedir
            }
        }
    }

    private void start(String action, String profile) {
        Intent i = new Intent(this, LevelerService.class).setAction(action);
        if (profile != null) {
            i.putExtra(LevelerService.EXTRA_PROFILE, profile);
            prefs().edit().putString(LevelerService.KEY_PROFILE, profile).apply();
        }
        startForegroundService(i);
        handler.postDelayed(this::refresh, 300);
    }

    private void nudgeTarget(int delta) {
        int value = Math.max(-26, Math.min(-10, prefs().getInt(LevelerService.KEY_TARGET, -18) + delta));
        prefs().edit().putInt(LevelerService.KEY_TARGET, value).apply();
        refresh();
    }

    private void refresh() {
        status.setText(LevelerService.status);
        meter.setLevels(LevelerService.rmsDb, LevelerService.peakDb);
        bypass.setText(LevelerService.bypassed ? R.string.resume : R.string.bypass);
        target.setText(getString(R.string.target_fmt,
                prefs().getInt(LevelerService.KEY_TARGET, -18)));

        TextView learned = findViewById(R.id.learned);
        // Read the stored values, not the service: the service may not be bound at that moment and
        // the label used to say "none" even with a button saved.
        int keyCode = prefs().getInt(RecallAccessibilityService.KEY_CODE, -1);
        int scanCode = prefs().getInt(RecallAccessibilityService.KEY_SCAN, -1);
        learned.setText(keyCode > 0
                ? getString(R.string.learned_fmt, keyCode, scanCode)
                : getString(R.string.learned_none));

        String current = LevelerService.profile;
        for (int i = 0; i < Profiles.IDS.length; i++) {
            boolean on = Profiles.IDS[i].equals(current) && LevelerService.running
                    && !LevelerService.bypassed;
            profileButtons[i].setSelected(on);
            profileButtons[i].setAlpha(on ? 1f : 0.6f);
        }
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(LevelerService.PREFS, MODE_PRIVATE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(poll);
    }

    @Override
    protected void onPause() {
        super.onPause();
        handler.removeCallbacks(poll);
    }
}
