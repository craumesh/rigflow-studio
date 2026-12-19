package com.ownProject.rigflow.test;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.format.RfbFormat;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Structural and byte-level golden fixture comparison helpers. A difference is a message that says where it is (a JSON
 * path, or a chunk and byte offset) and what the two values are.
 */
public final class GoldenCompare {
    private static final int MAX_REPORTED = 8;

    private GoldenCompare() {
    }

    // ------------------------------------------------------------------ JSON

    /**
     * Compares two JSON documents as trees: objects by key set and value, arrays element by element in order, strings
     * exactly, numbers by the float they parse to (JDK 19 changed the shortest-text of Float.toString/Double.toString,
     * so "0.1" and "0.10000000149011612" must count as the same number but a different float must not).
     * Returns null when equal, otherwise the differences (the first few, with their JSON paths).
     */
    public static String diffJson(byte[] expected, byte[] actual) throws IOException {
        JsonValue e = new JsonReader().parse(new ByteArrayInputStream(expected));
        JsonValue a = new JsonReader().parse(new ByteArrayInputStream(actual));
        List<String> diffs = new ArrayList<>();
        compareJson("", e, a, diffs);
        return report("JSON", diffs);
    }

    private static void compareJson(String path, JsonValue e, JsonValue a, List<String> diffs) {
        String where = path.isEmpty() ? "<root>" : path;
        if (e == null || a == null) {
            diffs.add(where + ": expected " + describe(e) + " but was " + describe(a));
            return;
        }
        if (e.isNumber() && a.isNumber()) {
            float ef = Float.parseFloat(e.asString()), af = Float.parseFloat(a.asString());
            if (Float.floatToIntBits(ef) != Float.floatToIntBits(af)) diffs.add(where + ": expected " + describe(e) + " but was " + describe(a));
            return;
        }
        if (e.type() != a.type()) {
            diffs.add(where + ": expected " + describe(e) + " but was " + describe(a));
            return;
        }
        if (e.isObject()) {
            Map<String, JsonValue> em = children(e), am = children(a);
            Set<String> keys = new LinkedHashSet<>(em.keySet());
            keys.addAll(am.keySet());
            for (String key : keys) {
                String child = path.isEmpty() ? key : path + "." + key;
                if (!em.containsKey(key)) diffs.add(child + ": missing in expected, actual has " + describe(am.get(key)));
                else if (!am.containsKey(key)) diffs.add(child + ": expected " + describe(em.get(key)) + " but the key is missing");
                else compareJson(child, em.get(key), am.get(key), diffs);
            }
        } else if (e.isArray()) {
            if (e.size != a.size) diffs.add(where + ": expected " + e.size + " elements but was " + a.size);
            JsonValue ec = e.child, ac = a.child;
            for (int i = 0; ec != null && ac != null; i++, ec = ec.next, ac = ac.next) compareJson(path + "[" + i + "]", ec, ac, diffs);
        } else if (e.isString()) {
            if (!e.asString().equals(a.asString())) diffs.add(where + ": expected " + describe(e) + " but was " + describe(a));
        } else if (e.isBoolean()) {
            if (e.asBoolean() != a.asBoolean()) diffs.add(where + ": expected " + describe(e) + " but was " + describe(a));
        }
    }

    private static Map<String, JsonValue> children(JsonValue object) {
        Map<String, JsonValue> map = new LinkedHashMap<>();
        for (JsonValue c = object.child; c != null; c = c.next) map.put(c.name, c);
        return map;
    }

    private static String describe(JsonValue v) {
        if (v == null) return "<missing>";
        if (v.isObject()) return "{object, " + v.size + " keys}";
        if (v.isArray()) return "[array, " + v.size + " elements]";
        if (v.isString()) return "\"" + v.asString() + "\"";
        if (v.isNull()) return "null";
        return v.asString();
    }

    // ------------------------------------------------------------------ images

    /** Largest difference of one channel (alpha, red, green, blue) that still counts as the same pixel. */
    public static final int CHANNEL_TOLERANCE = 2;
    /** Share of pixels allowed to differ by more than {@link #CHANNEL_TOLERANCE} in some channel. */
    public static final double MAX_DIFFERING_SHARE = 0.001;

