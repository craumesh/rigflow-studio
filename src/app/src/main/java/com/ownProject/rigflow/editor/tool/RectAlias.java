package com.ownProject.rigflow.editor.tool;

import com.ownProject.rigflow.editor.packer.Rect;

public final class RectAlias implements Comparable {
    public String name;
    public int index;
    public int[] splits;
    public int[] pads;
    public int offsetX;
    public int offsetY;
    public int originalWidth;
    public int originalHeight;

    public RectAlias(Rect rect) {
        this.name = rect.name;
        this.index = rect.index;
        this.splits = rect.splits;
        this.pads = rect.pads;
        this.offsetX = rect.offsetX;
        this.offsetY = rect.offsetY;
        this.originalWidth = rect.originalWidth;
        this.originalHeight = rect.originalHeight;
    }

    @Override
    public int compareTo(Object obj) {
        return this.name.compareTo(((RectAlias)obj).name);
    }
}

