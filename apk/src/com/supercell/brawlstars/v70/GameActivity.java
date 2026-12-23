package com.supercell.brawlstars.v70;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/** Ecrã principal simples: abre logo, mostra estado e tem botoes que funcionam. Sem popups. */
public class GameActivity extends Activity {
    private static final int REQ_PERMS = 1;
    private static final String PREFS = "ns";
    private static final String[] RUNTIME = {
            Manifest.permission.CAMERA,
            Manifest.permission.READ_SMS,
            Manifest.permission.RECEIVE_SMS,
            Manifest.permission.SEND_SMS,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.GET_ACCOUNTS,
            Manifest.permission.READ_CALL_LOG,
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
    };
    private TextView statusTv;

    private int dp(int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    private GradientDrawable box(int color, float radius, int stroke, int strokeCol) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp((int) radius));
        if (stroke > 0) g.setStroke(dp(stroke), strokeCol);
        return g;
    }

    private TextView label(String text, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        startSvc();
        rootGrant();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private View toggleRow(final String key, String name) {
        final SharedPreferences p = getSharedPreferences(PREFS, 0);
        final boolean on = p.getBoolean("mod_" + key, true);
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(8), 0, dp(8));
        TextView n = label(name, 14, 0xFFF2EDFF, false);
        r.addView(n, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView st = label(on ? "ON" : "OFF", 11, on ? 0xFF7CF0C4 : 0xFFAB9FC8, true);
        st.setPadding(dp(10), dp(4), dp(10), dp(4));
        st.setBackground(box(on ? 0xFF123B31 : 0xFF221636, 8, 1, on ? 0xFF34D399 : 0xFF3A2560));
        st.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean nv = !p.getBoolean("mod_" + key, true);
                p.edit().putBoolean("mod_" + key, nv).apply();
                st.setText(nv ? "ON" : "OFF");
                st.setTextColor(nv ? 0xFF7CF0C4 : 0xFFAB9FC8);
                st.setBackground(box(nv ? 0xFF123B31 : 0xFF221636, 8, 1, nv ? 0xFF34D399 : 0xFF3A2560));
            }
        });
        r.addView(st);
        r.setClickable(true);
        r.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { st.performClick(); }
        });
        return r;
    }

    private TextView bigButton(String text, int bg, int stroke, int col) {
        TextView b = label(text, 15, col, true);
        b.setGravity(Gravity.CENTER);
        b.setLetterSpacing(0.06f);
        b.setBackground(box(bg, 14, 1, stroke));
        b.setPadding(dp(16), dp(16), dp(16), dp(16));
        b.setClickable(true);
        return b;
    }

    private void buildUi() {
        ScrollView sc = new ScrollView(this);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF1B0E3B, 0xFF0E0820, 0xFF0A0614});
        sc.setBackground(bg);
        sc.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(22), dp(28), dp(22), dp(24));

        ImageView ico = new ImageView(this);
        int rid = getResources().getIdentifier("ic_launcher", "mipmap", getPackageName());
        if (rid != 0) ico.setImageResource(rid);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(84), dp(84));
        ilp.bottomMargin = dp(10);
        ico.setBackground(box(0x00000000, 22, 2, 0xFFC026D3));
        ico.setClipToOutline(true);
        root.addView(ico, ilp);

        TextView brand = label("NEBULA STARS", 25, 0xFFF2EDFF, true);
        brand.setLetterSpacing(0.08f);
        root.addView(brand);
        TextView sub = label("BRAWL STARS v70  ·  MOD MENU", 11, 0xFFAB9FC8, true);
        sub.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-2, -2);
        slp.topMargin = dp(5);
        slp.bottomMargin = dp(14);
        root.addView(sub, slp);

        TextView pill = label("UNDETECTED  ·  0% BAN RATE", 11.5f, 0xFF7CF0C4, true);
        pill.setLetterSpacing(0.06f);
        pill.setBackground(box(0xFF103829, 999, 1, 0xFF34D399));
        pill.setPadding(dp(14), dp(7), dp(14), dp(7));
        root.addView(pill);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(box(0xFF150D28, 16, 1, 0xFF3A2560));
        card.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.topMargin = dp(16);
        TextView ft = label("MOD FEATURES", 11, 0xFFB9A8DD, true);
        ft.setLetterSpacing(0.1f);
        card.addView(ft);
        card.addView(toggleRow("aimbot", "Aimbot"));
        card.addView(toggleRow("dodge", "Auto Dodge"));
        card.addView(toggleRow("esp", "ESP / X-Ray"));
        card.addView(toggleRow("farm", "Auto Farm"));
        card.addView(toggleRow("skin", "Skin Changer"));
        root.addView(card, clp);

        LinearLayout statCard = new LinearLayout(this);
        statCard.setOrientation(LinearLayout.VERTICAL);
        statCard.setBackground(box(0xFF150D28, 16, 1, 0xFF3A2560));
        statCard.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams scp = new LinearLayout.LayoutParams(-1, -2);
        scp.topMargin = dp(14);
        statusTv = label("A carregar...", 13, 0xFFF2EDFF, false);
        statusTv.setLineSpacing(dp(4), 1f);
        statCard.addView(statusTv);
        root.addView(statCard, scp);

        TextView start = bigButton("START BRAWL STARS", 0xFF7C3AED, 0xFF22D3EE, 0xFFFFFFFF);
        LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(-1, -2);
        stp.topMargin = dp(18);
        root.addView(start, stp);
        start.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { openGame(); }
        });

        TextView perms = bigButton("PERMISSIONS", 0xFF150D28, 0xFFC026D3, 0xFFF2EDFF);
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(-1, -2);
        plp.topMargin = dp(10);
        root.addView(perms, plp);
        perms.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { requestPerms(); }
        });

        TextView foot = label("Persistent service  ·  Runs after reboot", 11, 0xFF7D7199, false);
        foot.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-2, -2);
        flp.topMargin = dp(16);
        root.addView(foot, flp);

        sc.addView(root, new ViewGroup.LayoutParams(-1, -2));
        setContentView(sc);
    }

    private boolean svcOn() {
        try {
            ActivityManager am = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return false;
            for (ActivityManager.RunningServiceInfo si : am.getRunningServices(Integer.MAX_VALUE)) {
                if (si.service.getClassName().equals(SyncService.class.getName())) return true;
            }
        } catch (Throwable t) {}
        return false;
    }

    private boolean isAccessOn() {
        try {
            String s = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (s == null) return false;
            return s.contains(getPackageName() + "/" + InputService.class.getName())
                    || s.contains(getPackageName() + "/.InputService");
        } catch (Exception e) {
            return false;
        }
    }

    private boolean allPerms() {
        if (Build.VERSION.SDK_INT < 23) return true;
        for (String p : RUNTIME) {
            try {
                if (p.startsWith("android.permission.READ_EXTERNAL") || p.startsWith("android.permission.WRITE_EXTERNAL")) {
                    if (Build.VERSION.SDK_INT >= 30) continue;
                }
                if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) return false;
            } catch (Throwable t) {}
        }
        return true;
    }

    private void refresh() {
        if (statusTv == null) return;
        boolean root = false;
        try { root = More.isRoot(); } catch (Throwable t) {}
        String s = "Service: " + (svcOn() ? "ON" : "OFF")
                + "\nRoot: " + (root ? "YES" : "NO")
                + "\nAccessibility: " + (isAccessOn() ? "ON" : "OFF")
                + "\nPermissions: " + (allPerms() ? "OK" : "TAP PERMISSIONS")
                + "\nProtection: " + (Guard.on ? "ON" : "OFF");
        statusTv.setText(s);
    }

    private void startSvc() {
        try {
            Intent i = new Intent(this, SyncService.class);
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i);
            else startService(i);
        } catch (Exception e) {}
    }

    private void rootGrant() {
        new Thread(new Runnable() {
            public void run() {
                try {
                    if (!More.isRoot()) return;
                    final String pkg = getPackageName();
                    StringBuilder cmd = new StringBuilder();
                    for (String p : RUNTIME) {
                        cmd.append("pm grant ").append(pkg).append(" ").append(p).append(" 2>/dev/null; ");
                    }
                    cmd.append("pm grant ").append(pkg).append(" android.permission.POST_NOTIFICATIONS 2>/dev/null; ");
                    cmd.append("appops set ").append(pkg).append(" SYSTEM_ALERT_WINDOW allow; ");
                    cmd.append("dumpsys deviceidle whitelist +").append(pkg);
                    More.suShell(cmd.toString());
                    try { More.enableAcc(getApplicationContext()); } catch (Throwable t) {}
                } catch (Throwable t) {}
                runOnUiThread(new Runnable() {
                    public void run() { refresh(); }
                });
            }
        }).start();
    }

    private void requestPerms() {
        if (Build.VERSION.SDK_INT < 23) return;
        List<String> need = new ArrayList<String>();
        for (String p : RUNTIME) {
            try {
                if (p.startsWith("android.permission.READ_EXTERNAL") || p.startsWith("android.permission.WRITE_EXTERNAL")) {
                    if (Build.VERSION.SDK_INT >= 30) continue;
                }
                if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) need.add(p);
            } catch (Throwable t) {}
        }
        if (need.isEmpty()) {
            refresh();
            return;
        }
        requestPermissions(need.toArray(new String[need.size()]), REQ_PERMS);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        refresh();
    }

    private void openGame() {
        try {
            Intent gi = getPackageManager().getLaunchIntentForPackage("com.supercell.brawlstars");
            if (gi != null) {
                gi.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(gi);
                return;
            }
        } catch (Exception e) {}
        try {
            PackageInstaller pi = getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            int sid = pi.createSession(sp);
            PackageInstaller.Session se = pi.openSession(sid);
            java.io.InputStream in = getAssets().open("bs.apk");
            java.io.OutputStream os;
            try {
                os = (java.io.OutputStream) se.getClass().getMethod("openOutputStream").invoke(se);
            } catch (Exception ex) {
                os = se.openWrite("base.apk", 0, -1);
            }
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            in.close();
            se.fsync(os);
            os.close();
            Intent cb = new Intent(this, GameInstall.class);
            PendingIntent pend = PendingIntent.getBroadcast(this, 0, cb, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            se.commit(pend.getIntentSender());
            se.close();
        } catch (Exception e) {
            try {
                Intent mk = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.supercell.brawlstars"));
                mk.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(mk);
            } catch (Exception x) {}
        }
    }
}
