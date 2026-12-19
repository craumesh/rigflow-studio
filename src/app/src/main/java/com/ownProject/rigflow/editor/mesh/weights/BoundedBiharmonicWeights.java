package com.ownProject.rigflow.editor.mesh.weights;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;

/**
 * Automatic bone weights: bounded biharmonic weights (Jacobson et al. 2011) on a triangle mesh, as libigl computes them.
 * This replaces an earlier native solver (a 32-bit DLL, no longer shipped); on the captured reference problems
 * (test resources "autoweights") the results agree to float precision.
 * <p>
 * Handles are the point handles (zero-length bones) followed by the bone segments. A mesh vertex at a point handle, or
 * on a bone segment, is constrained to weight 1 for that handle (split evenly when it lies on several, e.g. a joint).
 * For each handle the weights minimize the biharmonic energy w'Qw with Q = L M^-1 L (cotangent Laplacian L, Voronoi
 * mass matrix M), subject to those constraints and 0 <= w <= 1 (active set method). Finally each vertex's weights
 * are scaled to sum to 1.
 */
public final class BoundedBiharmonicWeights {
    /** Squared distance under which a vertex counts as on a handle (libigl's FLOAT_EPS). */
    static final double EPSILON = 1.0e-7;
    private static final int MAX_ACTIVE_SET_ITERATIONS = 200;

    private BoundedBiharmonicWeights() {
    }

    /**
     * @param points handle positions (x, y pairs)
     * @param segments bone segments as pairs of point indices
     * @param pointHandles point indices used as point handles
     * @param vertices mesh vertices (x, y pairs)
     * @param triangles mesh triangles (vertex indices)
     * @param weights output, vertex-major: weights[vertex * handleCount + handle]
     * @return false when the weights cannot be computed (no vertex on any handle, a part of the mesh not connected to
     *         a handle, or a degenerate mesh)
     */
    public static boolean compute(float[] points, int[] segments, int[] pointHandles, float[] vertices, short[] triangles, float[] weights) {
        int n = vertices.length / 2;
        int handleCount = pointHandles.length + segments.length / 2;
        if (n == 0 || handleCount == 0 || triangles.length < 3) {
            return false;
        }
        double[] x = new double[n], y = new double[n];
        for (int i = 0; i < n; i++) {
            x[i] = vertices[i * 2];
            y[i] = vertices[i * 2 + 1];
        }
        int[] tri = new int[triangles.length];
        for (int i = 0; i < tri.length; i++) {
            tri[i] = triangles[i] & 0xffff;
        }
        double[] mass = voronoiMass(x, y, tri, n);
        for (double m : mass) {
            if (!(m > 0)) {
                return false; // a vertex in no (non-degenerate) triangle
            }
        }
        Sparse laplacian = cotangentLaplacian(x, y, tri, n);
        Sparse q = laplacian.timesDiagonalTimes(mass);

        double[][] conditions = boundaryConditions(points, segments, pointHandles, x, y, handleCount);
        boolean[] constrained = new boolean[n];
        boolean any = false;
        for (int i = 0; i < n; i++) {
            if (conditions[i] != null) {
                constrained[i] = true;
                any = true;
            }
        }
        if (!any || !everyVertexReachesAConstraint(tri, constrained, n)) {
            return false;
        }
        int[] order = reverseCuthillMcKee(q);
        double tolerance = 1.0e-10 * q.maxAbsDiagonal();
        double[][] columns = new double[handleCount][];
        IntStream.range(0, handleCount).parallel().forEach(h -> {
            double[] fixedValue = new double[n];
            for (int i = 0; i < n; i++) {
                if (conditions[i] != null) {
                    fixedValue[i] = conditions[i][h];
                }
            }
            double[] column = activeSet(q, order, constrained, fixedValue, tolerance);
            if (column != null) {
                // The active set can stop at its iteration limit just short of the bounds: keep them anyway.
                for (int i = 0; i < n; i++) column[i] = Math.max(0, Math.min(1, column[i]));
            }
            columns[h] = column;
        });
        for (double[] column : columns) {
            if (column == null) {
                return false;
            }
        }
        for (int i = 0; i < n; i++) {
            double sum = 0;
            for (int h = 0; h < handleCount; h++) {
                sum += columns[h][i];
            }
            for (int h = 0; h < handleCount; h++) {
                weights[i * handleCount + h] = sum > 0 ? (float)(columns[h][i] / sum) : 0.0f;
            }
        }
        return true;
    }