    /**
     * Compares two PNGs pixel by pixel: same size, and at most 0.1% of the pixels with a channel (A, R, G, B) off by
     * more than 2. The tolerance is for 1-ulp differences of Math.sin/cos/pow between JDK versions in the skeleton
     * transform. Returns null when equal enough, otherwise what differs.
     */
    public static String diffImage(byte[] expectedPng, byte[] actualPng) throws IOException {
        BufferedImage e = ImageIO.read(new ByteArrayInputStream(expectedPng)), a = ImageIO.read(new ByteArrayInputStream(actualPng));
        if (e == null || a == null) return "image does not decode: expected " + (e == null ? "no" : "yes") + ", actual " + (a == null ? "no" : "yes");
        if (e.getWidth() != a.getWidth() || e.getHeight() != a.getHeight())
            return "image size: expected " + e.getWidth() + "x" + e.getHeight() + " but was " + a.getWidth() + "x" + a.getHeight();
        int differing = 0, largest = 0, firstX = -1, firstY = -1;
        for (int y = 0; y < e.getHeight(); y++)
            for (int x = 0; x < e.getWidth(); x++) {
                int pe = e.getRGB(x, y), pa = a.getRGB(x, y);
                int worst = 0;
                for (int shift = 0; shift < 32; shift += 8) worst = Math.max(worst, Math.abs((pe >>> shift & 0xff) - (pa >>> shift & 0xff)));
                largest = Math.max(largest, worst);
                if (worst > CHANNEL_TOLERANCE) {
                    if (differing++ == 0) {
                        firstX = x;
                        firstY = y;
                    }
                }
            }
        int total = e.getWidth() * e.getHeight();
        if (differing > total * MAX_DIFFERING_SHARE)
            return differing + " of " + total + " pixels (" + String.format("%.3f", 100.0 * differing / total) + "%) differ by more than " + CHANNEL_TOLERANCE
                    + " in a channel (allowed " + (MAX_DIFFERING_SHARE * 100) + "%), largest channel difference " + largest + "; first at (" + firstX + "," + firstY
                    + "): expected 0x" + Integer.toHexString(e.getRGB(firstX, firstY)) + " but was 0x" + Integer.toHexString(a.getRGB(firstX, firstY));
        return null;
    }

