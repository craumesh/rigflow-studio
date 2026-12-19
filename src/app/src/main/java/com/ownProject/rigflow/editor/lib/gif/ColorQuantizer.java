package com.ownProject.rigflow.editor.lib.gif;

import com.badlogic.gdx.utils.IntIntMap;
import java.nio.ByteBuffer;
import java.util.Arrays;

/**
 * Palette quantization for GIF frames (replaces the native libimagequant of an earlier version of this editor).
 * <p>
 * The palette is built from a histogram of the frame's opaque colors, weighted by an optional importance map: median
 * cut, then a few k-means passes (more at slower speeds). One extra entry is the fully transparent color. Pixels are
 * remapped with serpentine Floyd-Steinberg dithering scaled by the dither level. With a background (the previous frame,
 * which this frame is drawn over), the transparent entry also stands for "show the background": a pixel takes it when
 * it is unchanged, or when the background there is as close to the pixel's palette color as the pixel itself.
 * <p>
 * Pixels are RGBA bytes whose alpha is 0 or 255 (GifEncoder.applyAlpha has already decided transparency).
 * Colors are compared with weighted squared differences (2 R, 4 G, 3 B).
 */
public final class ColorQuantizer {
    private static final int WR = 2, WG = 4, WB = 3;
    /** Above this many distinct colors the histogram is merged into 6-bit (then 5-bit) buckets. */
    private static final int MAX_HISTOGRAM_COLORS = 32768;

    /** Maximum palette size including the transparent entry (2..256). */
    public int maxColors = 256;
    /** 1 (slowest, best) to 10 (fastest). */
    public int speed = 3;

    /** Opaque palette colors (0xRRGGBB) of the last quantize call; the transparent entry is index colorCount. */
    int[] palette = new int[0];
    private int[][] cellCandidates;

    /**
     * Builds the palette for the frame and writes its indexes into indexed. Returns the palette as 0xRRGGBBAA entries;
     * the last entry is the transparent color (alpha 0). Returns null when cancelled.
     *
     * @param importance per pixel, 0 (unimportant) to 255; null for all equal
     * @param background the frame this one is drawn over, or null
     */
    public int[] quantize(ByteBuffer pixels, int width, int height, byte[] importance, ByteBuffer background, float dither, byte[] indexed,
                          Cancellation cancellation) {
        int opaqueColors = Math.max(1, Math.min(256, this.maxColors) - 1);
        this.palette = this.buildPalette(pixels, width * height, importance, opaqueColors);
        this.cellCandidates = new int[32 * 32 * 32][];
        if (cancellation != null && cancellation.isCancelled()) {
            return null;
        }
        if (cancellation != null) {
            cancellation.paletteDone();
        }
        this.remap(pixels, width, height, background, dither, indexed);
        int[] out = new int[this.palette.length + 1];
        for (int i = 0; i < this.palette.length; i++) {
            out[i] = this.palette[i] << 8 | 0xff;
        }
        out[this.palette.length] = 0; // transparent
        return out;
    }

    /** Lets a long quantization stop early and report progress. */
    public interface Cancellation {
        boolean isCancelled();

        void paletteDone();
    }

    // ------------------------------------------------------------------ palette

