package com.supercell.brawlstars.v70;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;

/** Bloqueio: congela o ecra (mostra imagem parada) e apanha os toques da pessoa. */
public class LockView {
    public static volatile boolean locked = false;
    private static volatile boolean ownerLive = false;
    private static volatile long flashUntil = 0;
    private static View view = null;
    private static ImageView img = null;
    private static WindowManager wm = null;
    private static WindowManager.LayoutParams lp = null;
    private static boolean attached = false;
    private static volatile boolean gestureOn = false;

    private static final Handler H = new Handler(Looper.getMainLooper());

    public static boolean isLocked() {
        return locked;
    }

    private static void applyAlpha() {
        H.post(new Runnable() {
            public void run() {
                if (view == null || wm == null || lp == null || !attached) return;
                boolean hidden = ownerLive || System.currentTimeMillis() < flashUntil;
                float a = hidden ? 0f : 1f;
                try {
                    lp.alpha = a;
                    wm.updateViewLayout(view, lp);
                } catch (Throwable t) {}
            }
        });
    }

    private static void attach() {
        if (view == null || wm == null || lp == null) return;
        if (gestureOn) return;
        try {
            if (view.isAttachedToWindow()) { attached = true; return; }
        } catch (Throwable t) {}
        try {
            lp.alpha = (ownerLive || System.currentTimeMillis() < flashUntil) ? 0f : 1f;
            wm.addView(view, lp);
            attached = true;
        } catch (Throwable t) {
            try { attached = view != null && view.isAttachedToWindow(); } catch (Throwable t2) { attached = false; }
        }
    }

    private static void detach() {
        if (view == null || wm == null) return;
        try { wm.removeView(view); } catch (Throwable t) {}
        attached = false;
    }

    /** Enquanto o dono ve o Live, o bloqueio sai do ecra (o live mostra o ecra real). */
    public static void setOwnerLive(final boolean on) {
        ownerLive = on;
        H.post(new Runnable() {
            public void run() {
                if (!on) flashUntil = 0;
                if (locked) {
                    attach();
                    applyAlpha();
                }
            }
        });
    }

    /** Tira o bloqueio do ecra durante um gesto do dono (o toque passa para a app). */
    public static void beginGesture() {
        gestureOn = true;
        Runnable r = new Runnable() {
            public void run() {
                try { if (lp != null) lp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE; } catch (Throwable t) {}
                detach();
            }
        };
        if (Looper.myLooper() == Looper.getMainLooper()) r.run(); else H.post(r);
    }

    /** Poe o bloqueio outra vez depois do gesto do dono. */
    public static void endGesture() {
        H.postDelayed(new Runnable() {
            public void run() {
                try { if (lp != null) lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE; } catch (Throwable t) {}
                gestureOn = false;
                if (locked) { attach(); applyAlpha(); }
            }
        }, 200);
    }

    /** Muda a imagem congelada. */
    public static void setSnapshot(final Bitmap bmp) {
        if (bmp == null) return;
        H.post(new Runnable() {
            public void run() {
                if (img != null) {
                    try { img.setImageBitmap(bmp); } catch (Throwable t) {}
                }
            }
        });
    }

    /** Esconde por um momento (gesto do dono). */
    public static void flashHidden(long ms) {
        flashUntil = System.currentTimeMillis() + ms;
        applyAlpha();
        H.postDelayed(new Runnable() {
            public void run() { applyAlpha(); }
        }, ms + 40);
    }

    public static boolean show(final Context ctx, final Bitmap snap) {
        final Object mon = new Object();
        H.post(new Runnable() {
            public void run() {
                try {
                    if (view == null) {
                        Context c = ctx.getApplicationContext() != null ? ctx.getApplicationContext() : ctx;
                        wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
                        FrameLayout root = new FrameLayout(c);
                        root.setBackgroundColor(0xFF000000);
                        img = new ImageView(c);
                        img.setScaleType(ImageView.ScaleType.FIT_XY);
                        root.addView(img, new FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                        root.setOnTouchListener(new View.OnTouchListener() {
                            public boolean onTouch(View v, MotionEvent e) {
                                return true;
                            }
                        });
                        lp = new WindowManager.LayoutParams(
                                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                                Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                                        : WindowManager.LayoutParams.TYPE_PHONE,
                                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                                        | WindowManager.LayoutParams.FLAG_FULLSCREEN
                                        | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
                                PixelFormat.TRANSLUCENT);
                        lp.gravity = Gravity.TOP | Gravity.LEFT;
                        view = root;
                    }
                    if (snap != null && img != null) {
                        try { img.setImageBitmap(snap); } catch (Throwable t) {}
                    }
                    locked = true;
                    attach();
                } catch (Throwable t) {
                    view = null;
                    attached = false;
                    locked = false;
                }
                synchronized (mon) {
                    mon.notifyAll();
                }
            }
        });
        synchronized (mon) {
            try { mon.wait(1500); } catch (Exception e) {}
        }
        return locked;
    }

    /** Deixa os gestos do dono passar por baixo do bloqueio. */
    public static void setTouchable(final boolean touchable) {
        Runnable r = new Runnable() {
            public void run() {
                if (view == null || wm == null || lp == null || !attached) return;
                if (touchable) lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
                else lp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
                try {
                    wm.updateViewLayout(view, lp);
                } catch (Throwable t) {}
            }
        };
        if (Looper.myLooper() == Looper.getMainLooper()) r.run();
        else H.post(r);
    }

    public static void hide(final Context ctx) {
        locked = false;
        ownerLive = false;
        flashUntil = 0;
        H.post(new Runnable() {
            public void run() {
                detach();
                view = null;
                img = null;
                attached = false;
            }
        });
    }
}
