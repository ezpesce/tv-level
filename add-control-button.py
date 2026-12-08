import pathlib

p = pathlib.Path("app/src/main/res/layout/activity_main.xml")
t = p.read_text(encoding="utf-8")
t = t.replace("""        <Button
            android:id="@+id/stop"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_marginStart="14dp"
            android:layout_weight="1"
            android:minHeight="72dp"
            android:text="@string/stop"
            android:textSize="20sp" />""",
"""        <Button
            android:id="@+id/floating"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_marginStart="14dp"
            android:layout_weight="1"
            android:minHeight="72dp"
            android:text="@string/control"
            android:textSize="20sp" />

        <Button
            android:id="@+id/stop"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_marginStart="14dp"
            android:layout_weight="1"
            android:minHeight="72dp"
            android:text="@string/stop"
            android:textSize="20sp" />""")
p.write_text(t, encoding="utf-8")

p = pathlib.Path("app/src/main/res/values/strings.xml")
t = p.read_text(encoding="utf-8")
t = t.replace('    <string name="stop">Detener</string>',
 '    <string name="control">Control en pantalla</string>\n    <string name="stop">Detener</string>')
p.write_text(t, encoding="utf-8")

p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/MainActivity.java")
t = p.read_text(encoding="utf-8")
t = t.replace("""        bypass.setOnClickListener(v -> start(LevelerService.ACTION_BYPASS, null));""",
"""        bypass.setOnClickListener(v -> start(LevelerService.ACTION_BYPASS, null));
        findViewById(R.id.floating).setOnClickListener(v -> start(LevelerService.ACTION_FLOATING, null));""")
p.write_text(t, encoding="utf-8")

# Notification: a third action that brings the panel back.
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/LevelerService.java")
t = p.read_text(encoding="utf-8")
t = t.replace("""                .addAction(0, "Detener",""",
"""                .addAction(0, "Control",
                        PendingIntent.getService(this, 3,
                                new Intent(this, LevelerService.class).setAction(ACTION_FLOATING), flags))
                .addAction(0, "Detener",""")
p.write_text(t, encoding="utf-8")
print("ok")
