package com.ownProject.rigflow.editor.deform;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure-Java mesh/warp sculpting brush engine supporting Grab, Inflate, Pinch, and Laplacian Smooth
 * with selectable radial falloff curves and mirrored X-axis symmetry.
 */
public final class SculptBrushEngine {
    public enum BrushType {
        GRAB,
        INFLATE,
        PINCH,
        SMOOTH
    }

    public enum FalloffCurve {
        SMOOTHSTEP,
        GAUSSIAN,
        LINEAR
    }

    public record BrushSettings(
            BrushType type,
            FalloffCurve falloff,
            float radius,
            float strength,
            boolean symmetryX,
            float symmetryAxisX) {

        public BrushSettings {
            type = type == null ? BrushType.GRAB : type;
            falloff = falloff == null ? FalloffCurve.SMOOTHSTEP : falloff;
            radius = Math.max(1.0E-3f, Float.isFinite(radius) ? radius : 50.0f);
            strength = Math.max(0.0f, Math.min(1.0f, Float.isFinite(strength) ? strength : 0.5f));
            symmetryAxisX = Float.isFinite(symmetryAxisX) ? symmetryAxisX : 0.0f;
        }
    }

    private SculptBrushEngine() {
    }

    public static int applyStroke(
            float[] vertices,
            int stride,
            short[] triangles,
            float centerX,
            float centerY,
            float deltaX,
            float deltaY,
            BrushSettings settings) {
        if (vertices == null || stride < 2 || settings == null) {
            return 0;
        }
        int affected = applySinglePass(vertices, stride, triangles, centerX, centerY, deltaX, deltaY, settings);
        if (settings.symmetryX()) {
            float mirroredX = 2.0f * settings.symmetryAxisX() - centerX;
            affected += applySinglePass(vertices, stride, triangles, mirroredX, centerY, -deltaX, deltaY, settings);
        }
        return affected;
    }

    private static int applySinglePass(
            float[] vertices,
            int stride,
            short[] triangles,
            float cx,
            float cy,
            float dx,
            float dy,
            BrushSettings s) {
        int vertexCount = vertices.length / stride;
        if (vertexCount == 0) {
            return 0;
        }
        float r = s.radius();
        float rSq = r * r;
        int affected = 0;

        if (s.type() == BrushType.SMOOTH) {
            List<int[]> neighbors = buildAdjacency(vertexCount, triangles);
            float[] copy = vertices.clone();
            for (int i = 0; i < vertexCount; i++) {
                int o = i * stride;
                float vx = copy[o];
                float vy = copy[o + 1];
                float dSq = (vx - cx) * (vx - cx) + (vy - cy) * (vy - cy);
                if (dSq >= rSq) {
                    continue;
                }
                int[] nb = neighbors.get(i);
                if (nb.length == 0) {
                    continue;
                }
                float ax = 0.0f;
                float ay = 0.0f;
                for (int nIdx : nb) {
                    int no = nIdx * stride;
                    ax += copy[no];
                    ay += copy[no + 1];
                }
                ax /= nb.length;
                ay /= nb.length;
                float w = evaluateFalloff((float) Math.sqrt(dSq) / r, s.falloff()) * s.strength();
                vertices[o] = vx + (ax - vx) * w;
                vertices[o + 1] = vy + (ay - vy) * w;
                affected++;
            }
            return affected;
        }

        for (int i = 0; i < vertexCount; i++) {
            int o = i * stride;
            float vx = vertices[o];
            float vy = vertices[o + 1];
            float rx = vx - cx;
            float ry = vy - cy;
            float dSq = rx * rx + ry * ry;
            if (dSq >= rSq) {
                continue;
            }
            float dist = (float) Math.sqrt(dSq);
            float w = evaluateFalloff(dist / r, s.falloff()) * s.strength();
            switch (s.type()) {
                case GRAB -> {
                    vertices[o] = vx + dx * w;
                    vertices[o + 1] = vy + dy * w;
                }
                case INFLATE -> {
                    if (dist > 1.0E-4f) {
                        float push = r * 0.25f * w;
                        vertices[o] = vx + (rx / dist) * push;
                        vertices[o + 1] = vy + (ry / dist) * push;
                    }
                }
                case PINCH -> {
                    if (dist > 1.0E-4f) {
                        float pull = Math.min(dist, r * 0.25f * w);
                        vertices[o] = vx - (rx / dist) * pull;
                        vertices[o + 1] = vy - (ry / dist) * pull;
                    }
                }
                default -> {
                }
            }
            affected++;
        }
        return affected;
    }

    public static float evaluateFalloff(float normalizedDist, FalloffCurve curve) {
        if (normalizedDist >= 1.0f) {
            return 0.0f;
        }
        float t = Math.max(0.0f, normalizedDist);
        return switch (curve) {
            case LINEAR -> 1.0f - t;
            case GAUSSIAN -> (float) Math.exp(-3.0 * t * t);
            case SMOOTHSTEP -> {
                float u = 1.0f - t;
                yield u * u * (3.0f - 2.0f * u);
            }
        };
    }

    static List<int[]> buildAdjacency(int vertexCount, short[] triangles) {
        List<Set<Integer>> sets = new ArrayList<>(vertexCount);
        for (int i = 0; i < vertexCount; i++) {
            sets.add(new LinkedHashSet<>());
        }
        if (triangles != null) {
            for (int i = 0; i + 2 < triangles.length; i += 3) {
                int a = triangles[i] & 0xFFFF;
                int b = triangles[i + 1] & 0xFFFF;
                int c = triangles[i + 2] & 0xFFFF;
                if (a < vertexCount && b < vertexCount && c < vertexCount) {
                    sets.get(a).add(b);
                    sets.get(a).add(c);
                    sets.get(b).add(a);
                    sets.get(b).add(c);
                    sets.get(c).add(a);
                    sets.get(c).add(b);
                }
            }
        }
        List<int[]> result = new ArrayList<>(vertexCount);
        for (Set<Integer> s : sets) {
            int[] arr = new int[s.size()];
            int k = 0;
            for (int v : s) {
                arr[k++] = v;
            }
            result.add(arr);
        }
        return result;
    }
}
