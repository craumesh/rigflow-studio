package com.ownProject.rigflow.editor.lib.lame;

public final class LameFft {
    private static float[] window = new float[1024];
    private static float[] windowShort = new float[128];

    public void init() {
        int i;
        for (i = 0; i < 1024; ++i) {
            LameFft.window[i] = (float)(0.42 - 0.5 * Math.cos(Math.PI * 2 * (i + 0.5) / 1024.0) + 0.08 * Math.cos(Math.PI * 4 * (i + 0.5) / 1024.0));
        }
        for (i = 0; i < 128; ++i) {
            LameFft.windowShort[i] = (float)(0.5 * (1.0 - Math.cos(Math.PI * 2 * (i + 0.5) / 256.0)));
        }
    }
}

