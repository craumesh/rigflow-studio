package com.ownProject.rigflow.editor.mesh.weights;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * One automatic weights problem and the weights the earlier native solver (a 32-bit DLL, since
 * removed) returned for it, stored under src/app/src/test/resources/autoweights. They were captured on 32-bit Java
 * (2026-11-22) from synthetic grids and from the problem AutoWeightsCalculator builds in MeshWeightsGuiTest, before
 * the native solver was replaced by BoundedBiharmonicWeights. The test that captured them is not in the repository: the
 * files are only read here, and there is no procedure to record them again.
 * <p>
 * Text format, one array per line: a name, then the values separated by spaces (floats in Float.toString form so they
 * read back exactly).
 */
final class AutoWeightsFixture {
    final String name;
    final float[] points;
    final int[] segments;
    final int[] pointHandles;
    final float[] vertices;
    final short[] triangles;
    float[] weights;

    AutoWeightsFixture(String name, float[] points, int[] segments, int[] pointHandles, float[] vertices, short[] triangles) {
        this.name = name;
        this.points = points;
        this.segments = segments;
        this.pointHandles = pointHandles;
        this.vertices = vertices;
        this.triangles = triangles;
    }

    int handleCount() {
        return this.segments.length / 2 + this.pointHandles.length;
    }

    static AutoWeightsFixture read(String name, InputStream input) throws IOException {
        float[] points = null, vertices = null, weights = null;
        int[] segments = null, pointHandles = null, triangles = null;
        try (BufferedReader in = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                String[] parts = line.trim().split(" ");
                String key = parts[0];
                switch (key) {
                    case "points": points = floats(parts); break;
                    case "segments": segments = ints(parts); break;
                    case "pointHandles": pointHandles = ints(parts); break;
                    case "vertices": vertices = floats(parts); break;
                    case "triangles": triangles = ints(parts); break;
                    case "weights": weights = floats(parts); break;
                    default: throw new IOException("unknown line " + key);
                }
            }
        }
        short[] t = new short[triangles.length];
        for (int i = 0; i < t.length; i++) t[i] = (short)triangles[i];
        AutoWeightsFixture fixture = new AutoWeightsFixture(name, points, segments, pointHandles, vertices, t);
        fixture.weights = weights;
        return fixture;
    }

    private static float[] floats(String[] parts) {
        float[] out = new float[parts.length - 1];
        for (int i = 1; i < parts.length; i++) out[i - 1] = Float.parseFloat(parts[i]);
        return out;
    }

    private static int[] ints(String[] parts) {
        int[] out = new int[parts.length - 1];
        for (int i = 1; i < parts.length; i++) out[i - 1] = Integer.parseInt(parts[i]);
        return out;
    }

    /** The fixture names listed in autoweights/index.txt. */
    static List<String> names() throws IOException {
        List<String> names = new ArrayList<>();
        InputStream index = AutoWeightsFixture.class.getResourceAsStream("/autoweights/index.txt");
        if (index == null) return names;
        try (BufferedReader in = new BufferedReader(new InputStreamReader(index, StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) if (!line.trim().isEmpty()) names.add(line.trim());
        }
        return names;
    }

    static AutoWeightsFixture load(String name) throws IOException {
        return read(name, AutoWeightsFixture.class.getResourceAsStream("/autoweights/" + name + ".txt"));
    }

    /** A rectangular grid of (nx+1) x (ny+1) vertices with spacing d, split into triangles along one diagonal. */
    static final class Grid {
        final List<float[]> vertices = new ArrayList<>();
        final List<int[]> triangles = new ArrayList<>();

        Grid(int nx, int ny, float x0, float y0, float d) {
            for (int j = 0; j <= ny; j++)
                for (int i = 0; i <= nx; i++)
                    vertices.add(new float[]{x0 + i * d, y0 + j * d});
            for (int j = 0; j < ny; j++)
                for (int i = 0; i < nx; i++) {
                    int a = j * (nx + 1) + i, b = a + 1, c = a + nx + 1, e = c + 1;
                    triangles.add(new int[]{a, b, c});
                    triangles.add(new int[]{b, e, c});
                }
        }

        float[] vertexArray() {
            float[] out = new float[vertices.size() * 2];
            for (int i = 0; i < vertices.size(); i++) {
                out[i * 2] = vertices.get(i)[0];
                out[i * 2 + 1] = vertices.get(i)[1];
            }
            return out;
        }

        short[] triangleArray() {
            short[] out = new short[triangles.size() * 3];
            for (int i = 0; i < triangles.size(); i++)
                for (int k = 0; k < 3; k++) out[i * 3 + k] = (short)triangles.get(i)[k];
            return out;
        }
    }
}
