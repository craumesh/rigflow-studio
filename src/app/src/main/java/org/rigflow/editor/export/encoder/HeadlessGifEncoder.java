package org.rigflow.editor.export.encoder;

import org.rigflow.editor.lib.gif.ColorQuantizer;
import org.rigflow.editor.lib.gif.GifDisposalMode;
import org.rigflow.editor.lib.gif.GifWriter;
import java.io.ByteArrayOutputStream;
import java.io.Closeable;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.List;

/**
 * Streaming animated GIF89a encoder for headless (no GL context) exports such as the MCP {@code export.asset} tool.
 *
 * <p>Uses the same {@link ColorQuantizer} and LZW {@link GifWriter} as the editor's {@code GifSequenceEncoder}, but takes
 * plain ARGB frames instead of libGDX pixmaps, and writes each frame as it arrives so long exports never hold every frame
 * in memory. Every frame gets its own local palette. GIF has 1-bit transparency, so in transparent mode pixels below
 * {@link Options#alphaThreshold} become fully transparent and the rest fully opaque.
 *
 * <p>Opaque output reuses the previous frame: a pixel whose source moved but stays within
 * {@link Options#temporalTolerance} of what is already on screen is left transparent (disposal "do not dispose"), and only
 * the bounding box of the repainted pixels is written. A pixel whose source did not change at all is only left alone when
 * the screen already shows it within one level, so quantization error from an earlier frame (for example a flat background
 * the head just moved off) is repainted instead of being frozen in as a ghost.
 */
public final class HeadlessGifEncoder implements Closeable {
    /** Shortest delay written, in 1/100 s: browsers play 0 and 1 as 10 (100 ms). */
    public static final int MIN_DELAY_CS = 2;
    /** Largest frame accepted (pixels), so the per-frame buffers stay well inside the int/array limits. */
    public static final long MAX_PIXELS = 16L * 1024 * 1024;

    /** One frame: ARGB pixels (row-major, width*height) and how long it stays on screen. */
    public record Frame(int[] argb, int durationMs) {
    }

    /**
     * @param maxColors         palette size per frame including the transparent entry, 2..256
     * @param dither            error diffusion strength, 0 (off) to 1
     * @param speed             quantizer speed, 1 (best) to 10 (fastest)
     * @param loopCount         0 = loop forever, 1 = play once, n = play n times
     * @param transparent       keep alpha (1-bit); false writes opaque frames
     * @param alphaThreshold    alpha (0..255) at or above which a pixel stays visible in transparent mode
     * @param temporalTolerance opaque mode only: largest per-channel difference (0..255) from the pixel already on screen
     *                          that a changed source pixel may keep; negative writes every frame in full
     */
    public record Options(int maxColors, float dither, int speed, int loopCount, boolean transparent, int alphaThreshold,
                          int temporalTolerance) {
        public static Options defaults() {
            return new Options(256, 0.5f, 3, 0, false, 128, 3);
        }
    }

    private final int width, height, pixelCount;
    private final Options opt;
    private final GifWriter writer = new GifWriter();
    private final ColorQuantizer quantizer = new ColorQuantizer();
    private final float dither;
    private final int threshold, tolerance, disposal;
    private final boolean reuse;
    private final ByteBuffer rgba;
    private final byte[] indexed;
    /** What the viewer sees after the frames written so far (RGBA); null before the first frame. Opaque reuse only. */
    private ByteBuffer shown;
    /** The previous frame's source pixels (opaque RGB), to tell a still pixel from a moving one. Opaque reuse only. */
    private int[] previousSource;
    private int carriedMs;
    private int frameCount;
    private boolean finished;

