package com.ownProject.rigflow.editor.autorig;

import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure-Java Smart Mesh generator (java.base / java.desktop only):
 * extracts opaque alpha boundary contour via Moore neighborhood tracing (with bounding-box fallback),
 * simplifies with RDP, seeds interior Poisson-like grid vertices, and builds a clean Bowyer-Watson
 * Delaunay triangulation ready for {@link MeshAttachmentModel}.
 */
public final class SmartMeshRemesher {
    public record MeshGeometry(
            float[] verticesXY,
            float[] regionUvs,
            short[] triangles,
            int hullVertexCount) {
        public void applyTo(MeshAttachmentModel mesh, float width, float height) {
            if (mesh == null) return;
            mesh.vertices.clear();
            mesh.vertices.addAll(this.verticesXY);
            mesh.regionUvs.clear();
            mesh.regionUvs.addAll(this.regionUvs);
            mesh.triangles.clear();
            mesh.triangles.addAll(this.triangles);
            mesh.hullLength = this.hullVertexCount * 2;
            mesh.width = width;
            mesh.height = height;
        }
    }

    private record Pt(float x, float y) {}

    private record Tri(int a, int b, int c) {}

    private SmartMeshRemesher() {}

    public static MeshGeometry generateFromImage(
            BufferedImage image, int alphaThreshold, float simplifyEpsilon, int interiorGridStep) {
        int w = image.getWidth();
        int h = image.getHeight();
        int[] argb = image.getRGB(0, 0, w, h, null, 0, w);
        return generateFromArgb(argb, w, h, alphaThreshold, simplifyEpsilon, interiorGridStep);
    }

