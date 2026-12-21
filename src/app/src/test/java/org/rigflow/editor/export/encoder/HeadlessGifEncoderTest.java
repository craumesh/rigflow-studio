package org.rigflow.editor.export.encoder;

import org.rigflow.test.Test;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.rigflow.test.Assert.*;

/**
 * Reads GIFs written by {@link HeadlessGifEncoder} back with the JDK's GIF reader, composites the frames the way a viewer does
 * (frame region over the canvas, transparent index leaves the canvas, "restore to background" clears the region for the next
 * frame) and compares every shown picture with the frame that went in. The scenes use few colors, so quantization is exact.
 */
public class HeadlessGifEncoderTest {
    private static final int W = 48, H = 32;
    private static final int BG = 0xFF102040, RED = 0xFFE03030, GREEN = 0xFF30C060, WHITE = 0xFFFFFFFF;

    private record Decoded(List<int[]> shown, List<int[]> regions, List<Integer> delaysCs, byte[] bytes) {
    }

    private static int[] scene(int squareX, int squareColor) {
        int[] px = new int[W * H];
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int c = BG;
                if (x >= squareX && x < squareX + 8 && y >= 10 && y < 18) c = squareColor;
                if (y == H - 1) c = WHITE; // static detail that never changes
                px[y * W + x] = c;
            }
        }
        return px;
    }

    private static String attr(Node n, String name) {
        NamedNodeMap m = n.getAttributes();
        Node a = m != null ? m.getNamedItem(name) : null;
        return a != null ? a.getNodeValue() : null;
    }

    private static Node child(Node root, String name) {
        for (Node c = root.getFirstChild(); c != null; c = c.getNextSibling()) {
            if (name.equals(c.getNodeName())) return c;
        }
        return null;
    }

    private static Decoded decode(byte[] gif) throws Exception {
        ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(gif))) {
            reader.setInput(in, false);
            int count = reader.getNumImages(true);
            int[] canvas = new int[W * H];
            List<int[]> shown = new ArrayList<>(), regions = new ArrayList<>();
            List<Integer> delays = new ArrayList<>();
            int[] clearRegion = null;
            for (int i = 0; i < count; i++) {
                if (clearRegion != null) {
                    for (int y = clearRegion[1]; y < clearRegion[1] + clearRegion[3]; y++) {
                        for (int x = clearRegion[0]; x < clearRegion[0] + clearRegion[2]; x++) canvas[y * W + x] = 0;
                    }
                    clearRegion = null;
                }
                IIOMetadata md = reader.getImageMetadata(i);
                Node root = md.getAsTree("javax_imageio_gif_image_1.0");
                Node desc = child(root, "ImageDescriptor");
                Node gce = child(root, "GraphicControlExtension");
                int fx = Integer.parseInt(attr(desc, "imageLeftPosition"));
                int fy = Integer.parseInt(attr(desc, "imageTopPosition"));
                int fw = Integer.parseInt(attr(desc, "imageWidth"));
                int fh = Integer.parseInt(attr(desc, "imageHeight"));
                regions.add(new int[] { fx, fy, fw, fh });
                delays.add(Integer.parseInt(attr(gce, "delayTime")));
                BufferedImage img = reader.read(i);
                for (int y = 0; y < fh; y++) {
                    for (int x = 0; x < fw; x++) {
                        int c = img.getRGB(x, y);
                        if ((c >>> 24) != 0) canvas[(fy + y) * W + fx + x] = c | 0xFF000000;
                    }
                }
                shown.add(canvas.clone());
                if ("restoreToBackgroundColor".equals(attr(gce, "disposalMethod"))) {
                    clearRegion = new int[] { fx, fy, fw, fh };
                }
            }
            return new Decoded(shown, regions, delays, gif);
        } finally {
            reader.dispose();
        }
    }

    @Test
    public void opaqueFramesReuseThePreviousPictureAndStayExact() throws Exception {
        List<HeadlessGifEncoder.Frame> frames = List.of(
                new HeadlessGifEncoder.Frame(scene(4, RED), 40),
                new HeadlessGifEncoder.Frame(scene(10, RED), 40),
                new HeadlessGifEncoder.Frame(scene(10, RED), 40),
                new HeadlessGifEncoder.Frame(scene(20, GREEN), 40));
        byte[] gif = HeadlessGifEncoder.encode(W, H, frames,
                new HeadlessGifEncoder.Options(256, 0.0f, 3, 0, false, 128, 3));
        Decoded d = decode(gif);
        assertEquals("frame count", 4, d.shown().size());
        for (int i = 0; i < frames.size(); i++) {
            int[] want = frames.get(i).argb();
            int[] got = d.shown().get(i);
            int diff = 0;
            for (int p = 0; p < want.length; p++) if (want[p] != got[p]) diff++;
            assertEquals("pixels that differ in shown frame " + i, 0, diff);
        }
        int[] first = d.regions().get(0);
        assertTrue("first frame covers the picture", first[2] == W && first[3] == H);
        int[] moved = d.regions().get(1);
        assertTrue("a moved square writes only the changed box: " + moved[2] + "x" + moved[3],
                moved[2] < W && moved[3] <= 8 && moved[1] >= 10);
        int[] still = d.regions().get(2);
        assertTrue("an unchanged frame is a 1x1 patch", still[2] == 1 && still[3] == 1);
        assertEquals("delay in 1/100 s", 4, (long) d.delaysCs().get(0));
        String text = new String(gif, StandardCharsets.ISO_8859_1);
        assertTrue("loops forever (NETSCAPE2.0 block)", text.contains("NETSCAPE2.0"));
    }

    @Test
    public void delaysCarryTheRoundingRemainder() throws Exception {
        List<HeadlessGifEncoder.Frame> frames = new ArrayList<>();
        for (int i = 0; i < 6; i++) frames.add(new HeadlessGifEncoder.Frame(scene(2 + i * 4, RED), 35));
        Decoded d = decode(HeadlessGifEncoder.encode(W, H, frames, HeadlessGifEncoder.Options.defaults()));
        int total = 0;
        for (int cs : d.delaysCs()) total += cs;
        assertEquals("6 x 35 ms = 21 cs in total", 21, total);
    }

    /** A shaded disc (smooth gradients, anti-aliased rim) over a flat background, plus a static gradient band. */
    private static int[] discScene(int w, int h, int cx, int cy) {
        int bg = 0xFF0F172A;
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = bg;
                double d = Math.hypot(x - cx, y - cy);
                if (d < 30) {
                    int r = Math.min(255, 200 + (int) (55 * (x - cx + 30) / 60.0));
                    int g = Math.min(255, 180 + (int) (60 * (y - cy + 30) / 60.0));
                    int b = Math.max(0, Math.min(255, 210 + (int) (40 * Math.sin(d / 3.0))));
                    if (d > 28) { // anti-aliased rim
                        double a = (30 - d) / 2.0;
                        r = (int) (r * a + 0x0F * (1 - a));
                        g = (int) (g * a + 0x17 * (1 - a));
                        b = (int) (b * a + 0x2A * (1 - a));
                    }
                    c = 0xFF000000 | r << 16 | g << 8 | b;
                } else if (y > h * 3 / 4) {
                    c = 0xFF000000 | (x * 255 / w) << 16 | Math.min(255, 128 + y) << 8 | 200;
                }
                px[y * w + x] = c;
            }
        }
        return px;
    }

    @Test
    public void movingObjectLeavesNoGhostOnAFlatBackground() throws Exception {
        // Frame reuse must not freeze quantization error into pixels the object has left: with a loose tolerance and
        // dither, background pixels whose source is exactly the background colour must end up within one level of it.
        int w = 160, h = 120, bg = 0xFF0F172A;
        List<HeadlessGifEncoder.Frame> frames = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            frames.add(new HeadlessGifEncoder.Frame(discScene(w, h, 30 + i * 2, 50 + (int) (10 * Math.sin(i / 4.0))), 40));
        }
        byte[] gif = HeadlessGifEncoder.encode(w, h, frames, new HeadlessGifEncoder.Options(256, 0.25f, 3, 0, false, 128, 5));
        ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
        int[] canvas = new int[w * h];
        int worstWrong = 0;
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(gif))) {
            reader.setInput(in, false);
            int count = reader.getNumImages(true);
            assertEquals("frames", 40, count);
            for (int i = 0; i < count; i++) {
                Node desc = child(reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0"), "ImageDescriptor");
                int fx = Integer.parseInt(attr(desc, "imageLeftPosition")), fy = Integer.parseInt(attr(desc, "imageTopPosition"));
                BufferedImage img = reader.read(i);
                for (int y = 0; y < img.getHeight(); y++) {
                    for (int x = 0; x < img.getWidth(); x++) {
                        int c = img.getRGB(x, y);
                        if ((c >>> 24) != 0) canvas[(fy + y) * w + fx + x] = c | 0xFF000000;
                    }
                }
                if (i < 2) continue; // the error is only "frozen" once the object has moved on
                int[] src = frames.get(i).argb();
                int wrong = 0;
                for (int p = 0; p < src.length; p++) {
                    if (src[p] != bg) continue;
                    int c = canvas[p];
                    int dr = Math.abs(((c >>> 16) & 0xFF) - 0x0F), dg = Math.abs(((c >>> 8) & 0xFF) - 0x17), db = Math.abs((c & 0xFF) - 0x2A);
                    if (Math.max(dr, Math.max(dg, db)) > 1) wrong++;
                }
                worstWrong = Math.max(worstWrong, wrong);
            }
        } finally {
            reader.dispose();
        }
        System.out.println("  ghost check: worst frame has " + worstWrong + " background pixels off by more than 1");
        // A pixel can be off for the one frame in which the object leaves it; it must not stay off.
        assertTrue("background ghosting stays below 0.2% of the frame (" + worstWrong + " px)", worstWrong <= w * h / 500);
    }

    @Test
    public void veryShortDelaysAreClampedToTwoHundredths() throws Exception {
        List<HeadlessGifEncoder.Frame> frames = new ArrayList<>();
        for (int i = 0; i < 4; i++) frames.add(new HeadlessGifEncoder.Frame(scene(2 + i * 6, RED), 16));
        Decoded d = decode(HeadlessGifEncoder.encode(W, H, frames, HeadlessGifEncoder.Options.defaults()));
        for (int cs : d.delaysCs()) {
            assertTrue("delay " + cs + " cs is at least " + HeadlessGifEncoder.MIN_DELAY_CS, cs >= HeadlessGifEncoder.MIN_DELAY_CS);
        }
    }

    @Test
    public void rejectsFramesBeyondThePixelBudget() throws Exception {
        boolean threw = false;
        try {
            new HeadlessGifEncoder(new java.io.ByteArrayOutputStream(), 65535, 65535, HeadlessGifEncoder.Options.defaults());
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        assertTrue("65535x65535 is refused before any allocation", threw);
    }

    @Test
    public void transparentModeKeepsOneBitAlpha() throws Exception {
        int[] a = new int[W * H], b = new int[W * H];
        for (int p = 0; p < a.length; p++) {
            int x = p % W;
            a[p] = x < W / 2 ? (0xC8000000 | (RED & 0xFFFFFF)) : 0x40FFFFFF; // alpha 200 left, alpha 64 right
            b[p] = x < W / 2 ? 0x00000000 : (0xFF000000 | (GREEN & 0xFFFFFF)); // swapped: left must be cleared
        }
        Decoded d = decode(HeadlessGifEncoder.encode(W, H,
                List.of(new HeadlessGifEncoder.Frame(a, 40), new HeadlessGifEncoder.Frame(b, 40)),
                new HeadlessGifEncoder.Options(256, 0.0f, 3, 0, true, 128, 3)));
        int[] f0 = d.shown().get(0), f1 = d.shown().get(1);
        assertEquals("alpha 200 stays visible", RED, f0[5]);
        assertEquals("alpha 64 becomes transparent", 0, f0[W - 5]);
        assertEquals("previous frame is cleared, not shown through", 0, f1[5]);
        assertEquals("new opaque pixels", GREEN, f1[W - 5]);
    }
}