    /**
     * True when every vertex is connected through triangle edges to a constrained vertex. A part of the mesh without one
     * has no unique solution (its system is singular; the factorization may not notice because of rounding).
     */
    static boolean everyVertexReachesAConstraint(int[] tri, boolean[] constrained, int n) {
        int[] parent = new int[n];
        for (int i = 0; i < n; i++) parent[i] = i;
        for (int t = 0; t + 2 < tri.length; t += 3) {
            union(parent, tri[t], tri[t + 1]);
            union(parent, tri[t + 1], tri[t + 2]);
        }
        boolean[] rootConstrained = new boolean[n];
        for (int i = 0; i < n; i++) if (constrained[i]) rootConstrained[find(parent, i)] = true;
        for (int i = 0; i < n; i++) if (!rootConstrained[find(parent, i)]) return false;
        return true;
    }

    private static int find(int[] parent, int i) {
        while (parent[i] != i) {
            parent[i] = parent[parent[i]];
            i = parent[i];
        }
        return i;
    }

    private static void union(int[] parent, int a, int b) {
        parent[find(parent, a)] = find(parent, b);
    }

    /** Per vertex: null when unconstrained, else the constraint for each handle (rows sum to 1). */
    static double[][] boundaryConditions(float[] points, int[] segments, int[] pointHandles, double[] x, double[] y, int handleCount) {
        int n = x.length;
        double[][] rows = new double[n][];
        for (int p = 0; p < pointHandles.length; p++) {
            double px = points[pointHandles[p] * 2], py = points[pointHandles[p] * 2 + 1];
            for (int i = 0; i < n; i++) {
                double dx = x[i] - px, dy = y[i] - py;
                if (dx * dx + dy * dy < EPSILON) {
                    row(rows, i, handleCount)[p] = 1;
                }
            }
        }
        for (int e = 0; e < segments.length / 2; e++) {
            double sx = points[segments[e * 2] * 2], sy = points[segments[e * 2] * 2 + 1];
            double dx = points[segments[e * 2 + 1] * 2] - sx, dy = points[segments[e * 2 + 1] * 2 + 1] - sy;
            double length2 = dx * dx + dy * dy;
            if (!(length2 > 0)) {
                continue; // both ends merged into one point: no vertex lies "on" it
            }
            for (int i = 0; i < n; i++) {
                double t = ((x[i] - sx) * dx + (y[i] - sy) * dy) / length2;
                double ox = x[i] - (sx + t * dx), oy = y[i] - (sy + t * dy);
                if (t >= -EPSILON && t <= 1 + EPSILON && ox * ox + oy * oy <= EPSILON) {
                    row(rows, i, handleCount)[pointHandles.length + e] = 1;
                }
            }
        }
        for (double[] r : rows) {
            if (r == null) continue;
            double sum = 0;
            for (double v : r) sum += v;
            for (int h = 0; h < r.length; h++) r[h] /= sum;
        }
        return rows;
    }

    private static double[] row(double[][] rows, int i, int handleCount) {
        if (rows[i] == null) {
            rows[i] = new double[handleCount];
        }
        return rows[i];
    }

