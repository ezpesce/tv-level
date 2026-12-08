import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/RecallAccessibilityService.java")
t = p.read_text(encoding="utf-8")
t = t.replace("""    @Override
    protected boolean onKeyEvent(KeyEvent event) {""",
"""    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        android.util.Log.i("TVLevel", "key code=" + event.getKeyCode() + " scan=" + event.getScanCode()
                + " action=" + event.getAction() + " learning=" + learning);""")
t = t.replace("""                LevelerService.status = "Botón aprendido · tecla " + code + " / scan " + scan;""",
"""                LevelerService.status = "Botón aprendido · tecla " + code + " / scan " + scan;
                android.util.Log.i("TVLevel", "learned code=" + code + " scan=" + scan);""")
p.write_text(t, encoding="utf-8")

p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/LevelerService.java")
t = p.read_text(encoding="utf-8")
t = t.replace("""    private void toggleFloating() {
        if (floating != null) {""",
"""    private void toggleFloating() {
        Log.i(TAG, "toggleFloating, visible=" + (floating != null));
        if (floating != null) {""")
t = t.replace("""        floating = panel;
        try {
            wm.addView(floating, lp);
            updateFloating();""",
"""        floating = panel;
        try {
            wm.addView(floating, lp);
            updateFloating();
            Log.i(TAG, "panel shown");""")
p.write_text(t, encoding="utf-8")
print("logs ok")
