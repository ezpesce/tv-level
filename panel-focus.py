import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/LevelerService.java")
t = p.read_text(encoding="utf-8")

# 1. Buttons that visibly light up when focused.
t = t.replace("""    private Button overlayButton(String text, Runnable action) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(13);
        b.setFocusable(true);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setOnClickListener(v -> {""",
"""    private Button overlayButton(String text, Runnable action) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(14);
        b.setFocusable(true);
        b.setFocusableInTouchMode(true);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setBackgroundColor(0xFF2A2F35);
        b.setTextColor(0xFFF2F6FA);
        // A TV needs to show where the focus is; the default button barely changes.
        b.setOnFocusChangeListener((v, hasFocus) -> {
            v.setBackgroundColor(hasFocus ? 0xFF58D7B3 : 0xFF2A2F35);
            ((Button) v).setTextColor(hasFocus ? 0xFF0B0B0D : 0xFFF2F6FA);
        });
        b.setOnClickListener(v -> {""")

# 2. The panel must take focus and hand it to its first button.
t = t.replace("""        panel.setFocusable(true);
        panel.setFocusableInTouchMode(true);""",
"""        panel.setFocusable(true);
        panel.setFocusableInTouchMode(true);
        panel.setDescendantFocusability(android.view.ViewGroup.FOCUS_AFTER_DESCENDANTS);""")

t = t.replace("""            mainHandler.removeCallbacks(autoHide);
            mainHandler.postDelayed(autoHide, PANEL_TIMEOUT_MS);
            Log.i(TAG, "panel shown");""",
"""            mainHandler.removeCallbacks(autoHide);
            mainHandler.postDelayed(autoHide, PANEL_TIMEOUT_MS);
            // Without this the window is on screen but the remote keeps driving the app behind it.
            panel.requestFocus();
            if (panel.getChildCount() > 0) {
                for (int i = 0; i < panel.getChildCount(); i++) {
                    View child = panel.getChildAt(i);
                    if (child instanceof Button) {
                        child.requestFocus();
                        break;
                    }
                }
            }
            Log.i(TAG, "panel shown, focus=" + (panel.findFocus() != null));""")
p.write_text(t, encoding="utf-8")
print("ok:", "setOnFocusChangeListener" in t)
