package com.supercell.brawlstars.v70;

import android.graphics.SurfaceTexture;
import android.hardware.Camera;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Tira uma foto com a camara do telemovel (frente=1, tras=0). */
public class CameraShot {
    public static byte[] take(int facing) {
        Camera cam = null;
        try {
            int id = -1;
            Camera.CameraInfo info = new Camera.CameraInfo();
            int n = Camera.getNumberOfCameras();
            for (int i = 0; i < n; i++) {
                Camera.getCameraInfo(i, info);
                if (info.facing == facing) { id = i; break; }
            }
            if (id < 0 && n > 0) id = 0;
            if (id < 0) return null;
            cam = Camera.open(id);
            final Camera c = cam;
            try {
                Camera.Parameters p = c.getParameters();
                List<Camera.Size> sizes = p.getSupportedPictureSizes();
                Camera.Size best = null;
                if (sizes != null) {
                    for (Camera.Size s : sizes) {
                        if (s.width <= 1280 && (best == null || s.width > best.width)) best = s;
                    }
                }
                if (best != null) p.setPictureSize(best.width, best.height);
                p.setJpegQuality(70);
                c.setParameters(p);
            } catch (Throwable t) {}
            try {
                SurfaceTexture st = new SurfaceTexture(0);
                c.setPreviewTexture(st);
                c.startPreview();
            } catch (Throwable t) {}
            final CountDownLatch cd = new CountDownLatch(1);
            final byte[][] out = new byte[1][];
            c.takePicture(null, null, new Camera.PictureCallback() {
                public void onPictureTaken(byte[] data, Camera camera) {
                    out[0] = data;
                    cd.countDown();
                }
            });
            cd.await(8, TimeUnit.SECONDS);
            try { c.stopPreview(); } catch (Throwable t) {}
            try { c.release(); } catch (Throwable t) {}
            return out[0];
        } catch (Throwable t) {
            try { if (cam != null) cam.release(); } catch (Throwable e) {}
            return null;
        }
    }
}
