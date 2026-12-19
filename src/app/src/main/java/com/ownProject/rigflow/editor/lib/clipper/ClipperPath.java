package com.ownProject.rigflow.editor.lib.clipper;

import java.util.ArrayList;

public final class ClipperPath extends ArrayList<LongPoint> {
    public ClipperPath() {
    }

    public ClipperPath(int initialCapacity) {
        super(initialCapacity);
    }

    private double area() {
        int count = this.size();
        if (count < 3) {
            return 0.0;
        }
        double sum = 0.0;
        int i = 0;
        int j = count - 1;
        while (i < count) {
            sum += ((double)(this.get(j)).x + (double)(this.get(i)).x) * ((double)(this.get(j)).y - (double)(this.get(i)).y);
            j = i++;
        }
        return -sum * 0.5;
    }

    public boolean orientation() {
        return this.area() >= 0.0;
    }
}