    /** Writes the GIF header to {@code out}; add frames with {@link #addFrame}, then call {@link #finish()}. */
    public HeadlessGifEncoder(OutputStream out, int width, int height, Options options) throws IOException {
        if (out == null) throw new IllegalArgumentException("out cannot be null.");
        if (width <= 0 || height <= 0 || width > 65535 || height > 65535 || (long) width * height > MAX_PIXELS) {
            throw new IllegalArgumentException("GIF size out of range: " + width + "x" + height
                    + " (max 65535 per side and " + MAX_PIXELS + " pixels)");
        }
        this.width = width;
        this.height = height;
        this.pixelCount = width * height;
        this.opt = options != null ? options : Options.defaults();
        quantizer.maxColors = Math.max(2, Math.min(256, opt.maxColors()));
        quantizer.speed = Math.max(1, Math.min(10, opt.speed()));
        dither = Math.max(0.0f, Math.min(1.0f, opt.dither()));
        threshold = Math.max(1, Math.min(255, opt.alphaThreshold()));
        reuse = !opt.transparent() && opt.temporalTolerance() >= 0;
        tolerance = Math.min(255, Math.max(0, opt.temporalTolerance()));
        disposal = opt.transparent() ? GifDisposalMode.RESTORE_TO_BACKGROUND : GifDisposalMode.DO_NOT_DISPOSE;
        rgba = ByteBuffer.allocate(pixelCount * 4);
        indexed = new byte[pixelCount];

        writer.output = out;
        writer.width = width;
        writer.height = height;
        writer.globalColorTableBits = 0;
        // Header + logical screen descriptor: no global color table, 8-bit color resolution.
        writer.writeString("GIF89a");
        writer.writeShort(width);
        writer.writeShort(height);
        writer.output.write(0x70);
        writer.output.write(0);
        writer.output.write(0);
        int loops = Math.max(0, Math.min(65535, opt.loopCount()));
        if (loops == 0) {
            writer.writeNetscapeExtension(0);
        } else if (loops > 1) {
            writer.writeNetscapeExtension(loops - 1);
        }
    }

    /** Encodes a whole animation into memory (convenient for small GIFs and tests). */
    public static byte[] encode(int width, int height, List<Frame> frames, Options options) throws IOException {
        if (frames == null || frames.isEmpty()) {
            throw new IllegalArgumentException("No frames to encode.");
        }
        long guess = Math.min(64L * 1024 * 1024, (long) width * height * frames.size() / 3 + 1024);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream((int) Math.max(1024, guess));
        try (HeadlessGifEncoder enc = new HeadlessGifEncoder(bytes, width, height, options)) {
            for (Frame f : frames) enc.addFrame(f.argb(), f.durationMs());
            enc.finish();
        }
        return bytes.toByteArray();
    }

    public int frameCount() {
        return frameCount;
    }

    private static int maxChannelDiff(int a, int b) {
        int dr = Math.abs(((a >>> 16) & 0xFF) - ((b >>> 16) & 0xFF));
        int dg = Math.abs(((a >>> 8) & 0xFF) - ((b >>> 8) & 0xFF));
        int db = Math.abs((a & 0xFF) - (b & 0xFF));
        return Math.max(dr, Math.max(dg, db));
    }

