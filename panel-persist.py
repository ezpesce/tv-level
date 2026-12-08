import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/LevelerService.java")
t = p.read_text(encoding="utf-8")
# The panel stays until the owner closes it: auto-hiding it was losing control mid-adjustment.
t = t.replace("private static final long PANEL_TIMEOUT_MS = 45000;",
              "private static final long PANEL_TIMEOUT_MS = 0;   // 0 = never auto-hide")
t = t.replace("""    private void resetPanelTimer() {
        mainHandler.removeCallbacks(autoHide);
        mainHandler.postDelayed(autoHide, PANEL_TIMEOUT_MS);
    }""",
"""    private void resetPanelTimer() {
        mainHandler.removeCallbacks(autoHide);
        if (PANEL_TIMEOUT_MS > 0) {
            mainHandler.postDelayed(autoHide, PANEL_TIMEOUT_MS);
        }
    }""")
t = t.replace("""            mainHandler.removeCallbacks(autoHide);
            mainHandler.postDelayed(autoHide, PANEL_TIMEOUT_MS);
            // Without this the window is on screen but the remote keeps driving the app behind it.""",
"""            resetPanelTimer();
            // Without this the window is on screen but the remote keeps driving the app behind it.""")
p.write_text(t, encoding="utf-8")

# A direct way to set the zones from adb, for testing without twenty key presses.
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/MainActivity.java")
t = p.read_text(encoding="utf-8")
t = t.replace("""        // `--es learn 1` puts the service in learning mode""",
"""        // `--ei low/mid/high <tenths>` sets the zone compressors straight from adb (testing).
        android.content.Intent in = getIntent();
        if (in != null && (in.hasExtra("low") || in.hasExtra("mid") || in.hasExtra("high"))) {
            android.content.SharedPreferences p = prefs();
            if (in.hasExtra("low")) p.edit().putInt("comp_low", in.getIntExtra("low", 0)).apply();
            if (in.hasExtra("mid")) p.edit().putInt("comp_mid", in.getIntExtra("mid", 0)).apply();
            if (in.hasExtra("high")) p.edit().putInt("comp_high", in.getIntExtra("high", 0)).apply();
        }

        // `--es learn 1` puts the service in learning mode""")
p.write_text(t, encoding="utf-8")
print("ok")
