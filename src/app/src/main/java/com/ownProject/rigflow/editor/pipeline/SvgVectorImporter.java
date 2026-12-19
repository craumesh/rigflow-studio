package com.ownProject.rigflow.editor.pipeline;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure-Java SVG vector importer (java.base only — zero javax.xml dependency).
 * Parses <path d="..."> (M/m/L/l/H/h/V/v/C/c/Q/q/Z/z), <rect>, <circle>, <ellipse>, and <polygon>,
 * flattens cubic/quadratic Bézier curves, and ear-clip triangulates into mesh-ready geometry.
 */
public final class SvgVectorImporter {
    public record SvgShape(
            String id,
            float[] verticesXY,
            short[] triangles,
            int contourVertexCount) {}

    private static final Pattern TAG_PATTERN = Pattern.compile("<(path|rect|circle|ellipse|polygon)\\b([^>]*)>", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTR_PATTERN = Pattern.compile("([a-zA-Z_:][a-zA-Z0-9_.:-]*)\\s*=\\s*\"([^\"]*)\"");
    private static final Pattern PATH_TOKEN = Pattern.compile("[MmLlHhVvCcQqZz]|[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?");
    private static final Pattern NUMBER_TOKEN = Pattern.compile("[-+]?(?:\\d+\\.?\\d*|\\.\\d+)(?:[eE][-+]?\\d+)?");

    private SvgVectorImporter() {}

    public static List<SvgShape> parseSvg(String svgXml, int curveSegments) {
        List<SvgShape> shapes = new ArrayList<>();
        if (svgXml == null || svgXml.isBlank()) {
            return shapes;
        }
        int segs = Math.max(2, curveSegments);
        Matcher tagMatcher = TAG_PATTERN.matcher(svgXml);
        int idx = 0;
        while (tagMatcher.find()) {
            String tag = tagMatcher.group(1).toLowerCase(Locale.ROOT);
            String attrs = tagMatcher.group(2);
            String id = readAttr(attrs, "id");
            if (id == null || id.isBlank()) {
                id = tag + "_" + idx;
            }
            idx++;
            List<float[]> poly = switch (tag) {
                case "rect" -> rectToPoly(attrs);
                case "circle" -> ellipseToPoly(
                        parseFloat(attrs, "cx", 0),
                        parseFloat(attrs, "cy", 0),
                        parseFloat(attrs, "r", 10),
                        parseFloat(attrs, "r", 10),
                        Math.max(8, segs * 2));
                case "ellipse" -> ellipseToPoly(
                        parseFloat(attrs, "cx", 0),
                        parseFloat(attrs, "cy", 0),
                        parseFloat(attrs, "rx", 10),
                        parseFloat(attrs, "ry", 10),
                        Math.max(8, segs * 2));
                case "polygon" -> pointsAttrToPoly(readAttr(attrs, "points"));
                case "path" -> flattenPath(readAttr(attrs, "d"), segs);
                default -> List.of();
            };
            if (poly.size() >= 3) {
                shapes.add(triangulateShape(id, poly));
            }
        }
        return shapes;
    }

    private static List<float[]> rectToPoly(String attrs) {
        float x = parseFloat(attrs, "x", 0.0f);
        float y = parseFloat(attrs, "y", 0.0f);
        float w = Math.max(0.0f, parseFloat(attrs, "width", 0.0f));
        float h = Math.max(0.0f, parseFloat(attrs, "height", 0.0f));
        if (w <= 0.0f || h <= 0.0f) return List.of();
        return List.of(
                new float[] { x, y },
                new float[] { x + w, y },
                new float[] { x + w, y + h },
                new float[] { x, y + h });
    }

    private static List<float[]> ellipseToPoly(float cx, float cy, float rx, float ry, int steps) {
        if (rx <= 0.0f || ry <= 0.0f) return List.of();
        List<float[]> pts = new ArrayList<>(steps);
        for (int i = 0; i < steps; i++) {
            double a = (Math.PI * 2.0 * i) / steps;
            pts.add(new float[] {
                cx + (float) Math.cos(a) * rx,
                cy + (float) Math.sin(a) * ry
            });
        }
        return pts;
    }

    private static List<float[]> pointsAttrToPoly(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        List<Float> nums = new ArrayList<>();
        Matcher m = NUMBER_TOKEN.matcher(raw);
        while (m.find()) {
            nums.add(Float.parseFloat(m.group()));
        }
        List<float[]> pts = new ArrayList<>(nums.size() / 2);
        for (int i = 0; i + 1 < nums.size(); i += 2) {
            pts.add(new float[] { nums.get(i), nums.get(i + 1) });
        }
        return removeConsecutiveDuplicates(pts);
    }

    public static List<float[]> flattenPath(String d, int curveSegments) {
        List<float[]> pts = new ArrayList<>();
        if (d == null || d.isBlank()) return pts;
        List<String> tokens = new ArrayList<>();
        Matcher m = PATH_TOKEN.matcher(d);
        while (m.find()) tokens.add(m.group());

        int i = 0;
        char cmd = 0;
        float cx = 0, cy = 0, sx = 0, sy = 0;
        while (i < tokens.size()) {
            String tok = tokens.get(i);
            if (tok.length() == 1 && Character.isLetter(tok.charAt(0))) {
                cmd = tok.charAt(0);
                i++;
            }
            if (cmd == 0) break;
            boolean rel = Character.isLowerCase(cmd);
            char u = Character.toUpperCase(cmd);
            switch (u) {
                case 'M' -> {
                    if (i + 1 >= tokens.size()) { i = tokens.size(); break; }
                    float x = Float.parseFloat(tokens.get(i++));
                    float y = Float.parseFloat(tokens.get(i++));
                    cx = rel ? cx + x : x;
                    cy = rel ? cy + y : y;
                    sx = cx; sy = cy;
                    pts.add(new float[] { cx, cy });
                    cmd = rel ? 'l' : 'L';
                }
                case 'L' -> {
                    if (i + 1 >= tokens.size()) { i = tokens.size(); break; }
                    float x = Float.parseFloat(tokens.get(i++));
                    float y = Float.parseFloat(tokens.get(i++));
                    cx = rel ? cx + x : x;
                    cy = rel ? cy + y : y;
                    pts.add(new float[] { cx, cy });
                }
                case 'H' -> {
                    if (i >= tokens.size()) break;
                    float x = Float.parseFloat(tokens.get(i++));
                    cx = rel ? cx + x : x;
                    pts.add(new float[] { cx, cy });
                }
                case 'V' -> {
                    if (i >= tokens.size()) break;
                    float y = Float.parseFloat(tokens.get(i++));
                    cy = rel ? cy + y : y;
                    pts.add(new float[] { cx, cy });
                }
                case 'Q' -> {
                    if (i + 3 >= tokens.size()) { i = tokens.size(); break; }
                    float x1 = Float.parseFloat(tokens.get(i++));
                    float y1 = Float.parseFloat(tokens.get(i++));
                    float x2 = Float.parseFloat(tokens.get(i++));
                    float y2 = Float.parseFloat(tokens.get(i++));
                    if (rel) { x1 += cx; y1 += cy; x2 += cx; y2 += cy; }
                    for (int s = 1; s <= curveSegments; s++) {
                        float t = (float) s / curveSegments;
                        float mt = 1.0f - t;
                        pts.add(new float[] {
                            mt * mt * cx + 2 * mt * t * x1 + t * t * x2,
                            mt * mt * cy + 2 * mt * t * y1 + t * t * y2
                        });
                    }
                    cx = x2; cy = y2;
                }
                case 'C' -> {
                    if (i + 5 >= tokens.size()) { i = tokens.size(); break; }
                    float x1 = Float.parseFloat(tokens.get(i++));
                    float y1 = Float.parseFloat(tokens.get(i++));
                    float x2 = Float.parseFloat(tokens.get(i++));
                    float y2 = Float.parseFloat(tokens.get(i++));
                    float x3 = Float.parseFloat(tokens.get(i++));
                    float y3 = Float.parseFloat(tokens.get(i++));
                    if (rel) { x1 += cx; y1 += cy; x2 += cx; y2 += cy; x3 += cx; y3 += cy; }
                    for (int s = 1; s <= curveSegments; s++) {
                        float t = (float) s / curveSegments;
                        float mt = 1.0f - t;
                        pts.add(new float[] {
                            mt * mt * mt * cx + 3 * mt * mt * t * x1 + 3 * mt * t * t * x2 + t * t * t * x3,
                            mt * mt * mt * cy + 3 * mt * mt * t * y1 + 3 * mt * t * t * y2 + t * t * t * y3
                        });
                    }
                    cx = x3; cy = y3;
                }
                case 'Z' -> {
                    cx = sx; cy = sy;
                    cmd = 0;
                }
                default -> i++;
            }
        }
        return removeConsecutiveDuplicates(pts);
    }

    /** Ear-clipping triangulation handling arbitrary simple polygons (CCW or CW). */
    public static SvgShape triangulateShape(String id, List<float[]> input) {
        List<float[]> poly = new ArrayList<>(removeConsecutiveDuplicates(input));
        int n = poly.size();
        float[] xy = new float[n * 2];
        for (int i = 0; i < n; i++) {
            xy[i * 2] = poly.get(i)[0];
            xy[i * 2 + 1] = poly.get(i)[1];
        }
        if (n < 3) {
            return new SvgShape(id, xy, new short[0], n);
        }

        List<Integer> idx = new ArrayList<>(n);
        if (signedArea(poly) >= 0.0f) {
            for (int i = 0; i < n; i++) idx.add(i);
        } else {
            for (int i = n - 1; i >= 0; i--) idx.add(i);
        }

        List<Short> tris = new ArrayList<>((n - 2) * 3);
        int guard = 0;
        while (idx.size() > 3 && guard++ < n * n) {
            boolean clipped = false;
            int m = idx.size();
            for (int i = 0; i < m; i++) {
                int iPrev = idx.get((i + m - 1) % m);
                int iCurr = idx.get(i);
                int iNext = idx.get((i + 1) % m);
                float[] a = poly.get(iPrev);
                float[] b = poly.get(iCurr);
                float[] c = poly.get(iNext);
                if (cross(a, b, c) <= 1.0E-6f) continue;
                boolean inside = false;
                for (int k = 0; k < m; k++) {
                    int ik = idx.get(k);
                    if (ik == iPrev || ik == iCurr || ik == iNext) continue;
                    if (pointInTriangle(poly.get(ik), a, b, c)) {
                        inside = true;
                        break;
                    }
                }
                if (!inside) {
                    tris.add((short) iPrev);
                    tris.add((short) iCurr);
                    tris.add((short) iNext);
                    idx.remove(i);
                    clipped = true;
                    break;
                }
            }
            if (!clipped) break;
        }
        if (idx.size() == 3) {
            tris.add(idx.get(0).shortValue());
            tris.add(idx.get(1).shortValue());
            tris.add(idx.get(2).shortValue());
        }
        short[] triArr = new short[tris.size()];
        for (int i = 0; i < triArr.length; i++) triArr[i] = tris.get(i);
        return new SvgShape(id, xy, triArr, n);
    }

    private static List<float[]> removeConsecutiveDuplicates(List<float[]> raw) {
        List<float[]> out = new ArrayList<>(raw.size());
        for (float[] p : raw) {
            if (out.isEmpty()) {
                out.add(p);
            } else {
                float[] last = out.get(out.size() - 1);
                if (Math.hypot(p[0] - last[0], p[1] - last[1]) > 1.0E-4) {
                    out.add(p);
                }
            }
        }
        if (out.size() > 1) {
            float[] first = out.get(0);
            float[] last = out.get(out.size() - 1);
            if (Math.hypot(first[0] - last[0], first[1] - last[1]) <= 1.0E-4) {
                out.remove(out.size() - 1);
            }
        }
        return out;
    }

    private static float signedArea(List<float[]> poly) {
        float sum = 0.0f;
        int n = poly.size();
        for (int i = 0; i < n; i++) {
            float[] a = poly.get(i);
            float[] b = poly.get((i + 1) % n);
            sum += a[0] * b[1] - b[0] * a[1];
        }
        return sum * 0.5f;
    }

    private static float cross(float[] a, float[] b, float[] c) {
        return (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
    }

    private static boolean pointInTriangle(float[] p, float[] a, float[] b, float[] c) {
        float c1 = cross(a, b, p);
        float c2 = cross(b, c, p);
        float c3 = cross(c, a, p);
        return c1 >= 0.0f && c2 >= 0.0f && c3 >= 0.0f;
    }

    private static String readAttr(String attrs, String name) {
        Matcher m = ATTR_PATTERN.matcher(attrs);
        while (m.find()) {
            if (m.group(1).equalsIgnoreCase(name)) {
                return m.group(2);
            }
        }
        return null;
    }

    private static float parseFloat(String attrs, String name, float fallback) {
        String v = readAttr(attrs, name);
        if (v == null || v.isBlank()) return fallback;
        String clean = v.replaceAll("[^0-9.eE+-]", "");
        try {
            return Float.parseFloat(clean);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
