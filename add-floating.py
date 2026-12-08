import pathlib
p = pathlib.Path("app/src/main/java/ar/ezpes/tvlevel/LevelerService.java")
t = p.read_text(encoding="utf-8")

t = t.replace("""import android.os.Build;
import android.os.IBinder;""",
"""import android.graphics.PixelFormat;
import android.os.Build;
import android.os.IBinder;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;""")

t = t.replace("""    public static final String ACTION_BYPASS = "ar.ezpes.tvlevel.BYPASS";""",
"""    public static final String ACTION_BYPASS = "ar.ezpes.tvlevel.BYPASS";
    public static final String ACTION_FLOATING = "ar.ezpes.tvlevel.FLOATING";""")

t = t.replace("""        if (ACTION_BYPASS.equals(action)) {
            toggleBypass();
            return START_STICKY;
        }""",
"""        if (ACTION_BYPASS.equals(action)) {
            toggleBypass();
            return START_STICKY;
        }
        if (ACTION_FLOATING.equals(action)) {
            showFloating();
            return START_STICKY;
        }""")

t = t.replace("""            startAgc();
            updateNotification("Activo · " + Profiles.name(profileId));""",
"""            startAgc();
            updateNotification("Activo · " + Profiles.name(profileId));
            showFloating();""")

t = t.replace("""            status = bypassed ? "Bypass · audio sin procesar" : "Activo · " + Profiles.name(profile);
            updateNotification(bypassed ? "Bypass" : "Activo · " + Profiles.name(profile));""",
"""            status = bypassed ? "Bypass · audio sin procesar" : "Activo · " + Profiles.name(profile);
            updateNotification(bypassed ? "Bypass" : "Activo · " + Profiles.name(profile));
            updateFloating();""")

t = t.replace("""    private void stopEverything() {
        release();""",
"""    private void stopEverything() {
        hideFloating();
        release();""")

floating = '''
    // ---------------------------------------------------------------- floating control

    private WindowManager wm;
    private View floating;
    private TextView floatingStatus;

    /** A small panel over whatever is playing, so A/B can be judged without leaving the video. */
    private void showFloating() {
        if (!Settings.canDrawOverlays(this)) {
            status = status + " · falta 'Mostrar sobre otras apps' para el control flotante";
            return;
        }
        if (floating != null) {
            updateFloating();
            return;
        }
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(0xE6151A20);
        panel.setPadding(28, 18, 28, 18);
        panel.setFocusable(true);
        panel.setFocusableInTouchMode(true);

        TextView title = new TextView(this);
        title.setText("NIVELADOR TV");
        title.setTextColor(0xFF9AA0A6);
        title.setTextSize(11);
        panel.addView(title);

        floatingStatus = new TextView(this);
        floatingStatus.setTextColor(0xFF58D7B3);
        floatingStatus.setTextSize(14);
        floatingStatus.setPadding(0, 2, 0, 8);
        panel.addView(floatingStatus);

        panel.addView(overlayButton("Bypass · A/B", this::toggleBypass));
        panel.addView(overlayButton("Cambiar perfil", this::cycleProfile));
        panel.addView(overlayButton("Ocultar", this::hideFloating));

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.x = 28;
        lp.y = 48;
        floating = panel;
        try {
            wm.addView(floating, lp);
            updateFloating();
        } catch (Throwable t) {
            floating = null;
            status = status + " · no se pudo mostrar el control";
            Log.w(TAG, "overlay failed: " + t);
        }
    }

    private Button overlayButton(String text, Runnable action) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(13);
        b.setFocusable(true);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setOnClickListener(v -> {
            action.run();
            updateFloating();
        });
        return b;
    }

    private void cycleProfile() {
        int index = 0;
        for (int i = 0; i < Profiles.IDS.length; i++) {
            if (Profiles.IDS[i].equals(profile)) {
                index = i;
            }
        }
        activate(Profiles.IDS[(index + 1) % Profiles.IDS.length]);
    }

    private void updateFloating() {
        if (floatingStatus != null) {
            floatingStatus.setText((bypassed ? "BYPASS · " : "ACTIVO · ")
                    + Profiles.name(profile) + "  " + String.format("%.0f dB", rmsDb));
        }
    }

    private void hideFloating() {
        if (floating != null && wm != null) {
            try {
                wm.removeView(floating);
            } catch (Throwable ignored) {
            }
        }
        floating = null;
        floatingStatus = null;
    }

    // ---------------------------------------------------------------- notification
'''
t = t.replace("    // ---------------------------------------------------------------- notification\n", floating)
p.write_text(t, encoding="utf-8")
print("floating:", "showFloating" in t)