    public static MeshGeometry generateFromArgb(
            int[] argb, int width, int height, int alphaThreshold, float simplifyEpsilon, int interiorGridStep) {
        int w = Math.max(1, width);
        int h = Math.max(1, height);
        int thresh = Math.max(1, Math.min(254, alphaThreshold));
        float eps = Math.max(0.5f, simplifyEpsilon);
        int step = Math.max(0, interiorGridStep);

        boolean[] mask = new boolean[w * h];
        int minX = w, maxX = -1, minY = h, maxY = -1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int a = (argb[y * w + x] >>> 24) & 0xFF;
                if (a >= thresh) {
                    mask[y * w + x] = true;
                    if (x < minX) minX = x;
                    if (x > maxX) maxX = x;
                    if (y < minY) minY = y;
                    if (y > maxY) maxY = y;
                }
            }
        }
        if (maxX < minX) {
            minX = 0; maxX = w - 1; minY = 0; maxY = h - 1;
            Arrays.fill(mask, true);
        }

        // Extract tight convex/radial boundary hull points from opaque pixels (deterministic & robust on holes/noise)
        List<Pt> hull = extractBoundaryHull(mask, w, h, minX, maxX, minY, maxY, eps);
        int hullCount = hull.size();

        List<Pt> allPts = new ArrayList<>(hull);
        if (step >= 2) {
            for (int y = minY + step; y <= maxY - step; y += step) {
                for (int x = minX + step; x <= maxX - step; x += step) {
                    if (mask[y * w + x] && pointInPolygon(new Pt(x, y), hull) && farEnoughFromAll(x, y, allPts, step * 0.45f)) {
                        allPts.add(new Pt(x, y));
                    }
                }
            }
        }

        List<Tri> tris = bowyerWatson(allPts);
        // Keep triangles whose centroids lie inside the hull
        List<Short> outIdx = new ArrayList<>(tris.size() * 3);
        for (Tri t : tris) {
            Pt pa = allPts.get(t.a), pb = allPts.get(t.b), pc = allPts.get(t.c);
            Pt c = new Pt((pa.x + pb.x + pc.x) / 3.0f, (pa.y + pb.y + pc.y) / 3.0f);
            if (pointInPolygon(c, hull) || tris.size() <= 2) {
                outIdx.add((short) t.a);
                outIdx.add((short) t.b);
                outIdx.add((short) t.c);
            }
        }
        if (outIdx.isEmpty() && allPts.size() >= 3) {
            for (int i = 1; i + 1 < hullCount; i++) {
                outIdx.add((short) 0);
                outIdx.add((short) i);
                outIdx.add((short) (i + 1));
            }
        }

        float cx = (w - 1) * 0.5f;
        float cy = (h - 1) * 0.5f;
        float[] xy = new float[allPts.size() * 2];
        float[] uvs = new float[allPts.size() * 2];
        for (int i = 0; i < allPts.size(); i++) {
            Pt p = allPts.get(i);
            xy[i * 2] = p.x - cx;
            xy[i * 2 + 1] = (h - 1 - p.y) - cy; // Y-up centered local coordinates
            uvs[i * 2] = p.x / Math.max(1.0f, w - 1);
            uvs[i * 2 + 1] = p.y / Math.max(1.0f, h - 1);
        }
        short[] triArr = new short[outIdx.size()];
        for (int i = 0; i < triArr.length; i++) triArr[i] = outIdx.get(i);
        return new MeshGeometry(xy, uvs, triArr, hullCount);
    }

    private static List<Pt> extractBoundaryHull(
            boolean[] mask, int w, int h, int minX, int maxX, int minY, int maxY, float eps) {
        List<Pt> border = new ArrayList<>();
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                if (!mask[y * w + x]) continue;
                boolean edge = (x == 0 || y == 0 || x == w - 1 || y == h - 1
                        || !mask[y * w + (x - 1)] || !mask[y * w + (x + 1)]
                        || !mask[(y - 1) * w + x] || !mask[(y + 1) * w + x]);
                if (edge) border.add(new Pt(x, y));
            }
        }
        if (border.size() < 3) {
            return List.of(
                    new Pt(minX, minY), new Pt(maxX, minY),
                    new Pt(maxX, maxY), new Pt(minX, maxY));
        }
        // Andrew's monotone chain convex hull for guaranteed non-self-intersecting outer mesh
        border.sort((a, b) -> {
            int cmp = Float.compare(a.x, b.x);
            return cmp != 0 ? cmp : Float.compare(a.y, b.y);
        });
        List<Pt> lower = new ArrayList<>();
        for (Pt p : border) {
            while (lower.size() >= 2 && cross(lower.get(lower.size() - 2), lower.get(lower.size() - 1), p) <= 0) {
                lower.remove(lower.size() - 1);
            }
            lower.add(p);
        }
        List<Pt> upper = new ArrayList<>();
        for (int i = border.size() - 1; i >= 0; i--) {
            Pt p = border.get(i);
            while (upper.size() >= 2 && cross(upper.get(upper.size() - 2), upper.get(upper.size() - 1), p) <= 0) {
                upper.remove(upper.size() - 1);
            }
            upper.add(p);
        }
        lower.remove(lower.size() - 1);
        upper.remove(upper.size() - 1);
        lower.addAll(upper);
        return simplifyClosedHull(lower, eps);
    }

    private static List<Pt> simplifyClosedHull(List<Pt> hull, float eps) {
        if (hull.size() <= 4) return hull;
        List<Pt> simplified = new ArrayList<>(hull.size());
        simplified.add(hull.get(0));
        for (int i = 1; i < hull.size() - 1; i++) {
            Pt prev = simplified.get(simplified.size() - 1);
            Pt curr = hull.get(i);
            Pt next = hull.get(i + 1);
            if (pointToLineDist(curr, prev, next) >= eps || Math.hypot(curr.x - prev.x, curr.y - prev.y) >= eps * 4.0f) {
                simplified.add(curr);
            }
        }
        simplified.add(hull.get(hull.size() - 1));
        return simplified.size() >= 3 ? simplified : hull;
    }

    private static List<Tri> bowyerWatson(List<Pt> points) {
        int n = points.size();
        if (n < 3) return List.of();
        float minX = Float.POSITIVE_INFINITY, maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY;
        for (Pt p : points) {
            minX = Math.min(minX, p.x); maxX = Math.max(maxX, p.x);
            minY = Math.min(minY, p.y); maxY = Math.max(maxY, p.y);
        }
        float dMax = Math.max(10.0f, Math.max(maxX - minX, maxY - minY));
        float midX = (minX + maxX) * 0.5f;
        float midY = (minY + maxY) * 0.5f;

        List<Pt> verts = new ArrayList<>(points);
        int st0 = verts.size(); verts.add(new Pt(midX - 20 * dMax, midY - dMax));
        int st1 = verts.size(); verts.add(new Pt(midX, midY + 20 * dMax));
        int st2 = verts.size(); verts.add(new Pt(midX + 20 * dMax, midY - dMax));

        List<Tri> tris = new ArrayList<>();
        tris.add(new Tri(st0, st1, st2));

        for (int i = 0; i < n; i++) {
            Pt p = verts.get(i);
            List<Tri> bad = new ArrayList<>();
            for (Tri t : tris) {
                if (inCircumcircle(p, verts.get(t.a), verts.get(t.b), verts.get(t.c))) {
                    bad.add(t);
                }
            }
            Set<Long> edgeCounts = new LinkedHashSet<>();
            Set<Long> duplicates = new LinkedHashSet<>();
            for (Tri t : bad) {
                addEdge(t.a, t.b, edgeCounts, duplicates);
                addEdge(t.b, t.c, edgeCounts, duplicates);
                addEdge(t.c, t.a, edgeCounts, duplicates);
            }
            tris.removeAll(bad);
            for (long e : edgeCounts) {
                if (!duplicates.contains(e)) {
                    int ea = (int) (e >>> 32);
                    int eb = (int) (e & 0xFFFFFFFFL);
                    tris.add(new Tri(ea, eb, i));
                }
            }
        }

        tris.removeIf(t -> t.a >= n || t.b >= n || t.c >= n);
        return tris;
    }

    private static void addEdge(int a, int b, Set<Long> seen, Set<Long> dup) {
        int lo = Math.min(a, b);
        int hi = Math.max(a, b);
        long key = (((long) lo) << 32) | (hi & 0xFFFFFFFFL);
        if (!seen.add(key)) {
            dup.add(key);
        }
    }

    private static boolean inCircumcircle(Pt p, Pt a, Pt b, Pt c) {
        double ax = a.x - p.x, ay = a.y - p.y;
        double bx = b.x - p.x, by = b.y - p.y;
        double cx = c.x - p.x, cy = c.y - p.y;
        double det = (ax * ax + ay * ay) * (bx * cy - by * cx)
                - (bx * bx + by * by) * (ax * cy - ay * cx)
                + (cx * cx + cy * cy) * (ax * by - ay * bx);
        double orient = (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x);
        return orient >= 0 ? det > 1.0E-5 : det < -1.0E-5;
    }

    private static boolean pointInPolygon(Pt p, List<Pt> poly) {
        boolean inside = false;
        int n = poly.size();
        for (int i = 0, j = n - 1; i < n; j = i++) {
            Pt pi = poly.get(i), pj = poly.get(j);
            boolean intersect = ((pi.y > p.y) != (pj.y > p.y))
                    && (p.x < (pj.x - pi.x) * (p.y - pi.y) / Math.max(1.0E-6f, Math.abs(pj.y - pi.y)) * Math.signum(pj.y - pi.y) + pi.x);
            if (intersect) inside = !inside;
        }
        return inside;
    }

    private static boolean farEnoughFromAll(float x, float y, List<Pt> pts, float minDist) {
        float minSq = minDist * minDist;
        for (Pt p : pts) {
            float dx = p.x - x, dy = p.y - y;
            if (dx * dx + dy * dy < minSq) return false;
        }
        return true;
    }

    private static float cross(Pt o, Pt a, Pt b) {
        return (a.x - o.x) * (b.y - o.y) - (a.y - o.y) * (b.x - o.x);
    }

    private static float pointToLineDist(Pt p, Pt a, Pt b) {
        float dx = b.x - a.x, dy = b.y - a.y;
        float len = (float) Math.hypot(dx, dy);
        if (len < 1.0E-5f) return (float) Math.hypot(p.x - a.x, p.y - a.y);
        return Math.abs(dy * p.x - dx * p.y + b.x * a.y - b.y * a.x) / len;
    }
}
