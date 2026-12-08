import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/LevelerService.java")
t = p.read_text(encoding="utf-8")

t = t.replace("""    private WindowManager wm;
    private View floating;
    private TextView floatingStatus;""",
"""    private WindowManager wm;
    private View floating;
    private TextView floatingStatus;
    /** Safety net: a forgotten panel must never leave the remote with nothing to control. */
    private final Runnable autoHide = this::hideFloating;
    private static final long PANEL_TIMEOUT_MS = 20000;""")

t = t.replace("""            wm.addView(floating, lp);
            updateFloating();
            Log.i(TAG, "panel shown");""",
"""            wm.addView(floating, lp);
            updateFloating();
            mainHandler.removeCallbacks(autoHide);
            mainHandler.postDelayed(autoHide, PANEL_TIMEOUT_MS);
            Log.i(TAG, "panel shown");""")

t = t.replace("""        b.setOnClickListener(v -> {
            action.run();
            updateFloating();
        });""",
"""        b.setOnClickListener(v -> {
            action.run();
            updateFloating();
            mainHandler.removeCallbacks(autoHide);
            mainHandler.postDelayed(autoHide, PANEL_TIMEOUT_MS);
        });""")

t = t.replace("""    private void hideFloating() {
        if (floating != null && wm != null) {""",
"""    private void hideFloating() {
        mainHandler.removeCallbacks(autoHide);
        if (floating != null && wm != null) {""")
p.write_text(t, encoding="utf-8")
print("autohide:", "PANEL_TIMEOUT_MS" in t)
