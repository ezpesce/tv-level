import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/MainActivity.java")
t = p.read_text(encoding="utf-8")
t = t.replace("""        // Opening the app is what starts it: no hidden state to discover.""",
"""        // `--es learn 1` puts the service in learning mode without touching the screen (used to
        // verify the shortcut from adb).
        if (getIntent() != null && getIntent().hasExtra("learn")
                && RecallAccessibilityService.isConnected()) {
            RecallAccessibilityService.startLearning();
            status.setText(R.string.press_button);
        }

        // Opening the app is what starts it: no hidden state to discover.""")
p.write_text(t, encoding="utf-8")
print("ok")