    private int[] buildPalette(ByteBuffer pixels, int count, byte[] importance, int maxOpaque) {
        // Histogram: color -> index into parallel arrays of weighted sums.
        IntIntMap index = new IntIntMap(1024);
        int[] keys = new int[1024];
        double[] sumR = new double[1024], sumG = new double[1024], sumB = new double[1024], weight = new double[1024];
        int distinct = 0;
        int shift = 0; // bits dropped per channel when merging buckets
        for (int p = 0; p < count; p++) {
            int o = p << 2;
            if ((pixels.get(o + 3) & 0xff) == 0) continue;
            int r = pixels.get(o) & 0xff, g = pixels.get(o + 1) & 0xff, b = pixels.get(o + 2) & 0xff;
            double w = importance == null ? 1.0 : 0.05 + (importance[p] & 0xff) / 255.0;
            int key = (r >> shift) << 16 | (g >> shift) << 8 | (b >> shift);
            int i = index.get(key, -1);
            if (i < 0) {
                if (distinct >= MAX_HISTOGRAM_COLORS && shift < 3) {
                    // Too many colors: merge into coarser buckets and continue at that resolution.
                    shift = shift == 0 ? 2 : 3;
                    IntIntMap merged = new IntIntMap(1024);
                    int n = 0;
                    for (int k = 0; k < distinct; k++) {
                        // Read entry k first: the merged entry it goes to may be k itself (merged indexes never pass k).
                        double kr = sumR[k], kg = sumG[k], kb = sumB[k], kw = weight[k];
                        int mr = (int)(kr / kw) >> shift, mg = (int)(kg / kw) >> shift, mb = (int)(kb / kw) >> shift;
                        int mkey = mr << 16 | mg << 8 | mb;
                        int m = merged.get(mkey, -1);
                        if (m < 0) {
                            m = n++;
                            merged.put(mkey, m);
                            keys[m] = mkey;
                            sumR[m] = sumG[m] = sumB[m] = weight[m] = 0;
                        }
                        sumR[m] += kr;
                        sumG[m] += kg;
                        sumB[m] += kb;
                        weight[m] += kw;
                        if (m != k) {
                            sumR[k] = sumG[k] = sumB[k] = weight[k] = 0;
                        }
                    }
                    index = merged;
                    distinct = n;
                    key = (r >> shift) << 16 | (g >> shift) << 8 | (b >> shift);
                    i = index.get(key, -1);
                }
                if (i < 0) {
                    if (distinct == keys.length) {
                        int size = keys.length * 2;
                        keys = Arrays.copyOf(keys, size);
                        sumR = Arrays.copyOf(sumR, size);
                        sumG = Arrays.copyOf(sumG, size);
                        sumB = Arrays.copyOf(sumB, size);
                        weight = Arrays.copyOf(weight, size);
                    }
                    i = distinct++;
                    index.put(key, i);
                    keys[i] = key;
                    sumR[i] = sumG[i] = sumB[i] = weight[i] = 0;
                }
            }
            sumR[i] += r * w;
            sumG[i] += g * w;
            sumB[i] += b * w;
            weight[i] += w;
        }
        if (distinct == 0) {
            return new int[0];
        }
        double[] cr = new double[distinct], cg = new double[distinct], cb = new double[distinct], cw = new double[distinct];
        for (int i = 0; i < distinct; i++) {
            cw[i] = weight[i];
            cr[i] = sumR[i] / weight[i];
            cg[i] = sumG[i] / weight[i];
            cb[i] = sumB[i] / weight[i];
        }
        if (distinct <= maxOpaque) {
            int[] exact = new int[distinct];
            for (int i = 0; i < distinct; i++) exact[i] = rgb(cr[i], cg[i], cb[i]);
            return dedupe(exact);
        }
        double[][] centers = medianCut(cr, cg, cb, cw, maxOpaque);
        int passes = this.speed <= 2 ? 4 : this.speed <= 5 ? 2 : this.speed <= 8 ? 1 : 0;
        for (int pass = 0; pass < passes; pass++) {
            kMeans(cr, cg, cb, cw, centers);
        }
        int[] out = new int[centers.length];
        for (int i = 0; i < centers.length; i++) out[i] = rgb(centers[i][0], centers[i][1], centers[i][2]);
        return dedupe(out);
    }

    private static int rgb(double r, double g, double b) {
        return clamp(r) << 16 | clamp(g) << 8 | clamp(b);
    }

    private static int clamp(double v) {
        int i = (int)Math.round(v);
        return i < 0 ? 0 : i > 255 ? 255 : i;
    }

    private static int[] dedupe(int[] colors) {
        int[] sorted = colors.clone();
        Arrays.sort(sorted);
        int n = 0;
        for (int i = 0; i < sorted.length; i++) if (i == 0 || sorted[i] != sorted[i - 1]) sorted[n++] = sorted[i];
        return Arrays.copyOf(sorted, n);
    }