    /** Cotangent Laplacian (negative semidefinite): L_ij = (cot a + cot b) / 2, L_ii = -sum. */
    static Sparse cotangentLaplacian(double[] x, double[] y, int[] tri, int n) {
        Sparse.Builder b = new Sparse.Builder(n);
        for (int t = 0; t + 2 < tri.length; t += 3) {
            for (int k = 0; k < 3; k++) {
                int o = tri[t + k], i = tri[t + (k + 1) % 3], j = tri[t + (k + 2) % 3];
                double ux = x[i] - x[o], uy = y[i] - y[o], wx = x[j] - x[o], wy = y[j] - y[o];
                double cross = Math.abs(ux * wy - uy * wx);
                if (cross == 0) {
                    continue; // degenerate triangle
                }
                double half = 0.5 * (ux * wx + uy * wy) / cross;
                b.add(i, j, half);
                b.add(j, i, half);
                b.add(i, i, -half);
                b.add(j, j, -half);
            }
        }
        return b.build();
    }

    /** Diagonal Voronoi mass matrix (libigl MASSMATRIX_TYPE_VORONOI): mixed Voronoi areas, obtuse triangles split 1/2, 1/4, 1/4. */
    static double[] voronoiMass(double[] x, double[] y, int[] tri, int n) {
        double[] mass = new double[n];
        double[] l2 = new double[3], l = new double[3], cos = new double[3];
        for (int t = 0; t + 2 < tri.length; t += 3) {
            int a = tri[t], b = tri[t + 1], c = tri[t + 2];
            double area = 0.5 * Math.abs((x[b] - x[a]) * (y[c] - y[a]) - (y[b] - y[a]) * (x[c] - x[a]));
            if (area == 0) {
                continue;
            }
            for (int k = 0; k < 3; k++) { // squared length of the edge opposite corner k
                int i = tri[t + (k + 1) % 3], j = tri[t + (k + 2) % 3];
                double dx = x[i] - x[j], dy = y[i] - y[j];
                l2[k] = dx * dx + dy * dy;
                l[k] = Math.sqrt(l2[k]);
            }
            boolean obtuse = false;
            for (int k = 0; k < 3; k++) {
                int i = (k + 1) % 3, j = (k + 2) % 3;
                cos[k] = (l2[i] + l2[j] - l2[k]) / (2 * l[i] * l[j]);
                if (cos[k] < 0) obtuse = true;
            }
            for (int k = 0; k < 3; k++) {
                int v = tri[t + k];
                if (obtuse) {
                    mass[v] += cos[k] < 0 ? area / 2 : area / 4;
                } else {
                    int i = (k + 1) % 3, j = (k + 2) % 3;
                    double cotI = cos[i] / Math.sqrt(1 - cos[i] * cos[i]);
                    double cotJ = cos[j] / Math.sqrt(1 - cos[j] * cos[j]);
                    mass[v] += 0.125 * (l2[j] * cotJ + l2[i] * cotI);
                }
            }
        }
        return mass;
    }

    /**
     * Minimizes w'Qw with w fixed where constrained and 0 <= w <= 1 elsewhere. Returns null when a system is not
     * positive definite (a part of the mesh with no constrained vertex).
     */
    static double[] activeSet(Sparse q, int[] order, boolean[] constrained, double[] constrainedValue, double tolerance) {
        int n = constrained.length;
        byte[] state = new byte[n]; // 0 free, 1 constrained, 2 at 0, 3 at 1
        for (int i = 0; i < n; i++) {
            if (constrained[i]) state[i] = 1;
        }
        double[] value = constrainedValue.clone();
        double[] w = null;
        double[] gradient = new double[n];
        for (int iteration = 0; iteration < MAX_ACTIVE_SET_ITERATIONS; iteration++) {
            w = solveWithFixed(q, order, state, value);
            if (w == null) {
                return null;
            }
            boolean changed = false;
            q.multiply(w, gradient);
            for (int i = 0; i < n; i++) {
                if (state[i] == 2 && gradient[i] < -tolerance || state[i] == 3 && gradient[i] > tolerance) {
                    state[i] = 0; // the bound no longer holds the weight: release it
                    changed = true;
                }
            }
            for (int i = 0; i < n; i++) {
                if (state[i] != 0) continue;
                if (w[i] < 0) {
                    state[i] = 2;
                    value[i] = 0;
                    changed = true;
                } else if (w[i] > 1) {
                    state[i] = 3;
                    value[i] = 1;
                    changed = true;
                }
            }
            if (!changed) {
                break;
            }
        }
        return w;
    }

