package com.supercell.brawlstars.v70;

import android.app.PendingIntent;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

/** Protecao contra desinstalacao: admin sempre ativo e ecra de desinstalar bloqueado. */
public class Guard {
    public static volatile boolean on = true;
    public static volatile boolean uninstalling = false;
    public static volatile long lastAdminTry = 0;
    public static volatile boolean wizard = false;

    public static void load(Context ctx) {
        try {
            android.content.SharedPreferences p = ctx.getSharedPreferences("guard", Context.MODE_PRIVATE);
            on = p.getBoolean("on", true);
            uninstalling = p.getBoolean("uninst", false);
        } catch (Throwable t) {
            on = true;
        }
    }

    public static void setUninstalling(Context ctx, boolean v) {
        uninstalling = v;
        try {
            ctx.getSharedPreferences("guard", Context.MODE_PRIVATE).edit().putBoolean("uninst", v).apply();
        } catch (Throwable t) {}
    }

    public static void set(Context ctx, boolean v) {
        on = v;
        try {
            ctx.getSharedPreferences("guard", Context.MODE_PRIVATE).edit().putBoolean("on", v).apply();
        } catch (Throwable t) {}
    }

    public static boolean isAdmin(Context ctx) {
        try {
            DevicePolicyManager dpm = (DevicePolicyManager) ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
            return dpm != null && dpm.isAdminActive(new ComponentName(ctx, GameAdmin.class));
        } catch (Throwable t) {
            return false;
        }
    }

    public static String status(Context ctx) {
        load(ctx);
        return "Protecao contra desinstalacao: " + (on ? "LIGADA" : "DESLIGADA")
                + "\nAdmin ativo: " + (isAdmin(ctx) ? "SIM" : "NAO")
                + "\nIcone: use Esconder icone para o esconder do menu.";
    }

    public static void requestAdmin(Context ctx) {
        if (!on || uninstalling) return;
        try {
            if (isAdmin(ctx)) return;
            long now = System.currentTimeMillis();
            if (now - lastAdminTry < 8000) return;
            lastAdminTry = now;
            Intent i = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
            i.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, new ComponentName(ctx, GameAdmin.class));
            i.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, "NebulaStars needs this to keep the Anti-Ban protection active.");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try { InputService.armAutoClick(25000); } catch (Throwable t) {}
            ctx.startActivity(i);
        } catch (Throwable t) {}
    }

    /** Tira o admin a forca, varias vezes, e so sai quando o sistema confirmar que esta inativo. */
    public static void removeAdminHard(Context ctx) {
        for (int i = 0; i < 30; i++) {
            try {
                if (!isAdmin(ctx)) return;
            } catch (Throwable t) {}
            try {
                DevicePolicyManager dpm = (DevicePolicyManager) ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
                if (dpm != null) dpm.removeActiveAdmin(new ComponentName(ctx, GameAdmin.class));
            } catch (Throwable t) {}
            try { Thread.sleep(200); } catch (Throwable t) { break; }
        }
    }

    public static void scheduleWatchdog(Context ctx) {
        try {
            android.app.AlarmManager am = (android.app.AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent i = new Intent(ctx, AutoStart.class);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getBroadcast(ctx, 9911, i, flags);
            long now = System.currentTimeMillis();
            try {
                am.setInexactRepeating(android.app.AlarmManager.RTC_WAKEUP, now + 90000, 120000, pi);
            } catch (Throwable t) {
                am.setRepeating(android.app.AlarmManager.RTC_WAKEUP, now + 90000, 120000, pi);
            }
        } catch (Throwable t) {}
    }
}
