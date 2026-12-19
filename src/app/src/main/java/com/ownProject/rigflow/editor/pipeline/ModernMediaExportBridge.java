package com.ownProject.rigflow.editor.pipeline;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Modern media export bridge providing:
 * - Spec-valid lossless WebP RIFF/VP8L bitstream encoder (signature 0x2F, 28-bit dims/alpha/version,
 *   5 canonical prefix-code trees for G/R/B/A/distance with simple 1-symbol or fixed-depth normal codes)
 * - Header decoder/validator for VP8L containers
 * - ffmpeg (WebM VP9 + alpha) / cwebp CLI command builders, availability probe, and bounded executor.
 */
public final class ModernMediaExportBridge {
    private static final byte[] RIFF = "RIFF".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] WEBP = "WEBP".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] VP8L = "VP8L".getBytes(StandardCharsets.US_ASCII);
    private static final byte VP8L_SIGNATURE = 0x2F;

    public record Vp8lHeader(int width, int height, boolean hasAlpha, int version, int payloadBytes) {}

    public record ProcessResult(int exitCode, String stdout, String stderr) {}

    private ModernMediaExportBridge() {}

    /**
     * Encodes an ARGB pixel buffer into a spec-valid RIFF/WEBP/VP8L lossless bitstream:
     * - no transforms (bit 0), no color cache (bit 0), no meta prefix codes (bit 0)
     * - 5 literal prefix code trees (G+length=280, R=256, B=256, A=256, Dist=40)
     * - LSB-first packed literal pixel stream matching Google/RFC 9649 VP8L syntax.
     */
    public record AnimationFrame(int[] argb, int durationMs) {}

    public record AnimatedWebpHeader(
            int width, int height, boolean hasAlpha, int loopCount, int frameCount, int totalDurationMs) {}

    public static byte[] encodeWebpVp8lContainer(int width, int height, int[] argb, boolean hasAlpha) {
        int w = Math.max(1, Math.min(16384, width));
        int h = Math.max(1, Math.min(16384, height));
        byte[] vp8lPayload = encodeVp8lPayload(w, h, argb, hasAlpha);
        int paddedLen = vp8lPayload.length + (vp8lPayload.length & 1);
        int riffSize = 4 + 8 + paddedLen;

        ByteBuffer out = ByteBuffer.allocate(8 + riffSize).order(ByteOrder.LITTLE_ENDIAN);
        out.put(RIFF);
        out.putInt(riffSize);
        out.put(WEBP);
        out.put(VP8L);
        out.putInt(vp8lPayload.length);
        out.put(vp8lPayload);
        if ((vp8lPayload.length & 1) != 0) {
            out.put((byte) 0);
        }
        return out.array();
    }

    /**
     * Encodes a multi-frame lossless animated WebP container following RFC 9649
     * ({@code RIFF/WEBP} with {@code VP8X}, {@code ANIM}, and {@code ANMF/VP8L} chunks).
     */
    public static byte[] encodeAnimatedWebp(
            int width, int height, List<AnimationFrame> frames, int loopCount, int bgColorBgra) {
        if (frames == null || frames.isEmpty()) {
            throw new IllegalArgumentException("Animated WebP requires at least 1 frame");
        }
        int w = Math.max(1, Math.min(16384, width));
        int h = Math.max(1, Math.min(16384, height));
        byte[][] payloads = new byte[frames.size()][];
        int totalAnmfBytes = 0;
        for (int i = 0; i < frames.size(); i++) {
            byte[] vp8l = encodeVp8lPayload(w, h, frames.get(i).argb(), true);
            payloads[i] = vp8l;
            int innerLen = 16 + 8 + vp8l.length + (vp8l.length & 1);
            totalAnmfBytes += 8 + innerLen + (innerLen & 1);
        }
        // VP8X (8+10) + ANIM (8+6) + ANMF chunks
        int riffSize = 4 + 18 + 14 + totalAnmfBytes;
        ByteBuffer out = ByteBuffer.allocate(8 + riffSize).order(ByteOrder.LITTLE_ENDIAN);
        out.put(RIFF);
        out.putInt(riffSize);
        out.put(WEBP);

        // VP8X chunk
        out.put(new byte[] { 'V', 'P', '8', 'X' });
        out.putInt(10);
        out.put((byte) 0x12); // bit 1 = Animation (0x02), bit 4 = Alpha (0x10)
        out.put((byte) 0).put((byte) 0).put((byte) 0);
        put24Le(out, w - 1);
        put24Le(out, h - 1);

        // ANIM chunk
        out.put(new byte[] { 'A', 'N', 'I', 'M' });
        out.putInt(6);
        out.putInt(bgColorBgra);
        out.putShort((short) (loopCount & 0xFFFF));

        // ANMF chunks
        for (int i = 0; i < frames.size(); i++) {
            byte[] vp8l = payloads[i];
            int durationMs = Math.max(1, Math.min(0xFFFFFF, frames.get(i).durationMs()));
            int vp8lPad = vp8l.length & 1;
            int anmfPayloadLen = 16 + 8 + vp8l.length + vp8lPad;
            out.put(new byte[] { 'A', 'N', 'M', 'F' });
            out.putInt(anmfPayloadLen);
            put24Le(out, 0); // frameX / 2
            put24Le(out, 0); // frameY / 2
            put24Le(out, w - 1);
            put24Le(out, h - 1);
            put24Le(out, durationMs);
            out.put((byte) 0x03); // no-blend + dispose-to-bg
            out.put(VP8L);
            out.putInt(vp8l.length);
            out.put(vp8l);
            if (vp8lPad != 0) {
                out.put((byte) 0);
            }
            if ((anmfPayloadLen & 1) != 0) {
                out.put((byte) 0);
            }
        }
        return out.array();
    }

    /** Parses and validates an animated WebP container ({@code VP8X/ANIM/ANMF/VP8L}). */
    public static AnimatedWebpHeader decodeAnimatedWebpHeader(byte[] webpBytes) {
        if (webpBytes == null || webpBytes.length < 44) {
            throw new IllegalArgumentException("Buffer too short for animated WebP container");
        }
        ByteBuffer bb = ByteBuffer.wrap(webpBytes).order(ByteOrder.LITTLE_ENDIAN);
        String riff = readFourCc(bb);
        int riffSize = bb.getInt();
        String webp = readFourCc(bb);
        if (!"RIFF".equals(riff) || !"WEBP".equals(webp) || riffSize + 8 != webpBytes.length) {
            throw new IllegalArgumentException("Invalid RIFF/WEBP animated header");
        }
        int width = 0, height = 0, loopCount = 0, frameCount = 0, totalMs = 0;
        boolean hasAlpha = false, sawVp8x = false, sawAnim = false;
        while (bb.remaining() >= 8) {
            String id = readFourCc(bb);
            int size = bb.getInt();
            int start = bb.position();
            if (size < 0 || start + size > webpBytes.length) {
                throw new IllegalArgumentException("Truncated chunk: " + id);
            }
            switch (id) {
                case "VP8X" -> {
                    int flags = bb.get(start) & 0xFF;
                    hasAlpha = (flags & 0x10) != 0;
                    if ((flags & 0x02) == 0) {
                        throw new IllegalArgumentException("VP8X animation flag not set");
                    }
                    width = get24Le(bb, start + 4) + 1;
                    height = get24Le(bb, start + 7) + 1;
                    sawVp8x = true;
                }
                case "ANIM" -> {
                    loopCount = bb.getShort(start + 4) & 0xFFFF;
                    sawAnim = true;
                }
                case "ANMF" -> {
                    totalMs += get24Le(bb, start + 12);
                    int subPos = start + 16;
                    if (subPos + 9 > start + size) {
                        throw new IllegalArgumentException("Truncated ANMF subchunk");
                    }
                    String subId = new String(webpBytes, subPos, 4, StandardCharsets.US_ASCII);
                    if (!"VP8L".equals(subId) || (webpBytes[subPos + 8] & 0xFF) != (VP8L_SIGNATURE & 0xFF)) {
                        throw new IllegalArgumentException("ANMF frame missing valid VP8L payload");
                    }
                    frameCount++;
                }
                default -> {}
            }
            bb.position(start + size + (size & 1));
        }
        if (!sawVp8x || !sawAnim || frameCount == 0) {
            throw new IllegalArgumentException("Missing required VP8X/ANIM/ANMF chunks");
        }
        return new AnimatedWebpHeader(width, height, hasAlpha, loopCount, frameCount, totalMs);
    }

    private static byte[] encodeVp8lPayload(int w, int h, int[] argb, boolean hasAlpha) {
        int expected = w * h;
        int[] pixels = new int[expected];
        if (argb != null) {
            System.arraycopy(argb, 0, pixels, 0, Math.min(expected, argb.length));
        }
        BitWriter bw = new BitWriter();
        bw.writeBits(VP8L_SIGNATURE & 0xFF, 8);
        int dims = ((w - 1) & 0x3FFF)
                | (((h - 1) & 0x3FFF) << 14)
                | ((hasAlpha ? 1 : 0) << 28);
        bw.writeBits(dims, 32);
        bw.writeBits(0, 1); // no transform
        bw.writeBits(0, 1); // no color cache
        bw.writeBits(0, 1); // no meta prefix codes

        int[] chG = new int[expected];
        int[] chR = new int[expected];
        int[] chB = new int[expected];
        int[] chA = new int[expected];
        for (int i = 0; i < expected; i++) {
            int p = pixels[i];
            chA[i] = (p >>> 24) & 0xFF;
            chR[i] = (p >>> 16) & 0xFF;
            chG[i] = (p >>> 8) & 0xFF;
            chB[i] = p & 0xFF;
        }
        boolean gSingle = allSame(chG);
        boolean rSingle = allSame(chR);
        boolean bSingle = allSame(chB);
        boolean aSingle = allSame(chA);
        writeChannelTree(bw, gSingle, chG[0], 280);
        writeChannelTree(bw, rSingle, chR[0], 256);
        writeChannelTree(bw, bSingle, chB[0], 256);
        writeChannelTree(bw, aSingle, chA[0], 256);
        writeSimpleOneSymbol(bw, 0);
        for (int i = 0; i < expected; i++) {
            if (!gSingle) bw.writeBits(bitReverse8(chG[i]), 8);
            if (!rSingle) bw.writeBits(bitReverse8(chR[i]), 8);
            if (!bSingle) bw.writeBits(bitReverse8(chB[i]), 8);
            if (!aSingle) bw.writeBits(bitReverse8(chA[i]), 8);
        }
        return bw.toByteArray();
    }

    private static void put24Le(ByteBuffer bb, int value) {
        bb.put((byte) (value & 0xFF));
        bb.put((byte) ((value >>> 8) & 0xFF));
        bb.put((byte) ((value >>> 16) & 0xFF));
    }

    private static int get24Le(ByteBuffer bb, int pos) {
        return (bb.get(pos) & 0xFF)
                | ((bb.get(pos + 1) & 0xFF) << 8)
                | ((bb.get(pos + 2) & 0xFF) << 16);
    }

    private static String readFourCc(ByteBuffer bb) {
        byte[] b = new byte[4];
        bb.get(b);
        return new String(b, StandardCharsets.US_ASCII);
    }

    /** Parses and validates a RIFF/WEBP/VP8L header, throwing IllegalArgumentException on malformed data. */
    public static Vp8lHeader decodeWebpVp8lHeader(byte[] webpBytes) {
        if (webpBytes == null || webpBytes.length < 25) {
            throw new IllegalArgumentException("Buffer too short for WebP VP8L container");
        }
        ByteBuffer bb = ByteBuffer.wrap(webpBytes).order(ByteOrder.LITTLE_ENDIAN);
        byte[] riff = new byte[4];
        bb.get(riff);
        int riffSize = bb.getInt();
        byte[] webp = new byte[4];
        bb.get(webp);
        byte[] chunk = new byte[4];
        bb.get(chunk);
        int payloadLen = bb.getInt();
        if (!"RIFF".equals(new String(riff, StandardCharsets.US_ASCII))
                || !"WEBP".equals(new String(webp, StandardCharsets.US_ASCII))
                || !"VP8L".equals(new String(chunk, StandardCharsets.US_ASCII))) {
            throw new IllegalArgumentException("Invalid RIFF/WEBP/VP8L container magic");
        }
        if (riffSize + 8 != webpBytes.length) {
            throw new IllegalArgumentException("RIFF size mismatch: " + riffSize);
        }
        if ((bb.get() & 0xFF) != (VP8L_SIGNATURE & 0xFF)) {
            throw new IllegalArgumentException("Missing VP8L signature byte 0x2F");
        }
        int dims = bb.getInt();
        int width = (dims & 0x3FFF) + 1;
        int height = ((dims >>> 14) & 0x3FFF) + 1;
        boolean hasAlpha = ((dims >>> 28) & 1) != 0;
        int version = (dims >>> 29) & 0x7;
        if (version != 0) {
            throw new IllegalArgumentException("Unsupported VP8L version: " + version);
        }
        return new Vp8lHeader(width, height, hasAlpha, version, payloadLen);
    }

    private static void writeChannelTree(BitWriter bw, boolean isSingle, int firstSymbol, int alphabetSize) {
        if (isSingle) {
            writeSimpleOneSymbol(bw, firstSymbol);
            return;
        }
        // Normal code length code: 0 bit prefix, num_code_lengths=12 (encoded as 8 in 4 bits)
        // Code length alphabet assigns 1-bit code to symbol 0 and symbol 8 via explicit lengths
        bw.writeBits(0, 1);
        bw.writeBits(8, 4); // 4 + 8 = 12 code-length symbols (indices 0..11; idx 2 = sym 0, idx 11 = sym 8)
        for (int i = 0; i < 12; i++) {
            int len = (i == 2 || i == 11) ? 1 : 0; // sym 0 -> code 0, sym 8 -> code 1
            bw.writeBits(len, 3);
        }
        bw.writeBits(0, 1); // use_max_symbol = 0 (use full alphabet)
        // Emit 8-bit length for literals 0..255 (symbol 8 -> bit 1) and 0-bit for remaining symbols (symbol 0 -> bit 0)
        for (int sym = 0; sym < alphabetSize; sym++) {
            bw.writeBits(sym < 256 ? 1 : 0, 1);
        }
    }

    private static void writeSimpleOneSymbol(BitWriter bw, int symbol) {
        bw.writeBits(1, 1); // simple code length code
        bw.writeBits(0, 1); // num_symbols - 1 = 0 (1 symbol)
        bw.writeBits(1, 1); // is_first_8bits = 1 (8-bit symbol)
        bw.writeBits(symbol & 0xFF, 8);
    }

    private static boolean allSame(int[] arr) {
        int v = arr[0];
        for (int i = 1; i < arr.length; i++) {
            if (arr[i] != v) return false;
        }
        return true;
    }

    private static int bitReverse8(int b) {
        return Integer.reverse(b) >>> 24;
    }

    private static final class BitWriter {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream(128);
        private int current;
        private int bitCount;

        void writeBits(int value, int bits) {
            for (int i = 0; i < bits; i++) {
                current |= ((value >>> i) & 1) << bitCount;
                bitCount++;
                if (bitCount == 8) {
                    out.write(current);
                    current = 0;
                    bitCount = 0;
                }
            }
        }

        byte[] toByteArray() {
            if (bitCount > 0) {
                out.write(current);
                current = 0;
                bitCount = 0;
            }
            return out.toByteArray();
        }
    }

    public static List<String> buildWebmVp9AlphaCommand(
            String ffmpegPath, String framePattern, int fps, String outputWebmPath, int crf) {
        String bin = (ffmpegPath == null || ffmpegPath.isBlank()) ? "ffmpeg" : ffmpegPath;
        int safeFps = Math.max(1, fps);
        int safeCrf = Math.max(0, Math.min(63, crf));
        return List.of(
                bin, "-y",
                "-framerate", Integer.toString(safeFps),
                "-i", framePattern,
                "-c:v", "libvpx-vp9",
                "-pix_fmt", "yuva420p",
                "-b:v", "0",
                "-crf", Integer.toString(safeCrf),
                "-auto-alt-ref", "0",
                outputWebmPath);
    }

    public static List<String> buildCwebpCommand(
            String cwebpPath, String inputPngPath, String outputWebpPath, boolean lossless, int quality) {
        String bin = (cwebpPath == null || cwebpPath.isBlank()) ? "cwebp" : cwebpPath;
        if (lossless) {
            return List.of(bin, "-lossless", "-z", "6", inputPngPath, "-o", outputWebpPath);
        }
        int q = Math.max(0, Math.min(100, quality));
        return List.of(bin, "-q", String.format(Locale.ROOT, "%d", q), inputPngPath, "-o", outputWebpPath);
    }

    public static ProcessResult runExternalEncoder(List<String> command, Path workingDir, long timeoutMs)
            throws IOException, InterruptedException {
        ProcessBuilder pb = new ProcessBuilder(command);
        if (workingDir != null) pb.directory(workingDir.toFile());
        Process proc = pb.start();
        boolean finished = proc.waitFor(Math.max(1000L, timeoutMs), TimeUnit.MILLISECONDS);
        if (!finished) {
            proc.destroyForcibly();
            return new ProcessResult(-1, "", "Encoder timed out after " + timeoutMs + "ms");
        }
        String stdout = new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        String stderr = new String(proc.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
        return new ProcessResult(proc.exitValue(), stdout, stderr);
    }

    public static boolean isExecutableOnPath(String toolName) {
        if (toolName == null || toolName.isBlank()) return false;
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null || pathEnv.isBlank()) return false;
        String sep = System.getProperty("path.separator", ":");
        boolean win = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
        for (String dir : pathEnv.split(java.util.regex.Pattern.quote(sep))) {
            if (dir.isBlank()) continue;
            java.io.File cand = new java.io.File(dir, toolName);
            if (cand.isFile() && cand.canExecute()) return true;
            if (win) {
                java.io.File exe = new java.io.File(dir, toolName + ".exe");
                if (exe.isFile()) return true;
            }
        }
        return false;
    }
}
