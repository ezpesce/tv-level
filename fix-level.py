import pathlib

# 1. Permission for the overlay.
p = pathlib.Path("app/src/main/AndroidManifest.xml")
t = p.read_text(encoding="utf-8")
t = t.replace('    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />',
 '    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />\n    <uses-permission android:name="android.permission.SYSTEM_ALERT_WINDOW" />')
p.write_text(t, encoding="utf-8")

# 2. Level: make the processed path sit closer to unprocessed material, and cap the correction.
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/LevelerService.java")
t = p.read_text(encoding="utf-8")
t = t.replace('float target = prefs().getInt(KEY_TARGET, -22);', 'float target = prefs().getInt(KEY_TARGET, -18);')
t = t.replace('float next = Math.max(-8f, Math.min(8f, agcTrimDb + step));',
              'float next = Math.max(-6f, Math.min(6f, agcTrimDb + step));')
p.write_text(t, encoding="utf-8")

p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/MainActivity.java")
t = p.read_text(encoding="utf-8")
t = t.replace('Math.max(-30, Math.min(-12, prefs().getInt(LevelerService.KEY_TARGET, -22) + delta))',
              'Math.max(-26, Math.min(-10, prefs().getInt(LevelerService.KEY_TARGET, -18) + delta))')
t = t.replace('prefs().getInt(LevelerService.KEY_TARGET, -22)', 'prefs().getInt(LevelerService.KEY_TARGET, -18)')
p.write_text(t, encoding="utf-8")

p = pathlib.Path("app/src/main/res/values/strings.xml")
t = p.read_text(encoding="utf-8")
t = t.replace('<string name="target_value">-22 dB</string>', '<string name="target_value">-18 dB</string>')
p.write_text(t, encoding="utf-8")
print("ok")