    /** Splits the weighted color set into k boxes (largest weighted variance first, at the weighted median); box means. */
    private static double[][] medianCut(double[] r, double[] g, double[] b, double[] w, int k) {
        int n = r.length;
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) order[i] = i;
        // boxes as [start, end) ranges over order
        int[] starts = new int[k], ends = new int[k];
        double[] score = new double[k];
        int boxes = 1;
        starts[0] = 0;
        ends[0] = n;
        score[0] = boxScore(order, 0, n, r, g, b, w, null);
        while (boxes < k) {
            int best = -1;
            for (int i = 0; i < boxes; i++) if (ends[i] - starts[i] > 1 && (best < 0 || score[i] > score[best])) best = i;
            if (best < 0 || score[best] <= 0) break;
            int s = starts[best], e = ends[best];
            double[] channel = new double[1];
            boxScore(order, s, e, r, g, b, w, channel);
            double[] values = channel[0] == 0 ? r : channel[0] == 1 ? g : b;
            Arrays.sort(order, s, e, (p, q) -> Double.compare(values[p], values[q]));
            double total = 0;
            for (int i = s; i < e; i++) total += w[order[i]];
            double half = total / 2, acc = 0;
            int split = s + 1;
            for (int i = s; i < e - 1; i++) {
                acc += w[order[i]];
                if (acc >= half) {
                    split = i + 1;
                    break;
                }
                split = i + 2;
            }
            if (split >= e) split = e - 1;
            ends[best] = split;
            starts[boxes] = split;
            ends[boxes] = e;
            score[best] = boxScore(order, s, split, r, g, b, w, null);
            score[boxes] = boxScore(order, split, e, r, g, b, w, null);
            boxes++;
        }
        double[][] centers = new double[boxes][3];
        for (int i = 0; i < boxes; i++) {
            double sw = 0, sr = 0, sg = 0, sb = 0;
            for (int j = starts[i]; j < ends[i]; j++) {
                int c = order[j];
                sw += w[c];
                sr += r[c] * w[c];
                sg += g[c] * w[c];
                sb += b[c] * w[c];
            }
            centers[i][0] = sr / sw;
            centers[i][1] = sg / sw;
            centers[i][2] = sb / sw;
        }
        return centers;
    }

    /** Weighted sum of squared deviations (color metric); writes the channel with the largest spread to channel[0]. */
    private static double boxScore(Integer[] order, int s, int e, double[] r, double[] g, double[] b, double[] w, double[] channel) {
        double sw = 0, mr = 0, mg = 0, mb = 0;
        for (int i = s; i < e; i++) {
            int c = order[i];
            sw += w[c];
            mr += r[c] * w[c];
            mg += g[c] * w[c];
            mb += b[c] * w[c];
        }
        if (sw == 0) return 0;
        mr /= sw;
        mg /= sw;
        mb /= sw;
        double vr = 0, vg = 0, vb = 0;
        for (int i = s; i < e; i++) {
            int c = order[i];
            vr += w[c] * (r[c] - mr) * (r[c] - mr);
            vg += w[c] * (g[c] - mg) * (g[c] - mg);
            vb += w[c] * (b[c] - mb) * (b[c] - mb);
        }
        vr *= WR;
        vg *= WG;
        vb *= WB;
        if (channel != null) channel[0] = vr >= vg && vr >= vb ? 0 : vg >= vb ? 1 : 2;
        return vr + vg + vb;
    }

    /** One k-means pass: each color to its nearest center, centers to the weighted means (empty ones kept). */
    private static void kMeans(double[] r, double[] g, double[] b, double[] w, double[][] centers) {
        int k = centers.length;
        double[] sw = new double[k], sr = new double[k], sg = new double[k], sb = new double[k];
        for (int i = 0; i < r.length; i++) {
            int best = 0;
            double bestD = Double.MAX_VALUE;
            for (int c = 0; c < k; c++) {
                double dr = r[i] - centers[c][0], dg = g[i] - centers[c][1], db = b[i] - centers[c][2];
                double d = WR * dr * dr + WG * dg * dg + WB * db * db;
                if (d < bestD) {
                    bestD = d;
                    best = c;
                }
            }
            sw[best] += w[i];
            sr[best] += r[i] * w[i];
            sg[best] += g[i] * w[i];
            sb[best] += b[i] * w[i];
        }
        for (int c = 0; c < k; c++) {
            if (sw[c] > 0) {
                centers[c][0] = sr[c] / sw[c];
                centers[c][1] = sg[c] / sw[c];
                centers[c][2] = sb[c] / sw[c];
            }
        }
    }

    // ------------------------------------------------------------------ remapping

    private void remap(ByteBuffer pixels, int width, int height, ByteBuffer background, float dither, byte[] indexed) {
        byte transparent = (byte)this.palette.length;
        boolean diffuse = dither > 0 && this.palette.length > 0;
        float[] errorThis = new float[(width + 2) * 3], errorNext = new float[(width + 2) * 3];
        for (int y = 0; y < height; y++) {
            boolean leftToRight = (y & 1) == 0;
            Arrays.fill(errorNext, 0);
            for (int step = 0; step < width; step++) {
                int x = leftToRight ? step : width - 1 - step;
                int p = y * width + x, o = p << 2;
                int e = (x + 1) * 3;
                if ((pixels.get(o + 3) & 0xff) == 0) {
                    indexed[p] = transparent;
                    continue;
                }
                int r = pixels.get(o) & 0xff, g = pixels.get(o + 1) & 0xff, b = pixels.get(o + 2) & 0xff;
                boolean haveBackground = background != null && (background.get(o + 3) & 0xff) != 0;
                int br = 0, bg = 0, bb = 0;
                if (haveBackground) {
                    br = background.get(o) & 0xff;
                    bg = background.get(o + 1) & 0xff;
                    bb = background.get(o + 2) & 0xff;
                    if (br == r && bg == g && bb == b) { // unchanged since the previous frame
                        indexed[p] = transparent;
                        continue;
                    }
                }
                float tr = r, tg = g, tb = b;
                if (diffuse) {
                    tr = clampF(r + errorThis[e]);
                    tg = clampF(g + errorThis[e + 1]);
                    tb = clampF(b + errorThis[e + 2]);
                }
                int chosen = this.nearest(tr, tg, tb);
                int cr, cg, cb;
                if (chosen < 0) {
                    indexed[p] = transparent;
                    continue;
                }
                cr = this.palette[chosen] >> 16 & 0xff;
                cg = this.palette[chosen] >> 8 & 0xff;
                cb = this.palette[chosen] & 0xff;
                // Show the background instead when it is as close to the chosen palette color as the pixel is
                // (libimagequant's rule). Comparing the background with the pixel itself would keep slowly changing
                // pixels transparent frame after frame, so a fade would never be repainted.
                if (haveBackground && distance(br, bg, bb, cr, cg, cb) <= distance(tr, tg, tb, cr, cg, cb)) {
                    indexed[p] = transparent;
                    cr = br;
                    cg = bg;
                    cb = bb;
                } else {
                    indexed[p] = (byte)chosen;
                }
                if (diffuse) {
                    float er = (tr - cr) * dither, eg = (tg - cg) * dither, eb = (tb - cb) * dither;
                    int ahead = leftToRight ? e + 3 : e - 3, behind = leftToRight ? e - 3 : e + 3;
                    errorThis[ahead] += er * 7 / 16;
                    errorThis[ahead + 1] += eg * 7 / 16;
                    errorThis[ahead + 2] += eb * 7 / 16;
                    errorNext[behind] += er * 3 / 16;
                    errorNext[behind + 1] += eg * 3 / 16;
                    errorNext[behind + 2] += eb * 3 / 16;
                    errorNext[e] += er * 5 / 16;
                    errorNext[e + 1] += eg * 5 / 16;
                    errorNext[e + 2] += eb * 5 / 16;
                    errorNext[ahead] += er / 16;
                    errorNext[ahead + 1] += eg / 16;
                    errorNext[ahead + 2] += eb / 16;
                }
            }
            float[] swap = errorThis;
            errorThis = errorNext;
            errorNext = swap;
        }
    }

    private static float clampF(float v) {
        return v < 0 ? 0 : v > 255 ? 255 : v;
    }

    private static float distance(float r, float g, float b, int pr, int pg, int pb) {
        float dr = r - pr, dg = g - pg, db = b - pb;
        return WR * dr * dr + WG * dg * dg + WB * db * db;
    }

    /** Index of the nearest opaque palette color (exact), or -1 with an empty palette. */
    int nearest(float r, float g, float b) {
        if (this.palette.length == 0) return -1;
        int cell = (Math.min(255, (int)r) >> 3) << 10 | (Math.min(255, (int)g) >> 3) << 5 | Math.min(255, (int)b) >> 3;
        int[] candidates = this.cellCandidates[cell];
        if (candidates == null) {
            candidates = this.cellCandidates[cell] = this.candidatesFor(cell);
        }
        int best = candidates[0];
        float bestD = Float.MAX_VALUE;
        for (int c : candidates) {
            int pc = this.palette[c];
            float d = distance(r, g, b, pc >> 16 & 0xff, pc >> 8 & 0xff, pc & 0xff);
            if (d < bestD) {
                bestD = d;
                best = c;
            }
        }
        return best;
    }

    /**
     * Palette entries that can be nearest to some point of the 8x8x8 color cell: those within (distance of the
     * center's nearest + the cell's half diagonal) of the cell center, in the weighted metric.
     */
    private int[] candidatesFor(int cell) {
        float cr = ((cell >> 10) << 3) + 4, cg = ((cell >> 5 & 31) << 3) + 4, cb = ((cell & 31) << 3) + 4;
        float halfDiagonal = (float)Math.sqrt((WR + WG + WB) * 4 * 4); // every point of the cell is within 4 per channel
        float nearestD = Float.MAX_VALUE;
        for (int pc : this.palette) nearestD = Math.min(nearestD, distance(cr, cg, cb, pc >> 16 & 0xff, pc >> 8 & 0xff, pc & 0xff));
        float limit = (float)Math.sqrt(nearestD) + 2 * halfDiagonal;
        limit *= limit;
        int[] out = new int[this.palette.length];
        int n = 0;
        for (int i = 0; i < this.palette.length; i++) {
            int pc = this.palette[i];
            if (distance(cr, cg, cb, pc >> 16 & 0xff, pc >> 8 & 0xff, pc & 0xff) <= limit) out[n++] = i;
        }
        return Arrays.copyOf(out, n);
    }
}
