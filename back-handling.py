import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/LevelerService.java")
t = p.read_text(encoding="utf-8")
# BACK on any focused button hides the panel: the panel's own listener never sees it because the
# focused child consumes the event first.
t = t.replace("""        b.setOnFocusChangeListener((v, hasFocus) -> {
            v.setBackgroundColor(hasFocus ? 0xFF58D7B3 : 0xFF2A2F35);
            ((Button) v).setTextColor(hasFocus ? 0xFF0B0B0D : 0xFFF2F6FA);
        });""",
"""        b.setOnFocusChangeListener((v, hasFocus) -> {
            v.setBackgroundColor(hasFocus ? 0xFF58D7B3 : 0xFF2A2F35);
            ((Button) v).setTextColor(hasFocus ? 0xFF0B0B0D : 0xFFF2F6FA);
        });
        b.setOnKeyListener((v, keyCode, event) -> {
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK
                    && event.getAction() == android.view.KeyEvent.ACTION_UP) {
                hideFloating();
                return true;
            }
            return false;
        });""")
p.write_text(t, encoding="utf-8")
print("ok")
