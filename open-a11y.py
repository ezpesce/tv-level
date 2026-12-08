import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/MainActivity.java")
t = p.read_text(encoding="utf-8")
t = t.replace("""        findViewById(R.id.learn).setOnClickListener(v -> {
            if (!RecallAccessibilityService.isConnected()) {
                status.setText(R.string.need_accessibility);
                return;
            }""",
"""        findViewById(R.id.learn).setOnClickListener(v -> {
            if (!RecallAccessibilityService.isConnected()) {
                status.setText(R.string.need_accessibility);
                // Straight to the screen that fixes it.
                try {
                    startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS));
                } catch (Throwable ignored) {
                }
                return;
            }""")
p.write_text(t, encoding="utf-8")
print("ok")