    /** Share of the pixels that differ from the background color by more than the channel tolerance in some channel. */
    public static double nonBackgroundShare(byte[] png, int backgroundArgb) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        int other = 0;
        for (int y = 0; y < image.getHeight(); y++)
            for (int x = 0; x < image.getWidth(); x++) {
                int p = image.getRGB(x, y);
                int worst = 0;
                for (int shift = 0; shift < 32; shift += 8) worst = Math.max(worst, Math.abs((p >>> shift & 0xff) - (backgroundArgb >>> shift & 0xff)));
                if (worst > CHANNEL_TOLERANCE) other++;
            }
        return (double)other / ((double)image.getWidth() * image.getHeight());
    }

    // ------------------------------------------------------------------ RFB

    /**
     * Compares two .rfb files by what they carry, not by how it is compressed: the header (magic, version, the
     * nonessential flag, chunk count, total uncompressed size), then each chunk in directory order by tag, uncompressed
     * length and inflated bytes.
     * <p>
     * Left out on purpose, because they follow the JDK's zlib and not the skeleton: the header's "compressed" flag
     * (bit 1), the payload CRC32 (it covers the compressed bytes), each chunk's stored length and DEFLATE flag, and
     * the compressed bytes themselves. Nothing else in a .rfb varies from run to run (no time stamps, no paths of the
     * machine that are not in the skeleton), so no other field is left out.
     */
    public static String diffRfb(byte[] expected, byte[] actual) throws IOException {
        List<String> diffs = new ArrayList<>();
        Rfb e = Rfb.parse("expected", expected), a = Rfb.parse("actual", actual);
        if (e.magic != a.magic) diffs.add("header magic: expected " + hex(e.magic) + " but was " + hex(a.magic));
        if (e.major != a.major) diffs.add("header major version: expected " + e.major + " but was " + a.major);
        if (e.minor != a.minor) diffs.add("header minor version: expected " + e.minor + " but was " + a.minor);
        if ((e.flags & RfbFormat.FLAG_NONESSENTIAL) != (a.flags & RfbFormat.FLAG_NONESSENTIAL))
            diffs.add("header nonessential flag: expected " + (e.flags & RfbFormat.FLAG_NONESSENTIAL) + " but was " + (a.flags & RfbFormat.FLAG_NONESSENTIAL));
        if (e.chunks.size() != a.chunks.size()) diffs.add("chunk count: expected " + e.chunks.size() + " but was " + a.chunks.size());
        if (e.totalUncompressed != a.totalUncompressed) diffs.add("header total uncompressed bytes: expected " + e.totalUncompressed + " but was " + a.totalUncompressed);
        int common = Math.min(e.chunks.size(), a.chunks.size());
        for (int i = 0; i < common; i++) {
            Chunk ec = e.chunks.get(i), ac = a.chunks.get(i);
            if (ec.tag != ac.tag) {
                diffs.add("chunk #" + i + " kind: expected " + tag(ec.tag) + " but was " + tag(ac.tag));
                continue;
            }
            String id = "chunk #" + i + " " + tag(ec.tag);
            if (ec.rawLength != ac.rawLength) diffs.add(id + " uncompressed length: expected " + ec.rawLength + " but was " + ac.rawLength);
            int n = Math.min(ec.raw.length, ac.raw.length);
            int at = -1;
            for (int j = 0; j < n; j++) if (ec.raw[j] != ac.raw[j]) {
                at = j;
                break;
            }
            if (at == -1 && ec.raw.length != ac.raw.length) at = n;
            if (at != -1) diffs.add(id + " bytes differ at offset " + at + " (inflated sizes " + ec.raw.length + " and " + ac.raw.length + "): expected "
                    + context(ec.raw, at) + " but was " + context(ac.raw, at));
        }
        return report("RFB", diffs);
    }

    private static final class Chunk {
        int tag, rawLength;
        byte[] raw;
    }

    private static final class Rfb {
        int magic, major, minor, flags, totalUncompressed;
        final List<Chunk> chunks = new ArrayList<>();

        static Rfb parse(String name, byte[] data) throws IOException {
            if (data.length < 20) throw new IOException(name + " .rfb is shorter than its header: " + data.length + " bytes");
            ByteBuffer b = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN);
            Rfb r = new Rfb();
            r.magic = b.getInt();
            r.major = b.getShort() & 0xffff;
            r.minor = b.getShort() & 0xffff;
            r.flags = b.getShort() & 0xffff;
            int count = b.getShort() & 0xffff;
            b.getInt(); // payload CRC32: covers the compressed bytes, not compared
            r.totalUncompressed = b.getInt();
            if (r.magic != RfbFormat.MAGIC) throw new IOException(name + " is not an .rfb file: magic " + hex(r.magic));
            int[][] directory = new int[count][4];
            for (int i = 0; i < count; i++) for (int j = 0; j < 4; j++) directory[i][j] = b.getInt();
            for (int i = 0; i < count; i++) {
                Chunk c = new Chunk();
                c.tag = directory[i][0];
                c.rawLength = directory[i][1];
                int storedLength = directory[i][2];
                byte[] stored = new byte[storedLength];
                b.get(stored);
                c.raw = (directory[i][3] & RfbFormat.CHUNK_FLAG_DEFLATE) != 0 ? RfbFormat.inflate(stored, c.rawLength) : stored;
                r.chunks.add(c);
            }
            return r;
        }
    }

    private static String tag(int tag) {
        return "" + (char)(tag >>> 24 & 0xff) + (char)(tag >>> 16 & 0xff) + (char)(tag >>> 8 & 0xff) + (char)(tag & 0xff);
    }

    private static String hex(int v) {
        return "0x" + Integer.toHexString(v);
    }

    private static String context(byte[] data, int at) {
        StringBuilder s = new StringBuilder("[");
        for (int i = Math.max(0, at - 4); i < Math.min(data.length, at + 8); i++) {
            if (i == at) s.append(" >");
            s.append(String.format("%02x ", data[i] & 0xff));
        }
        if (at >= data.length) s.append(" >(end)");
        return s.append("]").toString();
    }

    private static String report(String kind, List<String> diffs) {
        if (diffs.isEmpty()) return null;
        StringBuilder s = new StringBuilder(kind + " differs in " + diffs.size() + " place(s):");
        for (int i = 0; i < Math.min(MAX_REPORTED, diffs.size()); i++) s.append("\n  ").append(diffs.get(i));
        if (diffs.size() > MAX_REPORTED) s.append("\n  ... ").append(diffs.size() - MAX_REPORTED).append(" more");
        return s.toString();
    }
}
