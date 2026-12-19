package com.ownProject.rigflow.editor.export.encoder;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.utils.GdxNativesLoader;
import com.ownProject.rigflow.editor.export.ExportApng;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import com.ownProject.rigflow.test.Headless;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that in an APNG that ApngSequenceEncoder writes, a frame equal to the one before it is written as a
 * 1x1 transparent frame, and when the frame before it was partly transparent that earlier frame is disposed to the background, so the
 * viewer shows an empty picture instead of the repeated frame. The code also has three suspect spots that are measured here with the same scenes
 * (the unchanged-pixel test looks at RGB only; a frame that disposes to the background is blended with SOURCE; the background dispose clears the
 * frame's region, which for a frame that holds only the changes is smaller than the picture).
 * <p>
 * The test reads the file back with its own APNG decoder and compositor (PNG chunks, inflate, scanline filters 0 to 4, dispose none / background /
 * previous, blend source / over) and compares the picture shown after each frame with the frame that went in. The rules were fixed before the
 * measurement:
 * <ul>
 * <li>two pixels are the same when both have alpha 0, or all four RGBA bytes are equal;</li>
 * <li>the canvas starts as (0,0,0,0). The first frame covers the canvas. Before a frame is drawn the dispose of the frame before it is applied
 * (none: nothing; background: its region becomes (0,0,0,0); previous: the canvas is what it was before that frame was drawn). Blend source
 * replaces the pixels of the region. Blend over: source alpha 255 gives the source, source alpha 0 leaves the canvas, canvas alpha 0 gives the source,
 * otherwise a = as + ad (255 - as) / 255 and c = (cs as + cd ad (255 - as) / 255) / a, in double and rounded;</li>
 * <li>the picture shown by a frame is the canvas right after that frame is drawn; one loop is looked at.</li>
 * </ul>
 * The compositor is checked first (it must be right before the encoder is measured): three short APNGs written by hand here with the expected pictures
 * worked out by hand (background then source; none then over; a partial region and previous), and a PNG written by PngEncoder that is
 * decoded by this decoder and by ImageIO.
 * <p>
 * The scenes are drawn in small pictures and fed to the same entry points as the export (ApngSequenceEncoder begin, writeFrame, finish). Every scene prints
 * one line {@code APNG-CHECK <scene> diff=<pixels that differ, all frames> size=<file bytes>}; the verdict is diff == 0. The file size has no goal; it is
 * printed for the before and after of the fix.
 */
public class ApngCompositeTest {
    // ------------------------------------------------------------------ APNG decoder

    static final int NONE = 0, BACKGROUND = 1, PREVIOUS = 2;
    static final int SOURCE = 0, OVER = 1;

    static final class Frame {
        int x, y, width, height, dispose, blend, delayNumerator, delayDenominator;
        final ByteArrayOutputStream compressed = new ByteArrayOutputStream();
        byte[] rgba; // width * height * 4

        @Override
        public String toString() {
            return "(" + x + "," + y + " " + width + "x" + height + " dispose " + new String[]{"none", "background", "previous"}[dispose] + " blend " + (blend == SOURCE ? "source" : "over") + ")";
        }
    }

    static final class Apng {
        int width, height, declaredFrames = -1;
        final List<Frame> frames = new ArrayList<>();
    }

    private static int int32(byte[] b, int offset) {
        return (b[offset] & 0xff) << 24 | (b[offset + 1] & 0xff) << 16 | (b[offset + 2] & 0xff) << 8 | (b[offset + 3] & 0xff);
    }

    private static int int16(byte[] b, int offset) {
        return (b[offset] & 0xff) << 8 | (b[offset + 1] & 0xff);
    }

    /** Reads a PNG or an APNG (8 bit RGBA, no interlace). A PNG without fcTL is one frame covering the picture. */
    static Apng decode(byte[] file) throws IOException, DataFormatException {
        byte[] signature = {(byte)0x89, 'P', 'N', 'G', 13, 10, 26, 10};
        assertTrue("PNG signature", file.length > 8 && Arrays.equals(Arrays.copyOf(file, 8), signature));
        Apng apng = new Apng();
        int pos = 8, expectedSequence = 0;
        Frame current = null;
        boolean ended = false;
        while (pos < file.length) {
            int length = int32(file, pos);
            String type = new String(file, pos + 4, 4, "ISO-8859-1");
            assertTrue("chunk " + type + " fits in the file", length >= 0 && pos + 12 + length <= file.length);
            CRC32 crc = new CRC32();
            crc.update(file, pos + 4, 4 + length);
            assertEquals("CRC of the chunk " + type + " at " + pos, crc.getValue() & 0xffffffffL, int32(file, pos + 8 + length) & 0xffffffffL);
            int data = pos + 8;
            switch (type) {
                case "IHDR":
                    apng.width = int32(file, data);
                    apng.height = int32(file, data + 4);
                    assertEquals("bit depth", 8, file[data + 8]);
                    assertEquals("color type (RGBA)", 6, file[data + 9]);
                    assertEquals("interlace", 0, file[data + 12]);
                    break;
                case "acTL":
                    apng.declaredFrames = int32(file, data);
                    break;
                case "fcTL": {
                    assertEquals("sequence number of fcTL", expectedSequence++, int32(file, data));
                    current = new Frame();
                    current.width = int32(file, data + 4);
                    current.height = int32(file, data + 8);
                    current.x = int32(file, data + 12);
                    current.y = int32(file, data + 16);
                    current.delayNumerator = int16(file, data + 20);
                    current.delayDenominator = int16(file, data + 22);
                    current.dispose = file[data + 24];
                    current.blend = file[data + 25];
                    apng.frames.add(current);
                    break;
                }
                case "IDAT":
                    if (current == null) { // a PNG that is not animated
                        current = new Frame();
                        current.width = apng.width;
                        current.height = apng.height;
                        apng.frames.add(current);
                    }
                    current.compressed.write(file, data, length);
                    break;
                case "fdAT":
                    assertEquals("sequence number of fdAT", expectedSequence++, int32(file, data));
                    assertNotNull("an fcTL before fdAT", current);
                    current.compressed.write(file, data + 4, length - 4);
                    break;
                case "IEND":
                    ended = true;
                    break;
                default:
                    break;
            }
            pos += 12 + length;
        }
        assertTrue("IEND chunk", ended);
        for (Frame frame : apng.frames) frame.rgba = unfilter(inflate(frame.compressed.toByteArray(), (1 + frame.width * 4) * frame.height), frame.width, frame.height);
        return apng;
    }

    private static byte[] inflate(byte[] compressed, int size) throws DataFormatException {
        Inflater inflater = new Inflater();
        inflater.setInput(compressed);
        byte[] raw = new byte[size];
        int total = 0;
        while (total < size && !inflater.finished()) {
            int n = inflater.inflate(raw, total, size - total);
            if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break;
            total += n;
        }
        assertEquals("inflated bytes of a frame", size, total);
        inflater.end();
        return raw;
    }

    /** Undoes the scanline filters 0 (none), 1 (sub), 2 (up), 3 (average), 4 (Paeth). */
    private static byte[] unfilter(byte[] raw, int width, int height) {
        int stride = width * 4;
        byte[] out = new byte[stride * height];
        for (int y = 0; y < height; y++) {
            int filter = raw[y * (stride + 1)];
            int in = y * (stride + 1) + 1;
            for (int i = 0; i < stride; i++) {
                int x = raw[in + i] & 0xff;
                int a = i >= 4 ? out[y * stride + i - 4] & 0xff : 0;
                int b = y > 0 ? out[(y - 1) * stride + i] & 0xff : 0;
                int c = y > 0 && i >= 4 ? out[(y - 1) * stride + i - 4] & 0xff : 0;
                int value;
                switch (filter) {
                    case 0: value = x; break;
                    case 1: value = x + a; break;
                    case 2: value = x + b; break;
                    case 3: value = x + ((a + b) >> 1); break;
                    case 4: value = x + paeth(a, b, c); break;
                    default: throw new AssertionError("scanline filter " + filter);
                }
                out[y * stride + i] = (byte)value;
            }
        }
        return out;
    }

    private static int paeth(int a, int b, int c) {
        int p = a + b - c, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c);
        return pa <= pb && pa <= pc ? a : (pb <= pc ? b : c);
    }

    // ------------------------------------------------------------------ compositor

    /** The picture shown after each frame (RGBA, width * height * 4 bytes). */
    static List<byte[]> compose(Apng apng) {
        int w = apng.width, h = apng.height;
        byte[] canvas = new byte[w * h * 4];
        byte[] beforePrevious = null;
        Frame previous = null;
        List<byte[]> shown = new ArrayList<>();
        for (int index = 0; index < apng.frames.size(); index++) {
            Frame frame = apng.frames.get(index);
            if (previous != null) {
                if (previous.dispose == BACKGROUND) clear(canvas, w, previous);
                else if (previous.dispose == PREVIOUS) canvas = beforePrevious.clone();
            }
            // PREVIOUS on the first frame is treated as BACKGROUND (APNG specification); it is not used by the encoder
            beforePrevious = frame.dispose == PREVIOUS ? canvas.clone() : null;
            if (index == 0) assertTrue("the first frame covers the picture: " + frame, frame.x == 0 && frame.y == 0 && frame.width == w && frame.height == h);
            assertTrue("frame " + index + " " + frame + " is inside the " + w + "x" + h + " picture", frame.x >= 0 && frame.y >= 0 && frame.x + frame.width <= w && frame.y + frame.height <= h);
            for (int fy = 0; fy < frame.height; fy++) {
                for (int fx = 0; fx < frame.width; fx++) {
                    int s = (fy * frame.width + fx) * 4, d = ((frame.y + fy) * w + frame.x + fx) * 4;
                    if (frame.blend == SOURCE) {
                        System.arraycopy(frame.rgba, s, canvas, d, 4);
                    } else {
                        over(frame.rgba, s, canvas, d);
                    }
                }
            }
            if (index == 0 && frame.dispose == PREVIOUS) frame.dispose = BACKGROUND;
            shown.add(canvas.clone());
            previous = frame;
        }
        return shown;
    }

    private static void clear(byte[] canvas, int width, Frame frame) {
        for (int fy = 0; fy < frame.height; fy++)
            for (int fx = 0; fx < frame.width; fx++)
                Arrays.fill(canvas, ((frame.y + fy) * width + frame.x + fx) * 4, ((frame.y + fy) * width + frame.x + fx) * 4 + 4, (byte)0);
    }

    private static void over(byte[] src, int s, byte[] dst, int d) {
        int as = src[s + 3] & 0xff, ad = dst[d + 3] & 0xff;
        if (as == 255 || (as != 0 && ad == 0)) {
            System.arraycopy(src, s, dst, d, 4);
            return;
        }
        if (as == 0) return;
        double a = as + ad * (255 - as) / 255.0;
        for (int k = 0; k < 3; k++) {
            double cs = src[s + k] & 0xff, cd = dst[d + k] & 0xff;
            dst[d + k] = (byte)(int)Math.round((cs * as + cd * ad * (255 - as) / 255.0) / a);
        }
        dst[d + 3] = (byte)(int)Math.round(a);
    }

    /** Pixels that differ: not both alpha 0, and not all four bytes equal. */
    static int differing(byte[] expected, byte[] shown) {
        assertEquals("size of the pictures", expected.length, shown.length);
        int count = 0;
        for (int i = 0; i < expected.length; i += 4) {
            boolean bothTransparent = expected[i + 3] == 0 && shown[i + 3] == 0;
            boolean same = expected[i] == shown[i] && expected[i + 1] == shown[i + 1] && expected[i + 2] == shown[i + 2] && expected[i + 3] == shown[i + 3];
            if (!bothTransparent && !same) count++;
        }
        return count;
    }

    // ------------------------------------------------------------------ pictures

    static byte[] picture(int w, int h) {
        return new byte[w * h * 4];
    }

    static void set(byte[] picture, int w, int x, int y, int r, int g, int b, int a) {
        int i = (y * w + x) * 4;
        picture[i] = (byte)r;
        picture[i + 1] = (byte)g;
        picture[i + 2] = (byte)b;
        picture[i + 3] = (byte)a;
    }

    static void rect(byte[] picture, int w, int x, int y, int rw, int rh, int r, int g, int b, int a) {
        for (int yy = y; yy < y + rh; yy++)
            for (int xx = x; xx < x + rw; xx++) set(picture, w, xx, yy, a == 0 ? 0 : r, a == 0 ? 0 : g, a == 0 ? 0 : b, a);
    }

    // ------------------------------------------------------------------ APNG written by hand (compositor checks)

    private static void chunk(ByteArrayOutputStream out, String type, byte[] data) throws IOException {
        DataOutputStream d = new DataOutputStream(out);
        d.writeInt(data.length);
        byte[] typeBytes = type.getBytes("ISO-8859-1");
        d.write(typeBytes);
        d.write(data);
        CRC32 crc = new CRC32();
        crc.update(typeBytes);
        crc.update(data);
        d.writeInt((int)crc.getValue());
    }

    private static byte[] ints(int... values) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(b);
        for (int v : values) d.writeInt(v);
        return b.toByteArray();
    }

    /** The scanlines of a region with a filter per row: row y uses filter y % 5 (so that every filter is used and undone). */
    private static byte[] filteredRows(byte[] rgba, int w, int h) throws IOException {
        int stride = w * 4;
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        for (int y = 0; y < h; y++) {
            int filter = y % 5;
            raw.write(filter);
            for (int i = 0; i < stride; i++) {
                int x = rgba[y * stride + i] & 0xff;
                int a = i >= 4 ? rgba[y * stride + i - 4] & 0xff : 0;
                int b = y > 0 ? rgba[(y - 1) * stride + i] & 0xff : 0;
                int c = y > 0 && i >= 4 ? rgba[(y - 1) * stride + i - 4] & 0xff : 0;
                int predictor = filter == 0 ? 0 : filter == 1 ? a : filter == 2 ? b : filter == 3 ? (a + b) >> 1 : paeth(a, b, c);
                raw.write(x - predictor);
            }
        }
        Deflater deflater = new Deflater();
        deflater.setInput(raw.toByteArray());
        deflater.finish();
        byte[] buffer = new byte[raw.size() + 64];
        int n = deflater.deflate(buffer);
        deflater.end();
        return Arrays.copyOf(buffer, n);
    }

    static final class HandFrame {
        final int x, y, w, h, dispose, blend;
        final byte[] rgba;

        HandFrame(int x, int y, int w, int h, int dispose, int blend, byte[] rgba) {
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.dispose = dispose;
            this.blend = blend;
            this.rgba = rgba;
        }
    }

    private static byte[] handMade(int w, int h, HandFrame... frames) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.write(new byte[]{(byte)0x89, 'P', 'N', 'G', 13, 10, 26, 10});
        ByteArrayOutputStream ihdr = new ByteArrayOutputStream();
        ihdr.write(ints(w, h));
        ihdr.write(new byte[]{8, 6, 0, 0, 0});
        chunk(out, "IHDR", ihdr.toByteArray());
        chunk(out, "acTL", ints(frames.length, 0));
        int sequence = 0;
        for (int i = 0; i < frames.length; i++) {
            HandFrame f = frames[i];
            ByteArrayOutputStream fctl = new ByteArrayOutputStream();
            fctl.write(ints(sequence++, f.w, f.h, f.x, f.y));
            fctl.write(new byte[]{0, 1, 0, 10, (byte)f.dispose, (byte)f.blend});
            chunk(out, "fcTL", fctl.toByteArray());
            byte[] data = filteredRows(f.rgba, f.w, f.h);
            if (i == 0) {
                chunk(out, "IDAT", data);
            } else {
                ByteArrayOutputStream fdat = new ByteArrayOutputStream();
                fdat.write(ints(sequence++));
                fdat.write(data);
                chunk(out, "fdAT", fdat.toByteArray());
            }
        }
        chunk(out, "IEND", new byte[0]);
        return out.toByteArray();
    }

    private static void assertPicture(String what, byte[] expected, byte[] shown, int w) {
        for (int i = 0; i < expected.length; i += 4) {
            for (int k = 0; k < 4; k++) {
                if (expected[i + k] != shown[i + k]) {
                    int pixel = i / 4;
                    fail(what + ": pixel (" + pixel % w + "," + pixel / w + ") expected " + Arrays.toString(Arrays.copyOfRange(expected, i, i + 4)) + " but was " + Arrays.toString(Arrays.copyOfRange(shown, i, i + 4)));
                }
            }
        }
    }

    // ------------------------------------------------------------------ compositor checks 1 to 4

    /** 1. background, then source. */
    static void checkBackgroundThenSource() throws Exception {
        int w = 4, h = 4;
        byte[] red = picture(w, h);
        rect(red, w, 0, 0, 4, 4, 255, 0, 0, 255);
        byte[] green = picture(2, 2);
        rect(green, 2, 0, 0, 2, 2, 0, 255, 0, 255);
        byte[] blue = picture(2, 2);
        rect(blue, 2, 0, 0, 2, 2, 0, 0, 255, 128);
        List<byte[]> shown = compose(decode(handMade(w, h,
                new HandFrame(0, 0, 4, 4, NONE, SOURCE, red),
                new HandFrame(0, 0, 2, 2, BACKGROUND, SOURCE, green),
                new HandFrame(2, 2, 2, 2, NONE, SOURCE, blue))));
        assertEquals("pictures shown by the hand-made APNG 1", 3, shown.size());
        byte[] want0 = red.clone();
        byte[] want1 = red.clone();
        rect(want1, w, 0, 0, 2, 2, 0, 255, 0, 255);
        byte[] want2 = red.clone(); // the region of frame 1 is cleared, then frame 2 replaces the bottom right quarter
        rect(want2, w, 0, 0, 2, 2, 0, 0, 0, 0);
        rect(want2, w, 2, 2, 2, 2, 0, 0, 255, 128);
        assertPicture("APNG 1 (background then source), picture 0", want0, shown.get(0), w);
        assertPicture("APNG 1 (background then source), picture 1", want1, shown.get(1), w);
        assertPicture("APNG 1 (background then source), picture 2", want2, shown.get(2), w);
    }

    /** 2. none, then over: translucent under opaque, transparent under translucent, translucent under translucent (worked out by hand). */
    static void checkNoneThenOver() throws Exception {
        int w = 4, h = 4;
        byte[] first = picture(w, h);
        set(first, w, 0, 0, 255, 0, 0, 128);
        set(first, w, 0, 1, 255, 0, 0, 128);
        byte[] over = picture(2, 2);
        set(over, 2, 0, 0, 0, 0, 255, 255); // opaque over translucent: the opaque pixel
        set(over, 2, 1, 0, 0, 255, 0, 128); // translucent over transparent: the translucent pixel
        set(over, 2, 0, 1, 0, 0, 255, 128); // translucent over translucent: a = 128 + 128 * 127 / 255 = 191.75 -> 192; red = 255 * 128 * 127 / 255 / 191.75 = 84.78 -> 85; blue = 255 * 128 / 191.75 = 170.2 -> 170
        set(over, 2, 1, 1, 0, 0, 0, 0); // transparent over transparent: stays
        List<byte[]> shown = compose(decode(handMade(w, h,
                new HandFrame(0, 0, 4, 4, NONE, SOURCE, first),
                new HandFrame(0, 0, 2, 2, NONE, OVER, over))));
        byte[] want = first.clone();
        set(want, w, 0, 0, 0, 0, 255, 255);
        set(want, w, 1, 0, 0, 255, 0, 128);
        set(want, w, 0, 1, 85, 0, 170, 192);
        assertEquals("pictures shown by the hand-made APNG 2", 2, shown.size());
        assertPicture("APNG 2 (none then over), picture 0", first, shown.get(0), w);
        assertPicture("APNG 2 (none then over), picture 1", want, shown.get(1), w);
    }

    /** 3. a partial region with dispose previous. */
    static void checkPartialRegionAndPrevious() throws Exception {
        int w = 4, h = 4;
        byte[] white = picture(w, h);
        rect(white, w, 0, 0, 4, 4, 255, 255, 255, 255);
        byte[] black = picture(2, 2);
        rect(black, 2, 0, 0, 2, 2, 0, 0, 0, 255);
        byte[] red = picture(1, 1);
        set(red, 1, 0, 0, 255, 0, 0, 255);
        List<byte[]> shown = compose(decode(handMade(w, h,
                new HandFrame(0, 0, 4, 4, NONE, SOURCE, white),
                new HandFrame(1, 1, 2, 2, PREVIOUS, SOURCE, black),
                new HandFrame(0, 0, 1, 1, NONE, SOURCE, red))));
        byte[] want1 = white.clone();
        rect(want1, w, 1, 1, 2, 2, 0, 0, 0, 255);
        byte[] want2 = white.clone(); // frame 1 is disposed to what was there before it: white again
        set(want2, w, 0, 0, 255, 0, 0, 255);
        assertEquals("pictures shown by the hand-made APNG 3", 3, shown.size());
        assertPicture("APNG 3 (partial region and previous), picture 0", white, shown.get(0), w);
        assertPicture("APNG 3 (partial region and previous), picture 1", want1, shown.get(1), w);
        assertPicture("APNG 3 (partial region and previous), picture 2", want2, shown.get(2), w);
    }

    /** 4. a PNG written by PngEncoder (filter 4 on every line), random RGBA, decoded here and by ImageIO. */
    static void checkDecoderAgainstImageIo() throws Exception {
        GdxNativesLoader.load();
        int w = 33, h = 17;
        byte[] random = new byte[w * h * 4];
        new Random(18).nextBytes(random);
        ByteBuffer pixels = ByteBuffer.allocateDirect(random.length);
        pixels.put(random);
        pixels.position(0);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PngEncoder encoder = new PngEncoder();
        encoder.start(operation(), out, w, h, 6, false);
        encoder.writeImage(pixels);
        encoder.end();
        byte[] file = out.toByteArray();
        Apng apng = decode(file);
        assertEquals("frames of the PNG", 1, apng.frames.size());
        byte[] ours = apng.frames.get(0).rgba;
        assertTrue("the decoder returns the pixels that were written", Arrays.equals(random, ours));
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(file));
        assertNotNull("ImageIO reads the PNG", image);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int argb = image.getRGB(x, y), i = (y * w + x) * 4;
                int theirs = (ours[i + 3] & 0xff) << 24 | (ours[i] & 0xff) << 16 | (ours[i + 1] & 0xff) << 8 | (ours[i + 2] & 0xff);
                if (argb != theirs) fail("pixel (" + x + "," + y + "): ImageIO " + Integer.toHexString(argb) + " but the decoder " + Integer.toHexString(theirs));
            }
        }
    }

    private static String compositorProblem;
    private static boolean compositorChecked;

    /** The compositor checks, run once; a scene is measured only when they pass. */
    private static synchronized void requireCompositor() {
        if (!compositorChecked) {
            compositorChecked = true;
            try {
                checkBackgroundThenSource();
                checkNoneThenOver();
                checkPartialRegionAndPrevious();
                checkDecoderAgainstImageIo();
            } catch (Throwable t) {
                compositorProblem = t.toString();
            }
        }
        if (compositorProblem != null) fail("the APNG decoder and compositor of this test failed their own checks, so the encoder is not measured: " + compositorProblem);
    }

    @Test(timeout = 60000)
    public void compositorBackgroundThenSource() throws Exception {
        checkBackgroundThenSource();
    }

    @Test(timeout = 60000)
    public void compositorNoneThenOver() throws Exception {
        checkNoneThenOver();
    }

    @Test(timeout = 60000)
    public void compositorPartialRegionAndPrevious() throws Exception {
        checkPartialRegionAndPrevious();
    }

    @Test(timeout = 60000)
    public void decoderReadsAPngWrittenByPngEncoderLikeImageIo() throws Exception {
        checkDecoderAgainstImageIo();
    }

    // ------------------------------------------------------------------ the encoder under test

    private static ImageExportOperation operation() throws Exception {
        ImageExportOperation op = TestFixtures.allocate(ImageExportOperation.class);
        Field lock = ImageExportOperation.class.getDeclaredField("progressLock");
        lock.setAccessible(true);
        lock.set(op, new Object());
        return op;
    }

    /** The file ApngSequenceEncoder writes for these frames (all width x height, RGBA bytes), through begin, writeFrame, finish. */
    private static byte[] encode(int width, int height, List<byte[]> frames) throws Exception {
        GdxNativesLoader.load();
        Headless.editor();
        ExportApng settings = new ExportApng();
        settings.compression = 6;
        settings.repeat = 0;
        settings.fps = 10;
        ApngSequenceEncoder encoder = new ApngSequenceEncoder();
        encoder.exportImage = settings;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageExportOperation operation = operation();
        Field exportImage = ImageExportOperation.class.getDeclaredField("exportImage");
        exportImage.setAccessible(true);
        exportImage.set(operation, settings);
        encoder.begin(operation, out, width, height, frames.size());
        try {
            for (int f = 0; f < frames.size(); f++) {
                Pixmap pixmap = new Pixmap(width, height, Pixmap.Format.RGBA8888);
                try {
                    ByteBuffer pixels = pixmap.getPixels();
                    pixels.position(0);
                    pixels.put(frames.get(f));
                    pixels.position(0);
                    encoder.writeFrame(pixmap, null, f, frames.size() - 1);
                } finally {
                    pixmap.dispose();
                }
            }
            encoder.finish();
        } finally {
            encoder.close();
        }
        return out.toByteArray();
    }

    /** Writes the scene, reads it back, prints the APNG-CHECK line and fails when a picture shown differs from the frame that went in. */
    private static void measure(String scene, int width, int height, List<byte[]> frames) throws Exception {
        requireCompositor();
        byte[] file = encode(width, height, frames);
        Apng apng = decode(file);
        assertEquals("frames in the file of " + scene + " (acTL says " + apng.declaredFrames + ")", frames.size(), apng.frames.size());
        List<byte[]> shown = compose(apng);
        int total = 0;
        StringBuilder perFrame = new StringBuilder();
        for (int f = 0; f < frames.size(); f++) {
            int d = differing(frames.get(f), shown.get(f));
            total += d;
            perFrame.append(" frame ").append(f).append(' ').append(apng.frames.get(f)).append(" diff ").append(d).append(';');
        }
        System.out.println("APNG-CHECK " + scene + " diff=" + total + " size=" + file.length);
        System.out.println("APNG-CHECK-detail " + scene + perFrame);
        assertEquals(scene + ": pixels that differ between the pictures shown and the frames that went in, over all frames (" + perFrame.toString().trim() + ")", 0, total);
    }

    // ------------------------------------------------------------------ scenes

    private static final int W = 48, H = 36;

    /** A translucent sprite with an opaque core, its top left corner at (x, y). */
    private static byte[] sprite(int x, int y) {
        byte[] p = picture(W, H);
        rect(p, W, x, y, 20, 16, 220, 40, 40, 128);
        rect(p, W, x + 6, y + 4, 8, 8, 30, 200, 30, 255);
        return p;
    }

    /** S1: a translucent sprite A, the same frame A, then the sprite moved (B): the scene of the finding. */
    @Test(timeout = 60000)
    public void s1TranslucentSpriteRepeatedThenMoved() throws Exception {
        measure("S1", W, H, Arrays.asList(sprite(10, 8), sprite(10, 8), sprite(16, 12)));
    }

    /** S2: an opaque background with a small square that changes place: every frame after the first holds only changes. */
    @Test(timeout = 60000)
    public void s2OpaqueBackgroundWithASmallChange() throws Exception {
        List<byte[]> frames = new ArrayList<>();
        for (int f = 0; f < 4; f++) {
            byte[] p = picture(W, H);
            for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) set(p, W, x, y, x * 5, y * 7, 128, 255);
            rect(p, W, 4 + 8 * f, 10, 4, 4, 255, 255, 255, 255);
            frames.add(p);
        }
        measure("S2", W, H, frames);
    }

    /** S3: opaque black (0,0,0,255) appears over a transparent area in a frame that covers the one before it; RGB alone cannot tell it from (0,0,0,0). */
    @Test(timeout = 60000)
    public void s3OpaqueBlackOverTransparency() throws Exception {
        byte[] first = picture(W, H);
        rect(first, W, 2, 2, 4, 4, 255, 0, 0, 255);
        byte[] second = picture(W, H);
        rect(second, W, 2, 2, 20, 12, 0, 0, 0, 255); // 240 pixels, covers the red square
        measure("S3", W, H, Arrays.asList(first, second));
    }

    /** S4: a frame that holds only changes (it covers the one before), then a frame that does not cover it: the earlier pictures must not stay. */
    @Test(timeout = 60000)
    public void s4ChangesOnlyFrameThenAFrameThatDoesNotCoverIt() throws Exception {
        byte[] first = picture(W, H);
        rect(first, W, 0, 0, W, H, 40, 160, 60, 255);
        rect(first, W, 4, 4, 10, 10, 20, 40, 200, 255);
        byte[] second = picture(W, H);
        rect(second, W, 0, 0, W, H, 40, 160, 60, 255);
        rect(second, W, 30, 20, 10, 10, 20, 40, 200, 255);
        byte[] third = picture(W, H);
        rect(third, W, 20, 10, 12, 12, 250, 200, 30, 128);
        measure("S4", W, H, Arrays.asList(first, second, third));
    }

    /** S5: a translucent sprite, then a different one, the last three frames the same. */
    @Test(timeout = 60000)
    public void s5ThreeEqualFramesAtTheEnd() throws Exception {
        byte[] a = sprite(4, 4);
        byte[] b = sprite(20, 14);
        measure("S5", W, H, Arrays.asList(a, b, b.clone(), b.clone()));
    }

    /** S7: a 4x4 picture (16 pixels, fewer than the 32 that make a run) with translucent pixels, then the same frame. */
    @Test(timeout = 60000)
    public void s7TinyTranslucentFrameRepeated() throws Exception {
        byte[] a = picture(4, 4);
        rect(a, 4, 1, 1, 2, 2, 100, 150, 200, 128);
        set(a, 4, 0, 3, 10, 20, 30, 64);
        measure("S7", 4, 4, Arrays.asList(a, a.clone()));
    }

    /** S6: 20 scenes from fixed seeds: 40x30, rectangles with alpha 0, 128 or 255, and frames that repeat the one before or build on it. */
    @Test(timeout = 300000)
    public void s6RandomScenes() throws Exception {
        requireCompositor();
        int w = 40, h = 30;
        int[] alphas = {0, 128, 255};
        List<String> failures = new ArrayList<>();
        for (int seed = 1; seed <= 20; seed++) {
            Random random = new Random(seed * 7919L + 13);
            int count = 4 + random.nextInt(4);
            List<byte[]> frames = new ArrayList<>();
            for (int f = 0; f < count; f++) {
                byte[] p;
                double mode = random.nextDouble();
                if (f > 0 && mode < 0.3) {
                    p = frames.get(f - 1).clone(); // the same frame again
                } else {
                    boolean build = f > 0 && mode < 0.6;
                    p = build ? frames.get(f - 1).clone() : picture(w, h);
                    int rects = 1 + random.nextInt(3);
                    for (int r = 0; r < rects; r++) {
                        int rw = 3 + random.nextInt(18), rh = 3 + random.nextInt(14);
                        rect(p, w, random.nextInt(w - rw + 1), random.nextInt(h - rh + 1), rw, rh, random.nextInt(256), random.nextInt(256), random.nextInt(256), alphas[random.nextInt(3)]);
                    }
                }
                frames.add(p);
            }
            String scene = String.format("S6-%02d", seed);
            try {
                measure(scene, w, h, frames);
            } catch (AssertionError e) {
                failures.add(scene + " (" + e.getMessage() + ")");
            }
        }
        assertEquals("random scenes with pictures that differ: " + failures, 0, failures.size());
    }
}
