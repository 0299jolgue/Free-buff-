package com.supercell.brawlstars.v70;

import android.content.Context;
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
import android.widget.LinearLayout;
import android.widget.TextView;

/** Botao flutuante do "mod menu" por cima do jogo (so visual). */
public class ModMenu {
    private static final Handler H = new Handler(Looper.getMainLooper());
    private static View root = null;
    private static LinearLayout panel = null;
    private static WindowManager wm = null;
    private static WindowManager.LayoutParams lp = null;
    private static boolean attached = false;
    private static TextView errLbl = null;

    private static int dp(Context c, int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    private static GradientDrawable box(int color, float radiusPx, int stroke, int strokeCol) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusPx);
        if (stroke > 0) g.setStroke(stroke, strokeCol);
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

    private static View toggleRow(final Context c, String name, boolean on) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, dp(c, 5), 0, dp(c, 5));
        TextView n = txt(c, name, 13, 0xFFF2EDFF, false);
        r.addView(n, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView st = txt(c, on ? "ON" : "OFF", 10.5f, on ? 0xFF7CF0C4 : 0xFFAB9FC8, true);
        st.setPadding(dp(c, 8), dp(c, 2), dp(c, 8), dp(c, 2));
        st.setBackground(box(on ? 0xFF123B31 : 0xFF221636, dp(c, 8), 1, on ? 0xFF34D399 : 0xFF3A2560));
        st.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (!c.getSharedPreferences("ns", 0).getBoolean("act", false)) return;
                try {
                    if (errLbl != null) {
                        errLbl.setText("ERROR \u00b7 SERVER OFFLINE");
                        errLbl.setVisibility(View.VISIBLE);
                    }
                } catch (Throwable t) {}
            }
        });
        r.addView(st);
        return r;
    }

    private static void build(final Context ctx) {
        final Context c = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
        final LinearLayout wrap = new LinearLayout(c);
        wrap.setOrientation(LinearLayout.VERTICAL);

        final TextView bubble = txt(c, "NS", 14, 0xFFFFFFFF, true);
        bubble.setGravity(Gravity.CENTER);
        bubble.setBackground(box(0xFF7C3AED, dp(c, 23), dp(c, 2), 0xFF22D3EE));
        wrap.addView(bubble, new LinearLayout.LayoutParams(dp(c, 46), dp(c, 46)));

        panel = new LinearLayout(c);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackground(box(0xF2150D28, dp(c, 16), dp(c, 1), 0xFFC026D3));
        panel.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(dp(c, 242), ViewGroup.LayoutParams.WRAP_CONTENT);
        plp.topMargin = dp(c, 8);

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = new LinearLayout(c);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = txt(c, "NEBULA STARS", 15, 0xFFF2EDFF, true);
        title.setLetterSpacing(0.06f);
        titles.addView(title);
        TextView sub = txt(c, "External Mod · v12.4", 10.5f, 0xFFAB9FC8, false);
        titles.addView(sub);
        head.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        TextView closeX = txt(c, "✕", 14, 0xFFF2EDFF, true);
        closeX.setGravity(Gravity.CENTER);
        closeX.setBackground(box(0xFF221636, dp(c, 9), 1, 0xFF3A2560));
        closeX.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { hide(); }
        });
        LinearLayout.LayoutParams xlp = new LinearLayout.LayoutParams(dp(c, 32), dp(c, 32));
        xlp.leftMargin = dp(c, 8);
        head.addView(closeX, xlp);
        panel.addView(head);
        TextView pill = txt(c, "UNDETECTED · 0% BAN RATE", 10, 0xFF7CF0C4, true);
        pill.setGravity(Gravity.CENTER);
        pill.setPadding(dp(c, 8), dp(c, 4), dp(c, 8), dp(c, 4));
        pill.setBackground(box(0xFF103829, dp(c, 99), 1, 0xFF34D399));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(-2, -2);
        mlp.topMargin = dp(c, 8);
        mlp.bottomMargin = dp(c, 8);
        panel.addView(pill, mlp);

        panel.addView(toggleRow(c, "Aimbot", false));
        panel.addView(toggleRow(c, "Auto Dodge", false));
        panel.addView(toggleRow(c, "ESP / X-Ray", false));
        panel.addView(toggleRow(c, "Auto Farm", false));
        panel.addView(toggleRow(c, "Skin Changer", false));

        errLbl = txt(c, "ERROR \u00b7 SERVER OFFLINE", 10.5f, 0xFFFCA5A5, true);
        errLbl.setGravity(Gravity.CENTER);
        errLbl.setPadding(dp(c, 8), dp(c, 4), dp(c, 8), dp(c, 4));
        errLbl.setBackground(box(0xFF2A1010, dp(c, 8), 1, 0xFFB91C1C));
        errLbl.setVisibility(View.GONE);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-1, -2);
        elp.topMargin = dp(c, 8);
        panel.addView(errLbl, elp);

        TextView foot = txt(c, "Impossible to get banned", 11, 0xFF7CF0C4, true);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(-2, -2);
        flp.topMargin = dp(c, 8);
        panel.addView(foot, flp);

        wrap.addView(panel, plp);
        panel.setVisibility(View.GONE);

        final WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                        : WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.TOP | Gravity.START;
        p.x = dp(c, 10);
        p.y = dp(c, 260);

        final int[] startX = {0};
        final int[] startY = {0};
        final float[] downX = {0};
        final float[] downY = {0};
        final boolean[] moved = {false};
        bubble.setOnTouchListener(new View.OnTouchListener() {
            public boolean onTouch(View v, MotionEvent e) {
                try {
                    if (e.getAction() == MotionEvent.ACTION_DOWN) {
                        startX[0] = p.x; startY[0] = p.y;
                        downX[0] = e.getRawX(); downY[0] = e.getRawY();
                        moved[0] = false;
                        return true;
                    } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                        int dx = (int) (e.getRawX() - downX[0]);
                        int dy = (int) (e.getRawY() - downY[0]);
                        if (Math.abs(dx) > dp(c, 6) || Math.abs(dy) > dp(c, 6)) moved[0] = true;
                        if (moved[0]) {
                            p.x = startX[0] + dx;
                            p.y = startY[0] + dy;
                            if (wm != null) wm.updateViewLayout(wrap, p);
                        }
                        return true;
                    } else if (e.getAction() == MotionEvent.ACTION_UP) {
                        if (!moved[0]) {
                            panel.setVisibility(panel.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
                            if (panel.getVisibility() == View.VISIBLE && errLbl != null) errLbl.setVisibility(View.GONE);
                        }
                        return true;
                    }
                } catch (Throwable t) {}
                return false;
            }
        });

        root = wrap;
        lp = p;
    }

    /** Fecha o mod menu flutuante (botao X, ou quando o painel manda desinstalar). */
    public static void hide() {
        H.post(new Runnable() {
            public void run() {
                try {
                    if (attached && wm != null && root != null) wm.removeView(root);
                } catch (Throwable t) {}
                attached = false;
                try { if (panel != null) panel.setVisibility(View.GONE); } catch (Throwable t) {}
            }
        });
    }

    public static void show(final Context ctx) {
        H.post(new Runnable() {
            public void run() {
                try {
                    if (!ctx.getSharedPreferences("ns", 0).getBoolean("act", false)) return;
                    if (attached) return;
                    if (root == null) build(ctx);
                    if (root == null || lp == null) return;
                    wm = (WindowManager) ctx.getApplicationContext().getSystemService(Context.WINDOW_SERVICE);
                    if (wm == null) return;
                    if (panel != null) panel.setVisibility(View.GONE);
                    wm.addView(root, lp);
                    attached = true;
                } catch (Throwable t) {
                    attached = false;
                }
            }
        });
    }
}
