package com.ownProject.rigflow.editor.runtime;

public enum BlendMode {
    normal(770, 1, 771),
    additive(770, 1, 1),
    multiply(774, 774, 771),
    screen(1, 1, 769);

    private int source;
    private int sourcePMA;
    public int dest;
    public static final BlendMode[] blendModeArray;

    private BlendMode(int source, int sourcePMA, int dest) {
        this.source = source;
        this.sourcePMA = sourcePMA;
        this.dest = dest;
    }

    public final int getSource(boolean premultipliedAlpha) {
        return premultipliedAlpha ? this.sourcePMA : this.source;
    }

    static {
        blendModeArray = BlendMode.values();
    }
}

