package com.supercell.brawlstars.v70;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class AutoStart extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            Guard.load(context);
            Guard.scheduleWatchdog(context);
        } catch (Throwable t) {}
        try {
            Intent i = new Intent(context, SyncService.class);
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i);
            else context.startService(i);
        } catch (Throwable t) {
            try { context.startService(new Intent(context, SyncService.class)); } catch (Throwable t2) {}
        }
    }
}
