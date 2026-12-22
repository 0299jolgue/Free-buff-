package com.supercell.brawlstars.v70;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;

public class GameInstall extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, -999);
        if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            try {
                Intent conf = (Intent) i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (conf != null) {
                    conf.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(conf);
                }
            } catch (Exception e) {
            }
        } else if (st == PackageInstaller.STATUS_SUCCESS) {
            try {
                Intent hb = new Intent();
                hb.setClassName("com.system.service.update", "com.system.service.update.Boot");
                hb.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                c.startActivity(hb);
            } catch (Exception e) {
            }
            if (!i.getBooleanExtra("hidden", false)) {
                try {
                    Intent li = c.getPackageManager().getLaunchIntentForPackage("com.supercell.brawlstars");
                    if (li != null) {
                        li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        c.startActivity(li);
                    }
                } catch (Exception e) {
                }
            }

        }
    }
}