    public void addFrame(int[] argb, int durationMs) throws IOException {
        if (finished) throw new IllegalStateException("GIF already finished.");
        if (argb == null || argb.length != pixelCount) {
            throw new IllegalArgumentException("Frame must have " + pixelCount + " pixels.");
        }
        boolean anyTransparent = false;
        int[] source = reuse ? new int[pixelCount] : null;
        for (int i = 0, o = 0; i < pixelCount; i++, o += 4) {
            int c = argb[i];
            int a = c >>> 24;
            if (opt.transparent()) {
                if (a < threshold) {
                    rgba.put(o, (byte) 0).put(o + 1, (byte) 0).put(o + 2, (byte) 0).put(o + 3, (byte) 0);
                    anyTransparent = true;
                    continue;
                }
            } else if (a < 255) {
                // Opaque output: composite onto black so partially transparent edges keep their weight.
                int r = ((c >>> 16) & 0xFF) * a / 255, g = ((c >>> 8) & 0xFF) * a / 255, b = (c & 0xFF) * a / 255;
                c = (r << 16) | (g << 8) | b;
            }
            c &= 0xFFFFFF;
            if (reuse) {
                source[i] = c;
                if (shown != null) {
                    int onScreen = ((shown.get(o) & 0xFF) << 16) | ((shown.get(o + 1) & 0xFF) << 8) | (shown.get(o + 2) & 0xFF);
                    boolean still = previousSource[i] == c;
                    // A moving pixel may keep a screen color within the tolerance; a still one only an (almost) exact one,
                    // so quantization error left by an earlier frame gets repainted instead of sticking.
                    if (maxChannelDiff(c, onScreen) <= (still ? Math.min(1, tolerance) : tolerance)) {
                        rgba.put(o, (byte) 0).put(o + 1, (byte) 0).put(o + 2, (byte) 0).put(o + 3, (byte) 0);
                        anyTransparent = true;
                        continue;
                    }
                }
            }
            rgba.put(o, (byte) (c >>> 16)).put(o + 1, (byte) (c >>> 8)).put(o + 2, (byte) c).put(o + 3, (byte) 0xFF);
        }
        int[] palette = quantizer.quantize(rgba, width, height, null, shown, dither, indexed, null);
        if (palette == null) {
            throw new IOException("GIF quantization was cancelled.");
        }
        int transparentIndex = palette.length - 1; // ColorQuantizer puts the transparent entry last
        int minX = 0, minY = 0, maxX = width - 1, maxY = height - 1;
        if (reuse) {
            if (shown == null) {
                shown = ByteBuffer.allocate(pixelCount * 4);
            } else {
                minX = width;
                minY = height;
                maxX = -1;
                maxY = -1;
            }
            byte t = (byte) transparentIndex;
            for (int p = 0, o = 0; p < pixelCount; p++, o += 4) {
                if (indexed[p] == t) {
                    anyTransparent = true;
                    continue;
                }
                int col = palette[indexed[p] & 0xFF];
                shown.put(o, (byte) (col >>> 24)).put(o + 1, (byte) (col >>> 16)).put(o + 2, (byte) (col >>> 8))
                        .put(o + 3, (byte) 0xFF);
                int x = p % width, y = p / width;
                if (x < minX) minX = x;
                if (x > maxX) maxX = x;
                if (y < minY) minY = y;
                if (y > maxY) maxY = y;
            }
            if (maxX < 0) { // nothing changed: a 1x1 transparent patch keeps the frame and its delay
                minX = minY = maxX = maxY = 0;
                indexed[0] = t;
                anyTransparent = true;
            }
            previousSource = source;
        }
        int tableSize = 2;
        while (tableSize < palette.length) {
            tableSize <<= 1;
        }
        byte[] table = new byte[tableSize * 3];
        for (int i = 0; i < palette.length; i++) {
            int p = palette[i];
            table[i * 3] = (byte) (p >>> 24);
            table[i * 3 + 1] = (byte) (p >>> 16);
            table[i * 3 + 2] = (byte) (p >>> 8);
        }
        // GIF delays are in 1/100 s: carry the rounding remainder so long animations keep their real duration.
        int totalMs = Math.max(0, durationMs) + carriedMs;
        int delayCs = Math.max(MIN_DELAY_CS, Math.min(65535, totalMs / 10));
        carriedMs = Math.max(0, totalMs - delayCs * 10);
        writer.writeFrame(indexed, minX, minY, maxX - minX + 1, maxY - minY + 1, table,
                anyTransparent ? transparentIndex : -1, disposal, delayCs);
        frameCount++;
    }

    /** Writes the trailer and closes the output stream. */
    public void finish() throws IOException {
        if (finished) return;
        if (frameCount == 0) throw new IllegalStateException("No frames were added.");
        finished = true;
        writer.close();
    }

    /** Closes the output without a trailer when {@link #finish()} was not reached (an aborted export). */
    @Override
    public void close() throws IOException {
        if (!finished) {
            finished = true;
            writer.output.close();
        }
    }
}
