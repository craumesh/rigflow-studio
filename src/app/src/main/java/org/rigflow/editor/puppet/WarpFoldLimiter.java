package org.rigflow.editor.puppet;

/**
 * Keeps a baked warp keyform from folding the art over itself. A lattice cell is one-to-one when the Jacobian is
 * positive at its four corners; where the ratio to the rest area drops below {@link #MIN_RATIO}, the displacements
 * around the cell are smoothed, and if that is not enough the whole keyform is scaled down. The rest lattice has the
 * ratio 1, so this always ends.
 */
final class WarpFoldLimiter {
    static final float MIN_RATIO = 0.15f;
    /** Each pass moves the crease one control point outward at half strength; a 7 x 7 lattice settles well before this. */
    private static final int MAX_PASSES = 400;
    private static final int SCALE_STEPS = 32;

    enum Result { UNCHANGED, SMOOTHED, SCALED_DOWN }

    private WarpFoldLimiter() {
    }

    /** Edits {@code deltas} (row-major {@code x, y} displacements of the control points) in place. */
    static Result limit(int cols, int rows, float restWidth, float restHeight, float[] deltas) {
        float dx = restWidth / (cols - 1);
        float dy = restHeight / (rows - 1);
        boolean[] creased = new boolean[cols * rows];
        for (int pass = 0; pass < MAX_PASSES; pass++) {
            if (!findCreases(cols, rows, dx, dy, deltas, 1.0f, creased)) {
                return pass == 0 ? Result.UNCHANGED : Result.SMOOTHED;
            }
            smooth(cols, rows, deltas, creased);
        }
        for (int step = SCALE_STEPS - 1; step >= 0; step--) {
            float scale = (float) step / SCALE_STEPS;
            if (findCreases(cols, rows, dx, dy, deltas, scale, creased)) continue;
            for (int i = 0; i < deltas.length; i++) deltas[i] *= scale;
            return Result.SCALED_DOWN;
        }
        throw new IllegalStateException("The rest lattice itself is degenerate: " + restWidth + " x " + restHeight);
    }

    /** Smallest corner Jacobian of any cell, relative to the rest cell. */
    static float minRatio(int cols, int rows, float restWidth, float restHeight, float[] deltas) {
        float dx = restWidth / (cols - 1);
        float dy = restHeight / (rows - 1);
        float min = Float.POSITIVE_INFINITY;
        for (int r = 0; r < rows - 1; r++) {
            for (int c = 0; c < cols - 1; c++) {
                for (int corner = 0; corner < 4; corner++) {
                    min = Math.min(min, cornerRatio(cols, dx, dy, deltas, 1.0f, c, r, corner));
                }
            }
        }
        return min;
    }

    private static boolean findCreases(int cols, int rows, float dx, float dy, float[] deltas, float scale, boolean[] creased) {
        java.util.Arrays.fill(creased, false);
        boolean any = false;
        for (int r = 0; r < rows - 1; r++) {
            for (int c = 0; c < cols - 1; c++) {
                for (int corner = 0; corner < 4; corner++) {
                    if (cornerRatio(cols, dx, dy, deltas, scale, c, r, corner) >= MIN_RATIO) continue;
                    int i = r * cols + c;
                    creased[i] = creased[i + 1] = creased[i + cols] = creased[i + cols + 1] = true;
                    any = true;
                    break;
                }
            }
        }
        return any;
    }

    /** Corners 0..3 go around the cell: {@code (c, r)}, {@code (c+1, r)}, {@code (c+1, r+1)}, {@code (c, r+1)}. */
    private static float cornerRatio(int cols, float dx, float dy, float[] deltas, float scale, int c, int r, int corner) {
        int cornerCol = c + (corner == 1 || corner == 2 ? 1 : 0);
        int cornerRow = r + (corner >= 2 ? 1 : 0);
        int i = cornerRow * cols + cornerCol;
        int alongX = cornerRow * cols + (2 * c + 1 - cornerCol);
        int alongY = (2 * r + 1 - cornerRow) * cols + cornerCol;
        float signX = cornerCol == c ? 1.0f : -1.0f;
        float signY = cornerRow == r ? 1.0f : -1.0f;
        float xx = signX * dx + (deltas[alongX * 2] - deltas[i * 2]) * scale;
        float xy = (deltas[alongX * 2 + 1] - deltas[i * 2 + 1]) * scale;
        float yx = (deltas[alongY * 2] - deltas[i * 2]) * scale;
        float yy = signY * dy + (deltas[alongY * 2 + 1] - deltas[i * 2 + 1]) * scale;
        return (xx * yy - xy * yx) * signX * signY / (dx * dy);
    }

    private static void smooth(int cols, int rows, float[] deltas, boolean[] creased) {
        float[] old = deltas.clone();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int i = r * cols + c;
                if (!creased[i]) continue;
                float sumX = 0.0f;
                float sumY = 0.0f;
                int count = 0;
                for (int k = 0; k < 4; k++) {
                    int nc = c + (k == 0 ? -1 : k == 1 ? 1 : 0);
                    int nr = r + (k == 2 ? -1 : k == 3 ? 1 : 0);
                    if (nc < 0 || nr < 0 || nc >= cols || nr >= rows) continue;
                    int j = nr * cols + nc;
                    sumX += old[j * 2];
                    sumY += old[j * 2 + 1];
                    count++;
                }
                deltas[i * 2] += 0.5f * (sumX / count - old[i * 2]);
                deltas[i * 2 + 1] += 0.5f * (sumY / count - old[i * 2 + 1]);
            }
        }
    }
}
