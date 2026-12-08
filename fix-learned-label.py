import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/MainActivity.java")
t = p.read_text(encoding="utf-8")
t = t.replace("""        int keyCode = RecallAccessibilityService.learnedKeyCode();
        int scanCode = RecallAccessibilityService.learnedScanCode();""",
"""        // Read the stored values, not the service: the service may not be bound at that moment and
        // the label used to say "none" even with a button saved.
        int keyCode = prefs().getInt(RecallAccessibilityService.KEY_CODE, -1);
        int scanCode = prefs().getInt(RecallAccessibilityService.KEY_SCAN, -1);""")
p.write_text(t, encoding="utf-8")
print("ok")
