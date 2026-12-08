import pathlib

p = pathlib.Path("app/src/main/res/layout/activity_main.xml")
t = p.read_text(encoding="utf-8")
t = t.replace("""    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginTop="30dp"
        android:orientation="horizontal">

        <Button
            android:id="@+id/bypass\"""",
"""    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginTop="26dp"
        android:orientation="horizontal">

        <Button
            android:id="@+id/learn"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_weight="1"
            android:minHeight="66dp"
            android:text="@string/learn"
            android:textSize="18sp" />

        <Button
            android:id="@+id/panel"
            android:layout_width="0dp"
            android:layout_height="wrap_content"
            android:layout_marginStart="14dp"
            android:layout_weight="1"
            android:minHeight="66dp"
            android:text="@string/panel"
            android:textSize="18sp" />
    </LinearLayout>

    <TextView
        android:id="@+id/learned"
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginTop="10dp"
        android:text="@string/learned_none"
        android:textColor="#8A9096"
        android:textSize="15sp" />

    <LinearLayout
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginTop="30dp"
        android:orientation="horizontal">

        <Button
            android:id="@+id/bypass\"""")
p.write_text(t, encoding="utf-8")

p = pathlib.Path("app/src/main/res/values/strings.xml")
t = p.read_text(encoding="utf-8")
t = t.replace("</resources>",
"""    <string name="learn">Asignar botón</string>
    <string name="panel">Probar panel</string>
    <string name="learned_none">Sin botón asignado.</string>
    <string name="learned_fmt">Botón asignado: tecla %1$d · scan %2$d</string>
    <string name="press_button">Apretá ahora el botón del control que quieras usar para el panel…</string>
    <string name="need_accessibility">Falta activar el atajo en Accesibilidad → Nivelador TV, y volver.</string>
    <string name="accessibility_label">Atajo del control · Nivelador TV</string>
    <string name="accessibility_description">Escucha un solo botón del control, el que vos elijas, para mostrar u ocultar el panel del nivelador. No lee la pantalla ni reenvía nada.</string>
</resources>""")
p.write_text(t, encoding="utf-8")

p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/MainActivity.java")
t = p.read_text(encoding="utf-8")
t = t.replace("""        findViewById(R.id.floating).setOnClickListener(v -> start(LevelerService.ACTION_FLOATING, null));""",
"""        findViewById(R.id.floating).setOnClickListener(v -> start(LevelerService.ACTION_FLOATING, null));

        findViewById(R.id.learn).setOnClickListener(v -> {
            if (!RecallAccessibilityService.isConnected()) {
                status.setText(R.string.need_accessibility);
                return;
            }
            RecallAccessibilityService.startLearning();
            status.setText(R.string.press_button);
        });
        findViewById(R.id.panel).setOnClickListener(v ->
                LevelerService.togglePanelFromAccessibility());""")
t = t.replace("""        String current = LevelerService.profile;""",
"""        TextView learned = findViewById(R.id.learned);
        int keyCode = RecallAccessibilityService.learnedKeyCode();
        int scanCode = RecallAccessibilityService.learnedScanCode();
        learned.setText(keyCode > 0
                ? getString(R.string.learned_fmt, keyCode, scanCode)
                : getString(R.string.learned_none));

        String current = LevelerService.profile;""")
p.write_text(t, encoding="utf-8")
print("ui ok")
