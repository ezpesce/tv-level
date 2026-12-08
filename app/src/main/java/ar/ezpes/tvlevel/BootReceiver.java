package ar.ezpes.tvlevel;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Comes back after a reboot only if the owner left it on. */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            return;
        }
        boolean running = context.getSharedPreferences(LevelerService.PREFS, Context.MODE_PRIVATE)
                .getBoolean(LevelerService.KEY_RUNNING, false);
        if (!running) {
            return;
        }
        context.startForegroundService(
                new Intent(context, LevelerService.class).setAction(LevelerService.ACTION_START));
    }
}