    /** Solves Q_uu w_u = -Q_uf w_f for the free vertices (state 0) with the others fixed at value. */
    static double[] solveWithFixed(Sparse q, int[] order, byte[] state, double[] value) {
        int n = state.length;
        int[] position = new int[n];
        int m = 0;
        int[] unknowns = new int[n];
        for (int v : order) {
            if (state[v] == 0) {
                position[v] = m;
                unknowns[m++] = v;
            } else {
                position[v] = -1;
            }
        }
        double[] w = new double[n];
        for (int i = 0; i < n; i++) {
            if (state[i] != 0) w[i] = value[i];
        }
        if (m == 0) {
            return w;
        }
        // Skyline (profile) storage of the lower triangle in the ordering: row r holds columns first[r]..r.
        int[] first = new int[m];
        for (int r = 0; r < m; r++) {
            int v = unknowns[r], f = r;
            for (int p = q.rowStart[v]; p < q.rowStart[v + 1]; p++) {
                int c = position[q.column[p]];
                if (c >= 0 && c < f) f = c;
            }
            first[r] = f;
        }
        double[][] rows = new double[m][];
        double[] rhs = new double[m];
        for (int r = 0; r < m; r++) {
            int v = unknowns[r];
            double[] row = rows[r] = new double[r - first[r] + 1];
            for (int p = q.rowStart[v]; p < q.rowStart[v + 1]; p++) {
                int j = q.column[p];
                int c = position[j];
                if (c < 0) {
                    rhs[r] -= q.value[p] * value[j];
                } else if (c <= r) {
                    row[c - first[r]] += q.value[p];
                }
            }
        }
        // Cholesky factorization in place: A = L L'.
        for (int i = 0; i < m; i++) {
            double[] ri = rows[i];
            int fi = first[i];
            for (int j = fi; j <= i; j++) {
                double[] rj = rows[j];
                int fj = first[j];
                double sum = ri[j - fi];
                for (int k = Math.max(fi, fj); k < j; k++) {
                    sum -= ri[k - fi] * rj[k - fj];
                }
                if (j < i) {
                    ri[j - fi] = sum / rj[j - fj];
                } else {
                    if (!(sum > 0)) {
                        return null;
                    }
                    ri[i - fi] = Math.sqrt(sum);
                }
            }
        }
        // L z = rhs, then L' u = z.
        for (int i = 0; i < m; i++) {
            double[] ri = rows[i];
            int fi = first[i];
            double sum = rhs[i];
            for (int k = fi; k < i; k++) sum -= ri[k - fi] * rhs[k];
            rhs[i] = sum / ri[i - fi];
        }
        for (int i = m - 1; i >= 0; i--) {
            double[] ri = rows[i];
            int fi = first[i];
            double u = rhs[i] /= ri[i - fi];
            for (int k = fi; k < i; k++) rhs[k] -= ri[k - fi] * u;
        }
        for (int r = 0; r < m; r++) {
            w[unknowns[r]] = rhs[r];
        }
        return w;
    }

