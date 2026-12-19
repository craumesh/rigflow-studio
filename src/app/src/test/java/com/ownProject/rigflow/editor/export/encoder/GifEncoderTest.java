package com.ownProject.rigflow.editor.export.encoder;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.utils.GdxNativesLoader;
import com.ownProject.rigflow.editor.export.ExportGif;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import com.ownProject.rigflow.test.Headless;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.PrintWriter;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Scanner;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * GIF export through the real encoder (GifSequenceEncoder, GifEncoder, GifWriter) on synthetic animations, decoded
 * again with ImageIO (frames composed with their disposal methods) and compared with the frames that went in: mean
 * color error of opaque pixels, transparency mismatches and file size. Two baselines:
 * <ul>
 * <li>resources/gif-baseline.txt, measured with the earlier native color quantizer (libimagequant, 32-bit only, no
 * longer in the build, so it cannot be measured again): the encoder must stay close to it.</li>
 * <li>resources/gif-current.txt, this encoder's own results (it is deterministic): any change of its output shows up.
 * After a deliberate change of the encoder, run this test with RIGFLOW_CAPTURE_GIF set to that file to record it
 * again (the test is then skipped, not compared).</li>
 * </ul>
 */
public class GifEncoderTest {
    static final class Result {
        double meanError;
        int transparencyMismatches;
        int bytes;
        int frames;
    }

    private static ImageExportOperation operation(ExportGif settings) throws Exception {
        ImageExportOperation op = TestFixtures.allocate(ImageExportOperation.class);
        Field lock = ImageExportOperation.class.getDeclaredField("progressLock");
        lock.setAccessible(true);
        lock.set(op, new Object());
        Field exportImage = ImageExportOperation.class.getDeclaredField("exportImage");
        exportImage.setAccessible(true);
        exportImage.set(op, settings);
        return op;
    }

    interface Painter {
        void paint(Pixmap pixmap, int frame);
    }

    private static Result encode(ExportGif settings, int width, int height, int frames, Painter painter) throws Exception {
        GdxNativesLoader.load();
        Headless.editor();
        GifSequenceEncoder encoder = new GifSequenceEncoder();
        encoder.exportImage = settings;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        List<int[]> expected = new ArrayList<>();
        encoder.begin(operation(settings), out, width, height, frames);
        for (int f = 0; f < frames; f++) {
            Pixmap pixmap = new Pixmap(width, height, Pixmap.Format.RGBA8888);
            pixmap.setBlending(Pixmap.Blending.None);
            painter.paint(pixmap, f);
            int[] rgba = new int[width * height];
            for (int y = 0; y < height; y++)
                for (int x = 0; x < width; x++) rgba[y * width + x] = pixmap.getPixel(x, y);
            expected.add(rgba);
            encoder.writeFrame(pixmap, null, 0, 0);
            pixmap.dispose();
        }
        encoder.finish();
        encoder.close();
        byte[] gif = out.toByteArray();
        List<int[]> shown = decode(gif, width, height);
        Result r = new Result();
        r.bytes = gif.length;
        r.frames = shown.size();
        assertEquals("frames", (long)frames, (long)shown.size());
        double error = 0;
        long counted = 0;
        for (int f = 0; f < frames; f++) {
            int[] want = expected.get(f), got = shown.get(f);
            for (int i = 0; i < want.length; i++) {
                int wa = want[i] & 0xff;
                int ga = got[i] >>> 24;
                boolean wantOpaque = settings.transparency ? wa >= settings.alphaThreshold : true;
                boolean gotOpaque = ga != 0;
                if (wantOpaque != gotOpaque) {
                    r.transparencyMismatches++;
                    continue;
                }
                if (!wantOpaque) continue;
                int wr = want[i] >>> 24, wg = want[i] >>> 16 & 0xff, wb = want[i] >>> 8 & 0xff;
                if (!settings.transparency && wa < 255) { // composed over the background color
                    float a = wa / 255f;
                    wr = (int)(wr * a + settings.background.r * 255 * (1 - a));
                    wg = (int)(wg * a + settings.background.g * 255 * (1 - a));
                    wb = (int)(wb * a + settings.background.b * 255 * (1 - a));
                }
                int gr = got[i] >> 16 & 0xff, gg = got[i] >> 8 & 0xff, gb = got[i] & 0xff;
                error += (Math.abs(wr - gr) + Math.abs(wg - gg) + Math.abs(wb - gb)) / 3.0;
                counted++;
            }
        }
        r.meanError = counted == 0 ? 0 : error / counted;
        return r;
    }

