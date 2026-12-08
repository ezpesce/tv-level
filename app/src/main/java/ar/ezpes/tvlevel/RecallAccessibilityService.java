package ar.ezpes.tvlevel;

import android.accessibilityservice.AccessibilityService;
import android.content.SharedPreferences;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;

/**
 * Catches the one remote button the owner teaches it, and nothing else.
 *
 * An accessibility service is the only way for an ordinary app to see a remote key before the app in
 * front consumes it. It asks for key filtering, learns a single button (code plus scan code, because
 * several remotes share key codes between buttons and only the scan code tells them apart), and from
 * then on that button toggles the leveler panel: first press shows it, second press hides it.
 *
 * It never reads the screen, never forwards anything, and every other key is returned untouched.
 */
public class RecallAccessibilityService extends AccessibilityService {

    static final String KEY_CODE = "recall_keycode";
    static final String KEY_SCAN = "recall_scancode";
    static volatile boolean learning;

    private static volatile RecallAccessibilityService instance;

    static boolean isConnected() {
        return instance != null;
    }

    /** Starts waiting for the next button press; the result is written to preferences. */
    static void startLearning() {
        learning = true;
    }

    static int learnedKeyCode() {
        RecallAccessibilityService s = instance;
        return s == null ? -1 : s.prefs().getInt(KEY_CODE, -1);
    }

    static int learnedScanCode() {
        RecallAccessibilityService s = instance;
        return s == null ? -1 : s.prefs().getInt(KEY_SCAN, -1);
    }

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
    }

    @Override
    public void onDestroy() {
        if (instance == this) {
            instance = null;
        }
        super.onDestroy();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Nothing: this service exists for keys only.
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        android.util.Log.i("TVLevel", "key code=" + event.getKeyCode() + " scan=" + event.getScanCode()
                + " action=" + event.getAction() + " learning=" + learning);
        int action = event.getAction();
        int code = event.getKeyCode();
        int scan = event.getScanCode();

        if (learning) {
            // Take the first real press and remember it. System keys are refused so the owner cannot
            // brick the remote's basic navigation by accident.
            if (action == KeyEvent.ACTION_UP && isLearnable(code)) {
                prefs().edit().putInt(KEY_CODE, code).putInt(KEY_SCAN, scan).apply();
                learning = false;
                LevelerService.status = "Botón aprendido · tecla " + code + " / scan " + scan;
                android.util.Log.i("TVLevel", "learned code=" + code + " scan=" + scan);
                return false;
            }
            return false;
        }

        // Both halves must agree. Matching on "code OR scan" ate the TV's own buttons: the remote
        // sends several quick-launch keys that share the learned key code (or the learned scan code)
        // and those presses were being swallowed, so YouTube, Netflix and Ajustes stopped working.
        int savedCode = prefs().getInt(KEY_CODE, -1);
        int savedScan = prefs().getInt(KEY_SCAN, -1);
        boolean match = savedCode > 0
                && code == savedCode
                && (savedScan <= 0 || scan == savedScan);
        if (match && action == KeyEvent.ACTION_UP) {
            LevelerService.togglePanelFromAccessibility();
            return true;   // swallowed: the button belongs to the panel now
        }
        if (match && action == KeyEvent.ACTION_DOWN) {
            return true;   // swallow the down too, so the app in front never sees a half press
        }
        return false;
    }

    private static boolean isLearnable(int code) {
        switch (code) {
            case KeyEvent.KEYCODE_HOME:
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_POWER:
            case KeyEvent.KEYCODE_VOLUME_UP:
            case KeyEvent.KEYCODE_VOLUME_DOWN:
            case KeyEvent.KEYCODE_VOLUME_MUTE:
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
                return false;
            default:
                return true;
        }
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(LevelerService.PREFS, MODE_PRIVATE);
    }
}