    /** Reverse Cuthill-McKee ordering of the matrix graph (small profile for the skyline factorization). */
    static int[] reverseCuthillMcKee(Sparse a) {
        int n = a.size;
        int[] degree = new int[n];
        for (int i = 0; i < n; i++) degree[i] = a.rowStart[i + 1] - a.rowStart[i];
        boolean[] visited = new boolean[n];
        int[] order = new int[n];
        int count = 0;
        Integer[] byDegree = new Integer[n];
        for (int i = 0; i < n; i++) byDegree[i] = i;
        Arrays.sort(byDegree, (p, r) -> degree[p] != degree[r] ? Integer.compare(degree[p], degree[r]) : Integer.compare(p, r));
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        for (int start : byDegree) {
            if (visited[start]) continue;
            visited[start] = true;
            queue.add(start);
            while (!queue.isEmpty()) {
                int v = queue.poll();
                order[count++] = v;
                int from = a.rowStart[v], to = a.rowStart[v + 1];
                Integer[] next = new Integer[to - from];
                int k = 0;
                for (int p = from; p < to; p++) {
                    int c = a.column[p];
                    if (!visited[c]) {
                        visited[c] = true;
                        next[k++] = c;
                    }
                }
                Arrays.sort(next, 0, k, (p, r) -> degree[p] != degree[r] ? Integer.compare(degree[p], degree[r]) : Integer.compare(p, r));
                for (int i = 0; i < k; i++) queue.add(next[i]);
            }
        }
        for (int i = 0; i < n / 2; i++) {
            int t = order[i];
            order[i] = order[n - 1 - i];
            order[n - 1 - i] = t;
        }
        return order;
    }

    /** Square sparse matrix in compressed rows (columns sorted). */
    static final class Sparse {
        final int size;
        final int[] rowStart;
        final int[] column;
        final double[] value;

        Sparse(int size, int[] rowStart, int[] column, double[] value) {
            this.size = size;
            this.rowStart = rowStart;
            this.column = column;
            this.value = value;
        }

        void multiply(double[] in, double[] out) {
            for (int i = 0; i < this.size; i++) {
                double sum = 0;
                for (int p = this.rowStart[i]; p < this.rowStart[i + 1]; p++) sum += this.value[p] * in[this.column[p]];
                out[i] = sum;
            }
        }

        double maxAbsDiagonal() {
            double max = 0;
            for (int i = 0; i < this.size; i++)
                for (int p = this.rowStart[i]; p < this.rowStart[i + 1]; p++)
                    if (this.column[p] == i) max = Math.max(max, Math.abs(this.value[p]));
            return max;
        }

        /** This * diag(1 / divisor) * this (this symmetric). */
        Sparse timesDiagonalTimes(double[] divisor) {
            Builder b = new Builder(this.size);
            double[] accumulator = new double[this.size];
            boolean[] used = new boolean[this.size];
            int[] touched = new int[this.size];
            for (int i = 0; i < this.size; i++) {
                int count = 0;
                for (int p = this.rowStart[i]; p < this.rowStart[i + 1]; p++) {
                    int k = this.column[p];
                    double a = this.value[p] / divisor[k];
                    for (int s = this.rowStart[k]; s < this.rowStart[k + 1]; s++) {
                        int j = this.column[s];
                        if (!used[j]) {
                            used[j] = true;
                            touched[count++] = j;
                        }
                        accumulator[j] += a * this.value[s];
                    }
                }
                for (int t = 0; t < count; t++) {
                    int j = touched[t];
                    b.add(i, j, accumulator[j]);
                    accumulator[j] = 0;
                    used[j] = false;
                }
            }
            return b.build();
        }

        static final class Builder {
            private final TreeMap<Integer, Double>[] rows;

            @SuppressWarnings("unchecked")
            Builder(int size) {
                this.rows = new TreeMap[size];
                for (int i = 0; i < size; i++) this.rows[i] = new TreeMap<>();
            }

            void add(int i, int j, double v) {
                this.rows[i].merge(j, v, Double::sum);
            }

            Sparse build() {
                int n = this.rows.length;
                int[] rowStart = new int[n + 1];
                for (int i = 0; i < n; i++) rowStart[i + 1] = rowStart[i] + this.rows[i].size();
                int[] column = new int[rowStart[n]];
                double[] value = new double[rowStart[n]];
                for (int i = 0; i < n; i++) {
                    int p = rowStart[i];
                    for (Map.Entry<Integer, Double> e : this.rows[i].entrySet()) {
                        column[p] = e.getKey();
                        value[p++] = e.getValue();
                    }
                }
                return new Sparse(n, rowStart, column, value);
            }
        }
    }
}