    /** Frames as shown by a viewer: each GIF image drawn at its offset over the previous result, honoring disposal. */
    private static List<int[]> decode(byte[] gif, int width, int height) throws Exception {
        List<int[]> frames = new ArrayList<>();
        ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(gif))) {
            reader.setInput(in, false);
            int count = reader.getNumImages(true);
            int[] canvas = new int[width * height];
            for (int i = 0; i < count; i++) {
                BufferedImage image = reader.read(i);
                IIOMetadata meta = reader.getImageMetadata(i);
                Node root = meta.getAsTree("javax_imageio_gif_image_1.0");
                int left = 0, top = 0;
                String disposal = "none";
                for (Node n = root.getFirstChild(); n != null; n = n.getNextSibling()) {
                    NamedNodeMap a = n.getAttributes();
                    if (n.getNodeName().equals("ImageDescriptor")) {
                        left = Integer.parseInt(a.getNamedItem("imageLeftPosition").getNodeValue());
                        top = Integer.parseInt(a.getNamedItem("imageTopPosition").getNodeValue());
                    } else if (n.getNodeName().equals("GraphicControlExtension")) {
                        disposal = a.getNamedItem("disposalMethod").getNodeValue();
                    }
                }
                for (int y = 0; y < image.getHeight(); y++)
                    for (int x = 0; x < image.getWidth(); x++) {
                        int argb = image.getRGB(x, y);
                        if (argb >>> 24 != 0) canvas[(top + y) * width + left + x] = argb;
                    }
                frames.add(canvas.clone());
                if (disposal.equals("restoreToBackgroundColor")) {
                    for (int y = 0; y < image.getHeight(); y++)
                        for (int x = 0; x < image.getWidth(); x++) canvas[(top + y) * width + left + x] = 0;
                }
            }
        } finally {
            reader.dispose();
        }
        return frames;
    }

    private static ExportGif settings(boolean transparency) {
        ExportGif s = new ExportGif();
        s.colors = 256;
        s.colorDither = 50;
        s.quality = 8;
        s.alphaThreshold = 128;
        s.alphaDither = 0;
        s.transparency = transparency;
        s.background = new Color(1, 1, 1, 1);
        s.repeat = 0;
        return s;
    }

    /** name -> result for the three animations. */
    static Map<String, Result> runAll() throws Exception {
        Map<String, Result> results = new java.util.LinkedHashMap<>();
        // Smooth gradients that shift every frame: many colors, quantization error matters.
        results.put("gradient", encode(settings(false), 160, 120, 6, (p, f) -> {
            for (int y = 0; y < 120; y++)
                for (int x = 0; x < 160; x++) {
                    float r = (x + f * 9) % 160 / 160f, g = y / 120f, b = (float)(0.5 + 0.5 * Math.sin((x + y + f * 7) / 23.0));
                    p.drawPixel(x, y, Color.rgba8888(r, g, b, 1));
                }
        }));
        // Shapes moving over a transparent background, with half transparent edges.
        results.put("sprite", encode(settings(true), 120, 90, 8, (p, f) -> {
            p.setColor(0, 0, 0, 0);
            p.fill();
            p.setColor(0.9f, 0.3f, 0.2f, 1);
            p.fillCircle(20 + f * 10, 45, 18);
            p.setColor(0.2f, 0.5f, 0.9f, 0.6f);
            p.fillRectangle(70 - f * 5, 10, 30, 30);
            p.setColor(0.3f, 0.8f, 0.3f, 1);
            p.fillTriangle(60, 85, 100, 85, 80 + f * 2, 55);
        }));
        // A busy still background with one small moving square: later frames can reuse most of the previous one.
        int[] noise = new int[200 * 150];
        Random random = new Random(3);
        for (int i = 0; i < noise.length; i++) noise[i] = Color.rgba8888(0.3f + random.nextFloat() * 0.2f, 0.4f + random.nextFloat() * 0.2f, 0.5f + random.nextFloat() * 0.3f, 1);
        results.put("still-background", encode(settings(false), 200, 150, 10, (p, f) -> {
            for (int y = 0; y < 150; y++)
                for (int x = 0; x < 200; x++) p.drawPixel(x, y, noise[y * 200 + x]);
            p.setColor(1, 0.9f, 0.1f, 1);
            p.fillRectangle(10 + f * 15, 60, 24, 24);
        }));
        return results;
    }

    /**
     * A slow fade (about one level per frame): pixels that change a little every frame must not stay transparent
     * (showing an older frame) for good. They used to whenever the previous frame was at least as close as the palette
     * color, so the picture stuck at the first frame.
     */
    @Test
    public void slowFadeDoesNotStick() throws Exception {
        int w = 160, h = 120, frames = 40;
        int[] image = new int[w * h];
        Random random = new Random(11);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++)
                image[y * w + x] = Color.rgba8888((x * 3 + random.nextInt(20)) % 256 / 255f, (y * 2 + random.nextInt(20)) % 256 / 255f,
                        (x + y + random.nextInt(20)) % 256 / 255f, 1);
        for (float dither : new float[]{0, 50}) {
            ExportGif s = settings(false);
            s.colorDither = dither;
            Result r = encode(s, w, h, frames, (p, f) -> {
                float t = f / 60f;
                for (int i = 0; i < image.length; i++) {
                    int c = image[i];
                    float cr = (c >>> 24) / 255f, cg = (c >>> 16 & 0xff) / 255f, cb = (c >>> 8 & 0xff) / 255f;
                    p.drawPixel(i % w, i / w, Color.rgba8888(cr + (0.5f - cr) * t, cg + (0.5f - cg) * t, cb + (0.5f - cb) * t, 1));
                }
            });
            System.out.println(String.format("  slow fade, dither %.0f: error %.2f, %d bytes", dither, r.meanError, r.bytes));
            assertTrue("slow fade error " + r.meanError, r.meanError < 10);
        }
    }

    /** The synthetic animations encoded once for both comparisons (the encoder is deterministic). */
    private static Map<String, Result> results;

    private static synchronized Map<String, Result> results() throws Exception {
        if (results == null) results = runAll();
        return results;
    }

    private static Map<String, double[]> readBaseline(String resource) throws Exception {
        Map<String, double[]> baseline = new HashMap<>();
        InputStream in = GifEncoderTest.class.getResourceAsStream(resource);
        assertNotNull("baseline present: " + resource, in);
        try (Scanner s = new Scanner(in, StandardCharsets.UTF_8.name())) {
            s.useLocale(java.util.Locale.ROOT);
            while (s.hasNext()) baseline.put(s.next(), new double[]{s.nextDouble(), s.nextDouble(), s.nextDouble()});
        }
        return baseline;
    }

    /**
     * The encoder's results are those recorded in gif-current.txt: color error to two decimals, the same transparency
     * mismatches and the same size to the byte (the allowance against the original quantizer below
     * lets small losses of quality through).
     */
    @Test
    public void encodesExactlyAsRecorded() throws Exception {
        Map<String, Result> results = results();
        String capture = System.getenv("RIGFLOW_CAPTURE_GIF");
        if (capture != null && !capture.isEmpty()) {
            try (PrintWriter out = new PrintWriter(new File(capture), "UTF-8")) {
                for (Map.Entry<String, Result> e : results.entrySet())
                    out.println(e.getKey() + " " + e.getValue().meanError + " " + e.getValue().transparencyMismatches + " " + e.getValue().bytes);
            }
            throw new com.ownProject.rigflow.test.TestRunner.SkipException("captured " + capture + ", not compared");
        }
        Map<String, double[]> recorded = readBaseline("/gif-current.txt");
        assertEquals("recorded scenes", new java.util.TreeSet<>(recorded.keySet()).toString(), new java.util.TreeSet<>(results.keySet()).toString());
        for (Map.Entry<String, Result> e : results.entrySet()) {
            Result r = e.getValue();
            double[] b = recorded.get(e.getKey());
            assertTrue(e.getKey() + " color error " + r.meanError + " vs recorded " + b[0], Math.abs(r.meanError - b[0]) < 0.005);
            assertEquals(e.getKey() + " transparency mismatches", (long)b[1], (long)r.transparencyMismatches);
            assertEquals(e.getKey() + " size in bytes", (long)b[2], (long)r.bytes);
        }
    }

    @Test
    public void encodesCloseToTheOriginalQuantizer() throws Exception {
        Map<String, Result> results = results();
        Map<String, double[]> baseline = readBaseline("/gif-baseline.txt");
        for (Map.Entry<String, Result> e : results.entrySet()) {
            Result r = e.getValue();
            double[] b = baseline.get(e.getKey());
            System.out.println(String.format("  %-17s error %.2f (original %.2f), transparency mismatches %d (%d), %d bytes (%d)",
                    e.getKey(), r.meanError, b[0], r.transparencyMismatches, (int)b[1], r.bytes, (int)b[2]));
            assertTrue(e.getKey() + " color error " + r.meanError + " vs original " + b[0], r.meanError <= b[0] * 1.25 + 0.5);
            assertTrue(e.getKey() + " transparency mismatches " + r.transparencyMismatches + " vs original " + b[1], r.transparencyMismatches <= b[1] + 10);
            assertTrue(e.getKey() + " size " + r.bytes + " vs original " + b[2], r.bytes <= b[2] * 1.3 + 500);
        }
    }
}
