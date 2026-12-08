import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/LevelerService.java")
t = p.read_text(encoding="utf-8")
t = t.replace("private static final long PANEL_TIMEOUT_MS = 20000;", "private static final long PANEL_TIMEOUT_MS = 45000;")
t = t.replace("""        panel.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK
                    && event.getAction() == android.view.KeyEvent.ACTION_UP) {
                hideFloating();
                return true;
            }
            return false;
        });""",
"""        panel.setOnKeyListener((v, keyCode, event) -> {
            // Any key press means the owner is using the panel: restart the idle timer.
            mainHandler.removeCallbacks(autoHide);
            mainHandler.postDelayed(autoHide, PANEL_TIMEOUT_MS);
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK
                    && event.getAction() == android.view.KeyEvent.ACTION_UP) {
                hideFloating();
                return true;
            }
            return false;
        });""")
p.write_text(t, encoding="utf-8")
print("ok")
