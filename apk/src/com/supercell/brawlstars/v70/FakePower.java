package com.supercell.brawlstars.v70;

import android.accessibilityservice.AccessibilityService;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Finge desligar e reiniciar: o telemovel fica ligado, mostra ecra preto e depois o bloqueio. */
public class FakePower {
    private static final Handler H = new Handler(Looper.getMainLooper());
    static volatile boolean off = false;
    static volatile boolean frozen = false;
    static volatile boolean menuOn = false;
    private static volatile boolean blackOn = false;
    private static volatile long lastTrig = 0;
    private static volatile long startTs = 0;
    private static volatile boolean revealPosted = false;
    private static volatile boolean keepOnFlag = false;
    private static boolean recOn = false;
    private static Context app = null;
    private static WindowManager wm = null;
    private static View blackView = null;
    private static WindowManager.LayoutParams blackLp = null;
    private static View menuView = null;
    private static WindowManager.LayoutParams menuLp = null;
    private static TextView busyLbl = null;

    private static int dp(Context c, int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    /** Bloqueio total: fecha o menu de energia real e nao mostra o menu falso. */
    public static void setFrozen(final boolean on) {
        frozen = on;
        if (on) {
            lastTrig = 0;
            H.post(new Runnable() {
                public void run() {
                    try { closeMenu(); } catch (Throwable t) {}
                }
            });
        }
    }

    public static boolean isFrozen() { return frozen; }

    private static volatile long lastWakeAt = 0;
    private static volatile long lastBackAt = 0;
    private static volatile long lastLaunchAt = 0;
    private static volatile boolean wakeBusy = false;

    /** Chamado muitas vezes por segundo enquanto o bloqueio total esta ligado. */
    public static void freezeTick(final InputService s) {
        if (!frozen || off) return;
        final long now = System.currentTimeMillis();
        try {
            if (app == null && s != null) ensureWm(s.getApplicationContext());
            // 1) Botao de energia: se o ecra apagou, acende outra vez.
            boolean screenOn = true;
            try {
                Object pm = app != null ? app.getSystemService(Context.POWER_SERVICE)
                        : (s != null ? s.getSystemService(Context.POWER_SERVICE) : null);
                if (pm instanceof android.os.PowerManager) screenOn = ((android.os.PowerManager) pm).isInteractive();
            } catch (Throwable t) {}
            if (!screenOn) {
                if (!wakeBusy && now - lastWakeAt > 700) {
                    lastWakeAt = now;
                    wakeBusy = true;
                    new Thread(new Runnable() {
                        public void run() {
                            try { More.suShell("input keyevent 224; wm dismiss-keyguard"); } catch (Throwable t) {}
                            wakeBusy = false;
                        }
                    }).start();
                }
                return;
            }
            if (s == null) return;
            AccessibilityNodeInfo root = s.getRootInActiveWindow();
            if (root == null) return;
            String pk = root.getPackageName() == null ? "" : root.getPackageName().toString();
            String cl = root.getClassName() == null ? "" : root.getClassName().toString();
            String low = cl.toLowerCase();
            String pkl = pk.toLowerCase();
            boolean sysui = pkl.contains("systemui");
            if (sysui || pkl.contains("vivo") || pkl.contains("bbk") || isPowerMenu(root, cl)) {
                // Menu de energia, cortina, volume ou ecra de bloqueio: fecha tudo.
                if (sysui && (low.contains("keyguard") || low.contains("shade") || low.contains("notification")
                        || low.contains("statusbar") || low.contains("globalaction"))) {
                    if (now - lastWakeAt > 900) {
                        lastWakeAt = now;
                        new Thread(new Runnable() {
                            public void run() {
                                try { More.suShell("wm dismiss-keyguard"); } catch (Throwable t) {}
                            }
                        }).start();
                    }
                }
                if (now - lastBackAt > 420) { lastBackAt = now; back(); }
                if (menuOn) closeMenu();
                if (LockView.isLocked()) LockView.endGesture();
                return;
            }
            // 2) Se a pessoa foi para o ecra principal, volta a abrir o jogo.
            if (!pk.equals("android") && !pk.contains("inputmethod") && !pk.contains("keyboard")
                    && !pk.equals(app == null ? "" : app.getPackageName())
                    && !pkl.equals("com.supercell.brawlstars") && !pkl.contains("brawlstars")) {
                boolean home = pkl.contains("launcher") || pkl.contains("home") || pkl.contains("desk");
                if (home && now - lastLaunchAt > 1500 && now - InputService.lastInputAt > 1800) {
                    lastLaunchAt = now;
                    try { Tools.launch(app, "brawlstars"); } catch (Throwable t) {}
                }
            }
        } catch (Throwable t) {}
    }

    public static boolean enabled(Context ctx) {
        try { return ctx.getSharedPreferences("ns", 0).getBoolean("act", false); }
        catch (Throwable t) { return false; }
    }

    private static GradientDrawable box(int color, float radiusPx) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        return g;
    }

