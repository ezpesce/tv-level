import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/LevelerService.java")
t = p.read_text(encoding="utf-8")

start = t.index("    // ---------------------------------------------------------------- floating control")
end = t.index("    // ---------------------------------------------------------------- notification")
new_block = '''    // ---------------------------------------------------------------- floating control

    private WindowManager wm;
    private View floating;
    private TextView floatingStatus;
    private final TextView[] zoneLabels = new TextView[3];
    /**
     * How hard each zone is levelled, in dB of extra (or less) compression: graves, medios, agudos.
     * These change the band compressors at runtime, not an EQ: see applyLeveling().
     */
    private final float[] comp = new float[3];
    private static final String[] COMP_KEYS = {"comp_low", "comp_mid", "comp_high"};
    private static final String[] ZONE_NAMES = {"Graves", "Medios", "Agudos"};
    private static final float COMP_MAX = 6f;
    private static final float COMP_STEP = 0.5f;
    private static final long PANEL_TIMEOUT_MS = 45000;
    /** Safety net: a forgotten panel must never leave the remote with nothing to control. */
    private final Runnable autoHide = this::hideFloating;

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
            resetPanelTimer();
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

        panel.addView(smallButton("Bypass · A/B", this::toggleBypass), matchWidth());
        panel.addView(smallButton("Cambiar perfil", this::cycleProfile), matchWidth());

        for (int i = 0; i < 3; i++) {
            panel.addView(zoneRow(i));
        }

        panel.addView(smallButton("Ocultar", this::hideFloating), matchWidth());

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                dp(340),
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
            resetPanelTimer();
            panel.requestFocus();
            focusFirst(panel);
            Log.i(TAG, "panel shown, focus=" + (panel.findFocus() != null));
        } catch (Throwable t) {
            floating = null;
            status = status + " · no se pudo mostrar el control";
            Log.w(TAG, "overlay failed: " + t);
        }
    }

    private void resetPanelTimer() {
        mainHandler.removeCallbacks(autoHide);
        mainHandler.postDelayed(autoHide, PANEL_TIMEOUT_MS);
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

    /**
     * Label on the left ("Medios  comp +0.5"), minus and plus on the right. The value is how much
     * more (or less) that zone is levelled than the profile's default.
     */
    private View zoneRow(int index) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(2), 0, dp(2));

        TextView label = new TextView(this);
        label.setTextColor(0xFFE8EAED);
        label.setTextSize(13);
        zoneLabels[index] = label;
        row.addView(label, weight());

        row.addView(smallButton("−", () -> nudgeComp(index, -COMP_STEP)), fixed(dp(48)));
        row.addView(smallButton("+", () -> nudgeComp(index, COMP_STEP)), fixed(dp(48)));
        updateZoneLabel(index);
        return row;
    }

    private void nudgeComp(int index, float delta) {
        float next = Math.max(-COMP_MAX, Math.min(COMP_MAX, comp[index] + delta));
        if (next == comp[index]) {
            return;
        }
        comp[index] = next;
        prefs().edit().putInt(COMP_KEYS[index], Math.round(next * 10)).apply();
        updateZoneLabel(index);
        applyLeveling();
    }

    private void updateZoneLabel(int index) {
        TextView label = zoneLabels[index];
        if (label != null) {
            label.setText(ZONE_NAMES[index] + "  comp "
                    + String.format(java.util.Locale.US, "%+.1f", comp[index]));
        }
    }

    /**
     * Pushes the profile's compressors plus the owner's per-zone offsets into the live effect.
     *
     * One unit of "comp" is 1.5 dB lower threshold and a quarter point more ratio on that zone, with
     * 0.4 dB of make-up so pushing it does not just make the zone quieter. That is a dynamics
     * change, not a tone change: the zone reacts harder to its own level, so it gets levelled more
     * than its neighbours.
     */
    private void applyLeveling() {
        if (processor == null) {
            return;
        }
        float[][] base = Profiles.bands(profile);
        try {
            for (int channel = 0; channel < 2; channel++) {
                for (int zone = 0; zone < Profiles.ZONES.length; zone++) {
                    float c = comp[zone];
                    for (int band : Profiles.ZONES[zone]) {
                        float[] p = base[band].clone();
                        p[0] = p[0] - c * 1.5f;
                        p[1] = Math.max(1.05f, Math.min(20f, p[1] + c * 0.25f));
                        p[5] = Math.max(0f, p[5] + c * 0.4f);
                        processor.setMbcBandByChannelIndex(channel, band, Profiles.bandConfig(band, p));
                    }
                }
            }
            Log.i(TAG, String.format("leveling low=%.1f mid=%.1f high=%.1f", comp[0], comp[1], comp[2]));
        } catch (Throwable t) {
            Log.w(TAG, "leveling apply failed: " + t);
        }
    }

    private void loadComp() {
        for (int i = 0; i < 3; i++) {
            comp[i] = prefs().getInt(COMP_KEYS[i], 0) / 10f;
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
        java.util.Arrays.fill(zoneLabels, null);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

'''
t = t[:start] + new_block + t[end:]
t = t.replace("        loadTone();", "        loadComp();")
t = t.replace("            applyTone();", "            applyLeveling();")
p.write_text(t, encoding="utf-8")
print("ok", "applyLeveling" in t, "comp[" in t)
