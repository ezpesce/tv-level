import pathlib
p = pathlib.Path("app/src/main/res/xml/accessibility_service_config.xml")
t = p.read_text(encoding="utf-8")
t = t.replace('android:accessibilityFlags="flagRequestFilterKeyEvents"',
              'android:accessibilityFlags="flagDefault|flagRequestFilterKeyEvents"')
p.write_text(t, encoding="utf-8")
print(t)