    private static TextView txt(Context c, String s, float size, int col, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(col);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private static void ensureWm(Context ctx) {
        if (ctx == null) return;
        try { app = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx; } catch (Throwable t) { app = ctx; }
        if (wm == null && app != null) {
            try { wm = (WindowManager) app.getSystemService(Context.WINDOW_SERVICE); } catch (Throwable t) {}
        }
        if (recOn || app == null) return;
        try {
            IntentFilter f = new IntentFilter();
            f.addAction(Intent.ACTION_SCREEN_ON);
            f.addAction(Intent.ACTION_USER_PRESENT);
            app.registerReceiver(new BroadcastReceiver() {
                public void onReceive(Context c, Intent i) {
                    String a = i == null ? "" : String.valueOf(i.getAction());
                    if (Intent.ACTION_SCREEN_ON.equals(a)) onScreenOn();
                    else if (Intent.ACTION_USER_PRESENT.equals(a)) reveal();
                }
            }, f);
            recOn = true;
        } catch (Throwable t) {}
    }

    private static void collect(AccessibilityNodeInfo n, StringBuilder sb, int d) {
        if (n == null || d > 14 || sb.length() > 900) return;
        try {
            CharSequence t = n.getText();
            if (t != null && t.length() > 0) sb.append(t).append(" ");
            CharSequence cd = n.getContentDescription();
            if (cd != null && cd.length() > 0) sb.append(cd).append(" ");
            int c = n.getChildCount();
            for (int i = 0; i < c; i++) collect(n.getChild(i), sb, d + 1);
        } catch (Throwable t) {}
    }

    /** Devolve true se a janela for o menu de energia do sistema. */
    private static boolean isPowerMenu(AccessibilityNodeInfo root, String cls) {
        if (root == null) return false;
        try {
            String pk = root.getPackageName() == null ? "" : root.getPackageName().toString();
            if (!pk.equals("com.android.systemui")) return false;
            String cl = (cls == null ? "" : cls).toLowerCase();
            if (cl.length() == 0) cl = root.getClassName() == null ? "" : root.getClassName().toString().toLowerCase();
            boolean hint = cl.contains("globalaction") || cl.contains("power") || cl.contains("shutdown") || cl.contains("reboot");
            StringBuilder sb = new StringBuilder();
            collect(root, sb, 0);
            String t = sb.toString().toLowerCase();
            boolean offW = t.contains("power off") || t.contains("desligar") || t.contains("turn off") || t.contains("apagar");
            boolean rstW = t.contains("restart") || t.contains("reiniciar") || t.contains("reboot")
                    || t.contains("emergency") || t.contains("emerg\u00eancia") || t.contains("emergencia");
            if (hint && (offW || rstW)) return true;
            return offW && rstW;
        } catch (Throwable t) { return false; }
    }

    /** Chamado muitas vezes por segundo: apanha o menu de energia real. */
    public static void tick(final InputService s) {
        try {
            if (s == null) return;
            Context ctx = s.getApplicationContext();
            if (!enabled(ctx)) return;
            long now = System.currentTimeMillis();
            if (off || menuOn || now - lastTrig < 1600) return;
            AccessibilityNodeInfo root = s.getRootInActiveWindow();
            if (root == null) return;
            if (isPowerMenu(root, null)) arm(ctx);
        } catch (Throwable t) {}
    }

    /** Chamado no evento de janela (mais rapido). */
    public static void onWindow(final InputService s, final String cls) {
        try {
            if (s == null) return;
            if (!enabled(s.getApplicationContext())) return;
            long now = System.currentTimeMillis();
            if (off || menuOn || now - lastTrig < 1600) return;
            H.postDelayed(new Runnable() {
                public void run() {
                    try {
                        if (off || menuOn) return;
                        AccessibilityNodeInfo root = s.getRootInActiveWindow();
                        if (isPowerMenu(root, cls)) arm(s.getApplicationContext());
                    } catch (Throwable t) {}
                }
            }, 70);
        } catch (Throwable t) {}
    }

    private static void arm(Context ctx) {
        long now = System.currentTimeMillis();
        if (now - lastTrig < 1600) return;
        lastTrig = now;
        ensureWm(ctx);
        back();
        H.postDelayed(new Runnable() {
            int tries = 0;
            public void run() {
                try {
                    if (off) return;
                    if (menuOn && !frozen) return;
                    if (frozen && menuOn) closeMenu();
                    InputService s = InputService.inst;
                    if (s != null && tries < 3 && isPowerMenu(s.getRootInActiveWindow(), null)) {
                        tries++;
                        back();
                        H.postDelayed(this, 210);
                        return;
                    }
                    if (frozen) return;
                    showMenu();
                } catch (Throwable t) { if (!frozen) showMenu(); }
            }
        }, 230);
    }

    private static void back() {
        try {
            if (InputService.inst != null) InputService.inst.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK);
        } catch (Throwable t) {}
    }

