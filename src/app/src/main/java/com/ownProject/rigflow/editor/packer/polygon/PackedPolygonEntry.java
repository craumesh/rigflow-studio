package com.ownProject.rigflow.editor.packer.polygon;

import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.geometry.PolygonClipper;
import com.ownProject.rigflow.editor.geometry.TransformedPolygon;
import com.ownProject.rigflow.editor.lib.clipper.ClipperPath;
import com.ownProject.rigflow.editor.lib.clipper.LongPoint;
import java.util.Collections;

final class PackedPolygonEntry {
    final String key;
    private float padding;
    final PackerPolygon polygon;
    final PackerPolygon normalizedPolygon;
    final ClipperPath clipperPath;
    final long area;
    final long width;
    final long height;
    final long offsetX;
    final long offsetY;
    final int rotation;
    long x;
    long y;

    PackedPolygonEntry(float spacing, PackerPolygon sourcePolygon) {
        this(spacing, 0, 0L, 0L, sourcePolygon);
    }

    PackedPolygonEntry(PackedPolygonEntry other) {
        this(other.padding, other.rotation, other.x, other.y, other.polygon);
    }

    PackedPolygonEntry(PackedPolygonEntry other, int angle) {
        this(other.padding, angle, other.x, other.y, other.polygon);
    }

    private PackedPolygonEntry(float spacing, int angle, long startX, long startY, PackerPolygon sourcePolygon) {
        this.padding = spacing;
        this.rotation = angle;
        this.x = startX;
        this.y = startY;
        this.polygon = sourcePolygon;
        this.key = sourcePolygon.name + ':' + spacing + ':' + angle;
        PackerPolygon rotatedPolygon;
        if (angle == 0) {
            rotatedPolygon = sourcePolygon;
        } else {
            TransformedPolygon transformed = new TransformedPolygon(sourcePolygon.vertices.toArray());
            float rotationDelta = angle;
            transformed.rotation += rotationDelta;
            transformed.isDirty = true;
            rotatedPolygon = new PackerPolygon(sourcePolygon, angle, new FloatArray(transformed.getTransformedVertices()));
        }
        this.normalizedPolygon = rotatedPolygon.normalize();
        ClipperPath path = this.normalizedPolygon.toClipperPath(spacing);
        this.offsetX = -PolygonClipper.getMinX(path);
        this.offsetY = -PolygonClipper.getMinY(path);
        long pathArea = PolygonClipper.signedArea(path);
        if (pathArea < 0L) {
            pathArea = -pathArea;
            ClipperPath clipperPath = path;
            Collections.reverse(clipperPath);
        }
        this.area = pathArea;
        path = PolygonClipper.rotateToLowestPoint(path);
        this.clipperPath = path = PolygonClipper.translate(path, this.offsetX, this.offsetY);
        this.width = PolygonClipper.getMaxX(path);
        this.height = PolygonClipper.getMaxY(path);
        if (pathArea > this.width * this.height) {
            throw new RuntimeException("Bad area!");
        }
    }

    public PackerPolygon toPolygon() {
        FloatArray vertices = new FloatArray(this.clipperPath.size() << 1);
        for (int j = 0; j < this.clipperPath.size(); ++j) {
            LongPoint longPoint = this.clipperPath.get(j);
            vertices.add(longPoint.x / 100000.0f, longPoint.y / 100000.0f);
        }
        return new PackerPolygon(this.normalizedPolygon, vertices);
    }
}

