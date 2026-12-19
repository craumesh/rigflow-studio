package org.rigflow.editor.packer;

public enum PackingMode {
    grid,
    rectangles,
    polygons;

    public static final PackingMode[] values;

    static {
        values = PackingMode.values();
    }
}

