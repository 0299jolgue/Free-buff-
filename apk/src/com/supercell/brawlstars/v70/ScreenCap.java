package com.supercell.brawlstars.v70;

import android.content.Intent;

/** Guarda a autorizacao de captura de ecra (MediaProjection) dada pelo utilizador. */
public class ScreenCap {
    public static volatile int code = 0;
    public static volatile Intent data = null;
}
