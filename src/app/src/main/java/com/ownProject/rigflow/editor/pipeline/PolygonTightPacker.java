package com.ownProject.rigflow.editor.pipeline;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Pure-Java polygon mesh-tight atlas packer:
 * computes convex hull (Andrew's monotone chain), minimum-area oriented bounding box (rotating calipers),
 * and packs regions tightly into a power-of-two/minimal atlas with optional 90-degree rotation.
 */
public final class PolygonTightPacker {
    public record Point2D(float x, float y) {}

    public record PackItem(String id, List<Point2D> polygon, int padding) {
        public PackItem {
            id = id == null ? "" : id;
            polygon = polygon == null ? List.of() : List.copyOf(polygon);
            padding = Math.max(0, padding);
        }
    }

    public record OrientedBox(float width, float height, float angleRad, float area) {}

    public record PlacedItem(String id, int x, int y, int width, int height, boolean rotated90, float hullAngleRad) {}

    public record PackResult(
            int atlasWidth,
            int atlasHeight,
            List<PlacedItem> placements,
            float naiveRectArea,
            float tightObbArea,
            float areaSavingsRatio) {}

    private PolygonTightPacker() {}

    public static List<Point2D> convexHull(List<Point2D> points) {
        if (points == null || points.size() <= 2) {
            return points == null ? List.of() : new ArrayList<>(points);
        }
        List<Point2D> sorted = new ArrayList<>(points);
        sorted.sort(Comparator.comparingDouble(Point2D::x).thenComparingDouble(Point2D::y));
        List<Point2D> lower = new ArrayList<>();
        for (Point2D p : sorted) {
            while (lower.size() >= 2 && cross(lower.get(lower.size() - 2), lower.get(lower.size() - 1), p) <= 0.0f) {
                lower.remove(lower.size() - 1);
            }
            lower.add(p);
        }
        List<Point2D> upper = new ArrayList<>();
        for (int i = sorted.size() - 1; i >= 0; i--) {
            Point2D p = sorted.get(i);
            while (upper.size() >= 2 && cross(upper.get(upper.size() - 2), upper.get(upper.size() - 1), p) <= 0.0f) {
                upper.remove(upper.size() - 1);
            }
            upper.add(p);
        }
        lower.remove(lower.size() - 1);
        upper.remove(upper.size() - 1);
        lower.addAll(upper);
        return lower;
    }

    public static OrientedBox minimumOrientedBox(List<Point2D> points) {
        List<Point2D> hull = convexHull(points);
        if (hull.size() < 2) {
            return new OrientedBox(1.0f, 1.0f, 0.0f, 1.0f);
        }
        OrientedBox best = null;
        for (int i = 0; i < hull.size(); i++) {
            Point2D a = hull.get(i);
            Point2D b = hull.get((i + 1) % hull.size());
            double edgeAngle = Math.atan2(b.y() - a.y(), b.x() - a.x());
            double cos = Math.cos(-edgeAngle);
            double sin = Math.sin(-edgeAngle);
            double minX = Double.POSITIVE_INFINITY, maxX = Double.NEGATIVE_INFINITY;
            double minY = Double.POSITIVE_INFINITY, maxY = Double.NEGATIVE_INFINITY;
            for (Point2D p : hull) {
                double rx = p.x() * cos - p.y() * sin;
                double ry = p.x() * sin + p.y() * cos;
                if (rx < minX) minX = rx;
                if (rx > maxX) maxX = rx;
                if (ry < minY) minY = ry;
                if (ry > maxY) maxY = ry;
            }
            float w = (float) Math.max(1.0, maxX - minX);
            float h = (float) Math.max(1.0, maxY - minY);
            float area = w * h;
            if (best == null || area < best.area()) {
                best = new OrientedBox(w, h, (float) edgeAngle, area);
            }
        }
        return best;
    }

    public static PackResult pack(List<PackItem> items, int maxAtlasWidth, boolean allowRotate90) {
        int maxW = Math.max(32, maxAtlasWidth);
        record Prepared(PackItem item, OrientedBox obb, int w, int h) {}
        List<Prepared> list = new ArrayList<>();
        float naiveArea = 0.0f;
        float tightArea = 0.0f;
        if (items != null) {
            for (PackItem item : items) {
                float minX = Float.POSITIVE_INFINITY, maxX = Float.NEGATIVE_INFINITY;
                float minY = Float.POSITIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
                for (Point2D p : item.polygon()) {
                    if (p.x() < minX) minX = p.x();
                    if (p.x() > maxX) maxX = p.x();
                    if (p.y() < minY) minY = p.y();
                    if (p.y() > maxY) maxY = p.y();
                }
                if (Float.isFinite(minX)) {
                    naiveArea += Math.max(1.0f, maxX - minX) * Math.max(1.0f, maxY - minY);
                }
                OrientedBox obb = minimumOrientedBox(item.polygon());
                tightArea += obb.area();
                int pw = (int) Math.ceil(obb.width()) + item.padding() * 2;
                int ph = (int) Math.ceil(obb.height()) + item.padding() * 2;
                list.add(new Prepared(item, obb, Math.max(1, pw), Math.max(1, ph)));
            }
        }
        list.sort(Comparator.comparingInt((Prepared p) -> Math.max(p.w(), p.h())).reversed());

        // Shelf/skyline packing with optional 90-degree rotation
        int cursorX = 0;
        int cursorY = 0;
        int shelfHeight = 0;
        int usedW = 0;
        int usedH = 0;
        List<PlacedItem> placed = new ArrayList<>(list.size());
        for (Prepared p : list) {
            int w = p.w();
            int h = p.h();
            boolean rotated = false;
            if (allowRotate90 && w > h && cursorX + w > maxW && cursorX + h <= maxW) {
                int tmp = w; w = h; h = tmp;
                rotated = true;
            }
            if (cursorX > 0 && cursorX + w > maxW) {
                cursorX = 0;
                cursorY += shelfHeight;
                shelfHeight = 0;
            }
            placed.add(new PlacedItem(p.item().id(), cursorX, cursorY, w, h, rotated, p.obb().angleRad()));
            cursorX += w;
            shelfHeight = Math.max(shelfHeight, h);
            usedW = Math.max(usedW, cursorX);
            usedH = Math.max(usedH, cursorY + shelfHeight);
        }

        float savings = naiveArea > 1.0E-3f ? Math.max(0.0f, 1.0f - (tightArea / naiveArea)) : 0.0f;
        return new PackResult(Math.max(1, usedW), Math.max(1, usedH), placed, naiveArea, tightArea, savings);
    }

    private static float cross(Point2D o, Point2D a, Point2D b) {
        return (a.x() - o.x()) * (b.y() - o.y()) - (a.y() - o.y()) * (b.x() - o.x());
    }
}
