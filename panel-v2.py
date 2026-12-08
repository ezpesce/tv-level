import pathlib, re
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/LevelerService.java")
t = p.read_text(encoding="utf-8")

start = t.index("    // ---------------------------------------------------------------- floating control")
end = t.index("    // ---------------------------------------------------------------- notification")
new_block = '''    // ---------------------------------------------------------------- floating control

    private WindowManager wm;
    private View floating;
    private TextView floatingStatus;
    private final TextView[] toneLabels = new TextView[3];
    /** The owner's tone offsets in dB: graves, medios, agudos. Persisted, applied on every profile. */
    private final float[] tone = new float[3];
    private static final String[] TONE_KEYS = {"tone_low", "tone_mid", "tone_high"};
    private static final String[] TONE_NAMES = {"Graves", "Medios", "Agudos"};
    private static final float TONE_MAX = 6f;
    private static final float TONE_STEP = 0.5f;
    private static final long PANEL_TIMEOUT_MS = 45000;
    /** Safety net: a forgotten panel must never leave the remote with nothing to control. */
    private final Runnable autoHide = this::hideFloating;

    /** Small panel over whatever is playing: A/B, profile, and the tone the owner asked to touch. */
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
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(0xF0151A20);
        panel.setPadding(dp(18), dp(12), dp(18), dp(12));
        panel.setFocusable(true);
        panel.setFocusableInTouchMode(true);
        panel.setDescendantFocusability(android.view.ViewGroup.FOCUS_AFTER_DESCENDANTS);
        panel.setOnKeyListener((v, keyCode, event) -> {
            mainHandler.removeCallbacks(autoHide);
            mainHandler.postDelayed(autoHide, PANEL_TIMEOUT_MS);
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK
                    && event.getAction() == android.view.KeyEvent.ACTION_UP) {
                hideFloating();
                return true;
            }
            return false;
        });

        TextView title = new TextView(this);
        title.setText("NIVELADOR TV");
        title.setTextColor(0xFF9AA0A6);
        title.setTextSize(10);
        panel.addView(title);

        floatingStatus = new TextView(this);
        floatingStatus.setTextColor(0xFF58D7B3);
        floatingStatus.setTextSize(12);
        floatingStatus.setPadding(0, dp(1), 0, dp(5));
        panel.addView(floatingStatus);

        LinearLayout firstRow = new LinearLayout(this);
        firstRow.setOrientation(LinearLayout.HORIZONTAL);
        firstRow.addView(smallButton("Bypass · A/B", this::toggleBypass), weight());
        firstRow.addView(smallButton("Perfil", this::cycleProfile), weight());
        panel.addView(firstRow);

        for (int i = 0; i < 3; i++) {
            panel.addView(toneRow(i));
        }

        panel.addView(smallButton("Ocultar", this::hideFloating), matchWidth());

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                dp(330),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.x = dp(18);
        lp.y = dp(40);
        floating = panel;
        try {
            wm.addView(floating, lp);
            updateFloating();
            mainHandler.removeCallbacks(autoHide);
            mainHandler.postDelayed(autoHide, PANEL_TIMEOUT_MS);
            panel.requestFocus();
            focusFirst(panel);
            Log.i(TAG, "panel shown, focus=" + (panel.findFocus() != null));
        } catch (Throwable t) {
            floating = null;
            status = status + " · no se pudo mostrar el control";
            Log.w(TAG, "overlay failed: " + t);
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

    /** Label + value on the left, minus and plus on the right, for one tone zone. */
    private View toneRow(int index) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(2), 0, dp(2));

        TextView label = new TextView(this);
        label.setTextColor(0xFFE8EAED);
        label.setTextSize(13);
        toneLabels[index] = label;
        row.addView(label, weight());

        row.addView(smallButton("−", () -> nudgeTone(index, -TONE_STEP)), fixed(dp(46)));
        row.addView(smallButton("+", () -> nudgeTone(index, TONE_STEP)), fixed(dp(46)));
        updateToneLabel(index);
        return row;
    }

    private void nudgeTone(int index, float delta) {
        float next = Math.max(-TONE_MAX, Math.min(TONE_MAX, tone[index] + delta));
        if (next == tone[index]) {
            return;
        }
        tone[index] = next;
        prefs().edit().putInt(TONE_KEYS[index], Math.round(next * 10)).apply();
        updateToneLabel(index);
        applyTone();
    }

    private void updateToneLabel(int index) {
        TextView label = toneLabels[index];
        if (label != null) {
            label.setText(TONE_NAMES[index] + "  " + String.format(java.util.Locale.US, "%+.1f", tone[index]));
        }
    }

    /** Pushes the profile's EQ plus the owner's offsets into the live effect. */
    private void applyTone() {
        if (processor == null) {
            return;
        }
        float[] base = Profiles.eqGains(profile);
        try {
            for (int channel = 0; channel < 2; channel++) {
                for (int band = 0; band < Profiles.EQ_CUTOFFS.length; band++) {
                    float gain = base[band] + toneForBand(band);
                    processor.setPreEqBandByChannelIndex(channel, band, new DynamicsProcessing.EqBand(
                            true, Profiles.EQ_CUTOFFS[band], gain));
                }
            }
        } catch (Throwable t) {
            Log.w(TAG, "tone apply failed: " + t);
        }
    }

    /** Band 0 is graves; 1 and 2 are medios; 3 and 4 are agudos. */
    private float toneForBand(int band) {
        if (band == 0) {
            return tone[0];
        }
        if (band == 1 || band == 2) {
            return tone[1];
        }
        return tone[2];
    }

    private void loadTone() {
        for (int i = 0; i < 3; i++) {
            tone[i] = prefs().getInt(TONE_KEYS[i], 0) / 10f;
        }
    }

    private Button smallButton(String text, Runnable action) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(12);
        b.setFocusable(true);
        b.setFocusableInTouchMode(true);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(0, 0, 0, 0);
        b.setBackgroundColor(0xFF2A2F35);
        b.setTextColor(0xFFF2F6FA);
        b.setOnFocusChangeListener((v, hasFocus) -> {
            v.setBackgroundColor(hasFocus ? 0xFF58D7B3 : 0xFF2A2F35);
            ((Button) v).setTextColor(hasFocus ? 0xFF0B0B0D : 0xFFF2F6FA);
        });
        b.setOnClickListener(v -> {
            action.run();
            updateFloating();
            mainHandler.removeCallbacks(autoHide);
            mainHandler.postDelayed(autoHide, PANEL_TIMEOUT_MS);
        });
        return b;
    }

    private LinearLayout.LayoutParams weight() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        lp.setMargins(dp(1), dp(1), dp(1), dp(1));
        return lp;
    }

    private LinearLayout.LayoutParams fixed(int width) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(width, dp(38));
        lp.setMargins(dp(1), dp(1), dp(1), dp(1));
        return lp;
    }

    private LinearLayout.LayoutParams matchWidth() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(38));
        lp.setMargins(dp(1), dp(4), dp(1), dp(1));
        return lp;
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

    private void updateFloating() {
        if (floatingStatus != null) {
            floatingStatus.setText((bypassed ? "BYPASS · " : "ACTIVO · ")
                    + Profiles.name(profile) + "   " + String.format(java.util.Locale.US, "%.0f dB", rmsDb));
        }
    }

    private void hideFloating() {
        mainHandler.removeCallbacks(autoHide);
        if (floating != null && wm != null) {
            try {
                wm.removeView(floating);
            } catch (Throwable ignored) {
            }
        }
        floating = null;
        floatingStatus = null;
        java.util.Arrays.fill(toneLabels, null);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

'''
t = t[:start] + new_block + t[end:]

# Load tone at startup, apply after the effect attaches, and refresh labels when the panel opens.
t = t.replace("""        NotificationManager nm = getSystemService(NotificationManager.class);""",
"""        loadTone();
        NotificationManager nm = getSystemService(NotificationManager.class);""")
t = t.replace("""            startAgc();
            updateNotification("Activo · " + Profiles.name(profileId));""",
"""            applyTone();
            startAgc();
            updateNotification("Activo · " + Profiles.name(profileId));""")
p.write_text(t, encoding="utf-8")
print("panel rewritten:", "toneRow" in t)
