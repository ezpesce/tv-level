import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/RecallAccessibilityService.java")
t = p.read_text(encoding="utf-8")

t = t.replace("""        int savedCode = prefs().getInt(KEY_CODE, -1);
        int savedScan = prefs().getInt(KEY_SCAN, -1);
        boolean match = (savedCode > 0 && code == savedCode)
                || (savedScan > 0 && scan == savedScan);""",
"""        // Both halves must agree. Matching on "code OR scan" ate the TV's own buttons: the remote
        // sends several quick-launch keys that share the learned key code (or the learned scan code)
        // and those presses were being swallowed, so YouTube, Netflix and Ajustes stopped working.
        int savedCode = prefs().getInt(KEY_CODE, -1);
        int savedScan = prefs().getInt(KEY_SCAN, -1);
        boolean match = savedCode > 0
                && code == savedCode
                && (savedScan <= 0 || scan == savedScan);""")
p.write_text(t, encoding="utf-8")
print("strict matching:", "Both halves must agree" in t)