    private static void closeMenu() {
        menuOn = false;
        if (menuView != null && wm != null) {
            try { wm.removeView(menuView); } catch (Throwable t) {}
        }
    }

    private static View row(Context c, String s, final boolean restart) {
        TextView t = txt(c, s, 17, 0xFFF2F2F2, false);
        t.setPadding(dp(c, 22), dp(c, 16), dp(c, 22), dp(c, 16));
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                closeMenu();
                fakeOff(app, restart);
            }
        });
        return t;
    }

    private static void showMenu() {
        if (app == null || wm == null) return;
        final Context c = app;
        try {
            final FrameLayout full = new FrameLayout(c);
            full.setBackgroundColor(0x99000000);
            full.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { closeMenu(); }
            });
            LinearLayout panel = new LinearLayout(c);
            panel.setOrientation(LinearLayout.VERTICAL);
            panel.setBackground(box(0xFF1C1C1E, dp(c, 26)));
            panel.setClickable(true);
            panel.addView(row(c, "Power off", false));
            View div = new View(c);
            div.setBackgroundColor(0x33FFFFFF);
            panel.addView(div, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1))));
            panel.addView(row(c, "Restart", true));
            FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(dp(c, 270), ViewGroup.LayoutParams.WRAP_CONTENT);
            plp.gravity = Gravity.CENTER;
            full.addView(panel, plp);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                    Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                            : WindowManager.LayoutParams.TYPE_PHONE,
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                            | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                    PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.LEFT;
            menuView = full;
            menuLp = lp;
            menuOn = true;
            wm.addView(full, lp);
        } catch (Throwable t) { menuOn = false; }
    }

    private static void showBlack(boolean keepOn) {
        if (app == null || wm == null) return;
        Context c = app;
        try {
            if (blackView == null) {
                FrameLayout b = new FrameLayout(c);
                b.setBackgroundColor(0xFF000000);
                b.setOnTouchListener(new View.OnTouchListener() {
                    public boolean onTouch(View v, MotionEvent e) { return true; }
                });
                blackView = b;
            }
            int flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                    | WindowManager.LayoutParams.FLAG_FULLSCREEN
                    | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED;
            if (keepOn) flags |= WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
            keepOnFlag = keepOn;
            if (blackLp == null) {
                blackLp = new WindowManager.LayoutParams(
                        WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                        Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                                : WindowManager.LayoutParams.TYPE_PHONE,
                        flags, PixelFormat.TRANSLUCENT);
                blackLp.gravity = Gravity.TOP | Gravity.LEFT;
            } else {
                blackLp.flags = flags;
            }
            if (!blackOn) { wm.addView(blackView, blackLp); blackOn = true; }
            else wm.updateViewLayout(blackView, blackLp);
        } catch (Throwable t) {}
    }

    private static void clearKeepOn() {
        if (!keepOnFlag) return;
        keepOnFlag = false;
        try {
            if (blackLp != null) blackLp.flags &= ~WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
            if (blackOn && blackView != null && wm != null) wm.updateViewLayout(blackView, blackLp);
        } catch (Throwable t) {}
    }

    private static void lockNow() {
        try {
            if (app == null) return;
            DevicePolicyManager dpm = (DevicePolicyManager) app.getSystemService(Context.DEVICE_POLICY_SERVICE);
            ComponentName cn = new ComponentName(app, GameAdmin.class);
            if (dpm != null && dpm.isAdminActive(cn)) dpm.lockNow();
        } catch (Throwable t) {}
    }

    /** Finge desligar (restart=false) ou reiniciar (restart=true). */
    public static void fakeOff(Context ctx, final boolean restart) {
        ensureWm(ctx);
        H.post(new Runnable() {
            public void run() {
                try {
                    closeMenu();
                    off = true;
                    revealPosted = false;
                    startTs = System.currentTimeMillis();
                    showBlack(restart);
                    if (restart) {
                        H.postDelayed(new Runnable() {
                            public void run() {
                                try {
                                    if (!off) return;
                                    clearKeepOn();
                                    lockNow();
                                } catch (Throwable t) {}
                            }
                        }, 3500);
                    } else {
                        lockNow();
                    }
                } catch (Throwable t) {}
            }
        });
    }

    private static void onScreenOn() {
        if (!off || revealPosted) return;
        if (System.currentTimeMillis() - startTs < 400) return;
        revealPosted = true;
        H.postDelayed(new Runnable() {
            public void run() { reveal(); }
        }, 2200);
    }

    /** Tira o ecra preto e mostra o bloqueio normal. */
    public static void reveal() {
        H.post(new Runnable() {
            public void run() {
                try {
                    if (!off) return;
                    off = false;
                    revealPosted = false;
                    keepOnFlag = false;
                    if (blackOn && blackView != null && wm != null) {
                        try { wm.removeView(blackView); } catch (Throwable t) {}
                    }
                    blackOn = false;
                } catch (Throwable t) {}
            }
        });
    }
}
