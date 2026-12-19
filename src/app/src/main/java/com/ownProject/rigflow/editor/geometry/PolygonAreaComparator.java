package com.ownProject.rigflow.editor.geometry;

import com.ownProject.rigflow.editor.lib.clipper.ClipperPath;
import com.ownProject.rigflow.editor.lib.clipper.LongPoint;
import java.util.Comparator;

public final class PolygonAreaComparator implements Comparator {

    public int compare(Object first, Object second) {
        ClipperPath secondPath = (ClipperPath)second;
        ClipperPath clipperPath = (ClipperPath)first;
        LongPoint firstPoint = clipperPath.get(0);
        LongPoint secondFirstPoint = secondPath.get(0);
        int result = Long.compare(firstPoint.y, secondFirstPoint.y);
        return result == 0 ? Long.compare(firstPoint.x, secondFirstPoint.x) : result;
    }
}

