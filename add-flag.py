import pathlib
p = pathlib.Path("app/src/main/res/xml/accessibility_service_config.xml")
t = p.read_text(encoding="utf-8")
t = t.replace('    android:accessibilityFeedbackType="feedbackGeneric"',
 '    android:accessibilityFeedbackType="feedbackGeneric"\n    android:accessibilityFlags="flagRequestFilterKeyEvents"')
p.write_text(t, encoding="utf-8")

p = pathlib.Path("app/src/main/AndroidManifest.xml")
t = p.read_text(encoding="utf-8")
t = t.replace("""        <service
            android:name=".LevelerService"
            android:exported="false\"""",
"""        <service
            android:name=".LevelerService"
            android:exported="true"
            android:permission="android.permission.DUMP\"""")
p.write_text(t, encoding="utf-8")
print("ok")
