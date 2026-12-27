package org.rigflow.editor.autorig;

import org.rigflow.editor.model.MeshAttachmentModel;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Pure-Java Smart Mesh generator (java.base / java.desktop only): covers every opaque pixel with a grid of quads, two
 * triangles each. Concave outlines stay open. The mesh is one piece without holes, and its outline vertices come first,
 * in order around it: that is what the mesh editor can triangulate again. So islands of the picture are joined by a
 * bridge of cells, and holes are covered; the picture is transparent there.
 */
public final class SmartMeshRemesher {
    public record MeshGeometry(
            float[] verticesXY,
            float[] regionUvs,
            short[] triangles,
            int hullVertexCount,
            int droppedSpecks) {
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

    private SmartMeshRemesher() {}

    /** Thinner triangles count as turned over. */
    private static final float MIN_DOUBLE_AREA = 1.0E-3f;
    private static final int[] DX = { 1, 0, -1, 0 };
    private static final int[] DY = { 0, 1, 0, -1 };

    /** The mesh has no triangles when the opaque part of the picture is less than two pixels wide or high. */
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
        int dropped = 0;
        boolean blank = maxX < minX;
        if (blank) {
            minX = 0; maxX = w - 1; minY = 0; maxY = h - 1;
            Arrays.fill(mask, true);
        }
        if (maxX - minX < 1 || maxY - minY < 1) {
            return new MeshGeometry(new float[0], new float[0], new short[0], 0, 0);
        }
        if (!blank) {
            // Remove specks (< 12 px) when a main shape exists, then pad bounds by 1px for anti-aliased edges
            dropped = pruneIsolatedDust(mask, w, h, minX, maxX, minY, maxY);
            minX = Math.max(0, minX - 1);
            minY = Math.max(0, minY - 1);
            maxX = Math.min(w - 1, maxX + 1);
            maxY = Math.min(h - 1, maxY + 1);
        }

        int bw = Math.max(1, maxX - minX);
        int bh = Math.max(1, maxY - minY);
        int cell = interiorGridStep >= 2
                ? Math.max(4, interiorGridStep)
                : Math.max(6, Math.min(32, Math.max(bw, bh) / 8));
        // Cap grid density so ultra-large images stay fast and memory-light while staying crisp
        while (((bw + cell - 1) / cell) * ((bh + cell - 1) / cell) > 1600) {
            cell += 2;
        }

        int cols = Math.max(1, (bw + cell - 1) / cell);
        int rows = Math.max(1, (bh + cell - 1) / cell);
        float[] gx = new float[cols + 1];
        float[] gy = new float[rows + 1];
        for (int c = 0; c <= cols; c++) {
            gx[c] = minX + (bw * c) / (float) cols;
        }
        for (int r = 0; r <= rows; r++) {
            gy[r] = minY + (bh * r) / (float) rows;
        }

        // A cell is active iff at least one opaque pixel lies inside its pixel rectangle (100% pixel coverage guaranteed!)
        // Also record tight per-cell opaque pixel bounds so outer silhouette vertices shrink cleanly to 1px around art!
        boolean[] active = new boolean[cols * rows];
        int[] cellMinX = new int[cols * rows];
        int[] cellMaxX = new int[cols * rows];
        int[] cellMinY = new int[cols * rows];
        int[] cellMaxY = new int[cols * rows];
        for (int r = 0; r < rows; r++) {
            int y0 = Math.max(0, (int) Math.floor(gy[r]));
            int y1 = Math.min(h - 1, (int) Math.ceil(gy[r + 1]));
            for (int c = 0; c < cols; c++) {
                int x0 = Math.max(0, (int) Math.floor(gx[c]));
                int x1 = Math.min(w - 1, (int) Math.ceil(gx[c + 1]));
                int cMinX = w, cMaxX = -1, cMinY = h, cMaxY = -1;
                for (int y = y0; y <= y1; y++) {
                    int rowOff = y * w;
                    for (int x = x0; x <= x1; x++) {
                        if (mask[rowOff + x]) {
                            if (x < cMinX) cMinX = x;
                            if (x > cMaxX) cMaxX = x;
                            if (y < cMinY) cMinY = y;
                            if (y > cMaxY) cMaxY = y;
                        }
                    }
                }
                if (cMaxX >= cMinX) {
                    int ci = r * cols + c;
                    active[ci] = true;
                    cellMinX[ci] = cMinX;
                    cellMaxX[ci] = cMaxX;
                    cellMinY[ci] = cMinY;
                    cellMaxY[ci] = cMaxY;
                }
            }
        }
        boolean[] opaque = active.clone();
        makeOnePiece(active, cols, rows);

        // Shrink strictly-outer silhouette vertices inward to the tight opaque bounds (+1px AA pad) of their
        // incident opaque cells. A vertex never leaves these cells, so all opaque pixels stay covered.
        int vCols = cols + 1;
        int vRows = rows + 1;
        int[] cellUseCount = new int[vCols * vRows];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (!active[r * cols + c]) continue;
                cellUseCount[r * vCols + c]++;
                cellUseCount[r * vCols + (c + 1)]++;
                cellUseCount[(r + 1) * vCols + c]++;
                cellUseCount[(r + 1) * vCols + (c + 1)]++;
            }
        }

        float[] vxPos = new float[vCols * vRows];
        float[] vyPos = new float[vCols * vRows];
        for (int r = 0; r < vRows; r++) {
            for (int c = 0; c < vCols; c++) {
                int k = r * vCols + c;
                float px = gx[c];
                float py = gy[r];
                if (cellUseCount[k] > 0 && cellUseCount[k] < 4) {
                    boolean hasTL = r > 0 && c > 0 && active[(r - 1) * cols + (c - 1)];
                    boolean hasTR = r > 0 && c < cols && active[(r - 1) * cols + c];
                    boolean hasBL = r < rows && c > 0 && active[r * cols + (c - 1)];
                    boolean hasBR = r < rows && c < cols && active[r * cols + c];
                    int iMinX = w, iMaxX = -1, iMinY = h, iMaxY = -1;
                    int[] inc = {
                        hasTL ? (r - 1) * cols + (c - 1) : -1,
                        hasTR ? (r - 1) * cols + c : -1,
                        hasBL ? r * cols + (c - 1) : -1,
                        hasBR ? r * cols + c : -1
                    };
                    for (int ci : inc) {
                        if (ci < 0 || !opaque[ci]) continue;
                        if (cellMinX[ci] < iMinX) iMinX = cellMinX[ci];
                        if (cellMaxX[ci] > iMaxX) iMaxX = cellMaxX[ci];
                        if (cellMinY[ci] < iMinY) iMinY = cellMinY[ci];
                        if (cellMaxY[ci] > iMaxY) iMaxY = cellMaxY[ci];
                    }
                    if (!hasTR && !hasBR && c > 0 && iMaxX >= 0) {
                        px = Math.max(gx[c - 1] + 0.5f, Math.min(gx[c], iMaxX + 1.0f));
                    } else if (!hasTL && !hasBL && c < cols && iMinX < w) {
                        px = Math.min(gx[c + 1] - 0.5f, Math.max(gx[c], iMinX - 1.0f));
                    }
                    if (!hasBL && !hasBR && r > 0 && iMaxY >= 0) {
                        py = Math.max(gy[r - 1] + 0.5f, Math.min(gy[r], iMaxY + 1.0f));
                    } else if (!hasTL && !hasTR && r < rows && iMinY < h) {
                        py = Math.min(gy[r + 1] - 0.5f, Math.max(gy[r], iMinY - 1.0f));
                    }
                }
                vxPos[k] = Math.max(0.0f, Math.min(w - 1.0f, px));
                vyPos[k] = Math.max(0.0f, Math.min(h - 1.0f, py));
            }
        }

        // The outline first, in order, then the vertices inside.
        int[] vertIndex = new int[vCols * vRows];
        Arrays.fill(vertIndex, -1);
        List<float[]> orderedVerts = new ArrayList<>();
        for (int k : outline(active, cols, rows)) {
            vertIndex[k] = orderedVerts.size();
            orderedVerts.add(new float[] { vxPos[k], vyPos[k] });
        }
        int hullCount = orderedVerts.size();
        for (int k = 0; k < vertIndex.length; k++) {
            if (cellUseCount[k] == 4) {
                vertIndex[k] = orderedVerts.size();
                orderedVerts.add(new float[] { vxPos[k], vyPos[k] });
            }
        }

        List<Short> triList = new ArrayList<>(cols * rows * 6);
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (!active[r * cols + c]) continue;
                for (int corner : cellTriangles(r, c, vCols, vxPos, vyPos)) triList.add((short) vertIndex[corner]);
            }
        }

        float cx = (w - 1) * 0.5f;
        float cy = (h - 1) * 0.5f;
        int nVerts = orderedVerts.size();
        float[] xy = new float[nVerts * 2];
        float[] uvs = new float[nVerts * 2];
        float denomX = Math.max(1.0f, w - 1);
        float denomY = Math.max(1.0f, h - 1);
        for (int i = 0; i < nVerts; i++) {
            float px = orderedVerts.get(i)[0];
            float py = orderedVerts.get(i)[1];
            xy[i * 2] = px - cx;
            xy[i * 2 + 1] = (h - 1 - py) - cy; // Y-up centered local coordinates
            uvs[i * 2] = px / denomX;
            uvs[i * 2 + 1] = py / denomY;
        }
        short[] triArr = new short[triList.size()];
        for (int i = 0; i < triArr.length; i++) triArr[i] = triList.get(i);
        return new MeshGeometry(xy, uvs, triArr, hullCount, dropped);
    }

    /**
     * Adds cells until all are joined by their sides, without holes. Then no two cells touch only at a corner: the way
     * from one to the other would go around a hole.
     */
    private static void makeOnePiece(boolean[] active, int cols, int rows) {
        while (bridgeIslands(active, cols, rows)) {
            // one more island is joined
        }
        // What cannot be reached from outside is a hole. The search runs in a frame one cell wider on each side.
        int fc = cols + 2;
        boolean[] outside = new boolean[fc * (rows + 2)];
        int[] queue = new int[outside.length];
        int tail = 1;
        outside[0] = true;
        for (int head = 0; head < tail; head++) {
            for (int d = 0; d < 4; d++) {
                int c = queue[head] % fc + DX[d];
                int r = queue[head] / fc + DY[d];
                if (c < 0 || r < 0 || c >= fc || r >= rows + 2 || outside[r * fc + c]) continue;
                if (c > 0 && r > 0 && c <= cols && r <= rows && active[(r - 1) * cols + c - 1]) continue;
                outside[r * fc + c] = true;
                queue[tail++] = r * fc + c;
            }
        }
        for (int i = 0; i < active.length; i++) {
            if (!outside[(i / cols + 1) * fc + i % cols + 1]) active[i] = true;
        }
    }

    /** Joins the island of the first cell with the closest other one, over as few cells as possible. False when there is none. */
    private static boolean bridgeIslands(boolean[] active, int cols, int rows) {
        int[] from = new int[active.length]; // the cell each cell was reached from, itself for the first island
        Arrays.fill(from, -1);
        int[] queue = new int[active.length];
        int tail = 0;
        for (int i = 0; i < active.length && tail == 0; i++) {
            if (active[i]) {
                from[i] = i;
                queue[tail++] = i;
            }
        }
        for (int head = 0; head < tail; head++) {
            for (int next : neighbors(queue[head], cols, rows)) {
                if (next >= 0 && active[next] && from[next] < 0) {
                    from[next] = next;
                    queue[tail++] = next;
                }
            }
        }
        for (int head = 0; head < tail; head++) {
            for (int next : neighbors(queue[head], cols, rows)) {
                if (next < 0 || from[next] >= 0) continue;
                if (active[next]) {
                    for (int i = queue[head]; !active[i]; i = from[i]) active[i] = true;
                    return true;
                }
                from[next] = queue[head];
                queue[tail++] = next;
            }
        }
        return false;
    }

    /** The cells beside a cell, -1 where the grid ends. */
    private static int[] neighbors(int cell, int cols, int rows) {
        int[] out = new int[4];
        for (int d = 0; d < 4; d++) {
            int c = cell % cols + DX[d];
            int r = cell / cols + DY[d];
            out[d] = c < 0 || r < 0 || c >= cols || r >= rows ? -1 : r * cols + c;
        }
        return out;
    }

    /** The grid vertices around cells that are one piece without holes, in order. */
    private static List<Integer> outline(boolean[] active, int cols, int rows) {
        int vCols = cols + 1;
        int[] next = new int[vCols * (rows + 1)];
        Arrays.fill(next, -1);
        int start = -1;
        for (int i = 0; i < active.length; i++) {
            if (!active[i]) continue;
            int[] beside = neighbors(i, cols, rows); // right, below, left, above
            int topLeft = i / cols * vCols + i % cols;
            int[] corners = { topLeft + 1, topLeft + vCols + 1, topLeft + vCols, topLeft }; // clockwise from the top right
            for (int d = 0; d < 4; d++) {
                if (beside[d] >= 0 && active[beside[d]]) continue;
                next[corners[d]] = corners[(d + 1) % 4];
                start = corners[d];
            }
        }
        List<Integer> loop = new ArrayList<>();
        int k = start;
        do {
            loop.add(k);
            k = next[k];
        } while (k != start);
        return loop;
    }

    /**
     * The corners of the two triangles of a cell. The diagonals alternate, so that the mesh bends alike in all
     * directions, unless a corner has moved behind the diagonal of its neighbors: then the diagonal starts at it. Only
     * one corner can be that far, because each stays on its own side of what is opaque in the cell.
     */
    private static int[] cellTriangles(int row, int col, int vCols, float[] x, float[] y) {
        int v00 = row * vCols + col;
        int v10 = v00 + 1;
        int v01 = v00 + vCols;
        int v11 = v01 + 1;
        int[] falling = { v00, v10, v11, v00, v11, v01 };
        int[] rising = { v00, v10, v01, v10, v11, v01 };
        int[] usual = ((row + col) & 1) == 0 ? falling : rising;
        int[] other = usual == falling ? rising : falling;
        float usualMin = Math.min(cross(usual[0], usual[1], usual[2], x, y), cross(usual[3], usual[4], usual[5], x, y));
        float otherMin = Math.min(cross(other[0], other[1], other[2], x, y), cross(other[3], other[4], other[5], x, y));
        return usualMin <= MIN_DOUBLE_AREA && otherMin > usualMin ? other : usual;
    }

    /** Twice the area of a triangle in pixels, positive when its corners run clockwise in the picture. */
    private static float cross(int a, int b, int c, float[] x, float[] y) {
        return (x[b] - x[a]) * (y[c] - y[a]) - (y[b] - y[a]) * (x[c] - x[a]);
    }

    /** Returns the number of specks removed. */
    private static int pruneIsolatedDust(boolean[] mask, int w, int h, int minX, int maxX, int minY, int maxY) {
        int[] labels = new int[w * h];
        int[] queue = new int[w * h];
        int[] dx = { -1, 1, 0, 0 }, dy = { 0, 0, -1, 1 };
        List<int[]> comps = new ArrayList<>(); // {label, size}
        int nextLabel = 1;
        int maxSize = 0;
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                int idx = y * w + x;
                if (!mask[idx] || labels[idx] != 0) continue;
                int id = nextLabel++;
                int qh = 0, qt = 0;
                queue[qt++] = idx;
                labels[idx] = id;
                while (qh < qt) {
                    int p = queue[qh++];
                    int px = p % w, py = p / w;
                    for (int d = 0; d < 4; d++) {
                        int nx = px + dx[d], ny = py + dy[d];
                        if (nx < minX || nx > maxX || ny < minY || ny > maxY) continue;
                        int np = ny * w + nx;
                        if (mask[np] && labels[np] == 0) {
                            labels[np] = id;
                            queue[qt++] = np;
                        }
                    }
                }
                comps.add(new int[] { id, qt });
                if (qt > maxSize) maxSize = qt;
            }
        }
        if (maxSize < 64) return 0;
        boolean[] drop = new boolean[nextLabel];
        int dropped = 0;
        for (int[] c : comps) {
            if (c[1] < 12) {
                drop[c[0]] = true;
                dropped++;
            }
        }
        if (dropped == 0) return 0;
        for (int y = minY; y <= maxY; y++) {
            int rowOff = y * w;
            for (int x = minX; x <= maxX; x++) {
                int l = labels[rowOff + x];
                if (l > 0 && drop[l]) {
                    mask[rowOff + x] = false;
                }
            }
        }
        return dropped;
    }
}
