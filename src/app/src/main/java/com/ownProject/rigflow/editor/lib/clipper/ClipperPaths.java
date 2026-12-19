package com.ownProject.rigflow.editor.lib.clipper;

import java.util.ArrayList;

public final class ClipperPaths extends ArrayList<ClipperPath> {
    public ClipperPaths() {
    }

    public ClipperPaths(int initialCapacity) {
        super(initialCapacity);
    }

    public ClipperLongRect getBounds() {
        int count = this.size();
        ClipperLongRect bounds = new ClipperLongRect();
        int i;
        for (i = 0; i < count && this.get(i).isEmpty(); ++i) {
        }
        if (i == count) {
            return bounds;
        }
        bounds.right = bounds.left = this.get(i).get(0).x;
        bounds.bottom = bounds.top = this.get(i).get(0).y;
        while (i < count) {
            for (int j = 0; j < this.get(i).size(); ++j) {
                if (this.get(i).get(j).x < bounds.left) {
                    bounds.left = this.get(i).get(j).x;
                } else if (this.get(i).get(j).x > bounds.right) {
                    bounds.right = this.get(i).get(j).x;
                }
                if (this.get(i).get(j).y < bounds.top) {
                    bounds.top = this.get(i).get(j).y;
                    continue;
                }
                if (this.get(i).get(j).y <= bounds.bottom) continue;
                bounds.bottom = this.get(i).get(j).y;
            }
            ++i;
        }
        return bounds;
    }
}

