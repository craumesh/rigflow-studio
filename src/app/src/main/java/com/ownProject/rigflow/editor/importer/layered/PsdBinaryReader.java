package com.ownProject.rigflow.editor.importer.layered;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure-Java Adobe Photoshop PSD v1 ({@code "8BPS"}) 8-bit RGB/RGBA/Grayscale layered reader and
 * minimal writer (supporting Raw and PackBits RLE channel compression, Unicode {@code luni} names,
 * {@code lsct}/{@code lsdk} folder groups, blend keys, opacity, visibility, and clipping flags).
 */
public final class PsdBinaryReader {
    private static final int PSD_SIGNATURE = 0x38425053; // "8BPS"
    private static final int EIGHT_BIM = 0x3842494D;     // "8BIM"
    private static final int EIGHT_B64 = 0x38423634;     // "8B64"
    private static final int COLOR_MODE_GRAYSCALE = 1;
    private static final int COLOR_MODE_RGB = 3;

    private PsdBinaryReader() {
    }

    public static LayeredDocument read(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            String title = stripExtension(file.getFileName().toString());
            return read(in, title);
        }
    }

    public static LayeredDocument read(InputStream rawIn, String title) throws IOException {
        byte[] bytes = rawIn.readAllBytes();
        Cursor c = new Cursor(bytes);

        int sig = c.readInt();
        if (sig != PSD_SIGNATURE) {
            throw new IOException("Invalid PSD signature (expected 8BPS)");
        }
        int version = c.readUnsignedShort();
        if (version != 1) {
            throw new IOException("Unsupported PSD version: " + version + " (expected 1)");
        }
        c.skip(6); // reserved
        int docChannels = c.readUnsignedShort();
        int canvasHeight = c.readInt();
        int canvasWidth = c.readInt();
        int depth = c.readUnsignedShort();
        int colorMode = c.readUnsignedShort();
        if (depth != 8) {
            throw new IOException("Unsupported PSD bit depth: " + depth + " (only 8-bit supported)");
        }
        if (colorMode != COLOR_MODE_RGB && colorMode != COLOR_MODE_GRAYSCALE) {
            throw new IOException("Unsupported PSD color mode: " + colorMode + " (only RGB/Grayscale supported)");
        }
        if (docChannels < 1 || canvasWidth <= 0 || canvasHeight <= 0) {
            throw new IOException("Invalid PSD header dimensions or channel count");
        }

        // Color Mode Data section
        int colorModeLen = c.readInt();
        c.skip(colorModeLen);

        // Image Resources section
        int resourcesLen = c.readInt();
        c.skip(resourcesLen);

        // Layer and Mask Information section
        List<LayerNode> layers = new ArrayList<>();
        if (c.remaining() >= 4) {
            int layerMaskSectionLen = c.readInt();
            int sectionEnd = c.pos + layerMaskSectionLen;
            if (layerMaskSectionLen > 0 && sectionEnd <= c.data.length) {
                int layerInfoLen = c.readInt();
                int layerInfoEnd = c.pos + layerInfoLen;
                if (layerInfoLen > 0 && layerInfoEnd <= sectionEnd) {
                    int rawCount = c.readShort();
                    int layerCount = Math.abs(rawCount);
                    List<RawLayerMeta> metas = new ArrayList<>(layerCount);
                    for (int i = 0; i < layerCount; i++) {
                        metas.add(readLayerRecord(c));
                    }
                    // Decode channel image data strictly in layer record order (bottom-to-top in PSD).
                    List<RawLayerRecord> decoded = new ArrayList<>(layerCount);
                    for (int i = 0; i < layerCount; i++) {
                        RawLayerMeta meta = metas.get(i);
                        int w = Math.max(0, meta.right - meta.left);
                        int h = Math.max(0, meta.bottom - meta.top);
                        Map<Integer, byte[]> planes = new LinkedHashMap<>();
                        for (ChannelEntry ch : meta.channels) {
                            byte[] plane = decodeChannelPlane(c, ch.dataLength, w, h);
                            if (plane != null) {
                                planes.put(ch.channelId, plane);
                            }
                        }
                        decoded.add(new RawLayerRecord(meta, w, h, planes));
                    }
                    // Resolve folder hierarchy walking top-to-bottom (reverse of PSD storage order).
                    Deque<String> groupStack = new ArrayDeque<>();
                    LayerNode[] resolved = new LayerNode[layerCount];
                    for (int i = layerCount - 1; i >= 0; i--) {
                        RawLayerRecord rec = decoded.get(i);
                        RawLayerMeta m = rec.meta;
                        if (m.sectionDividerType == 1 || m.sectionDividerType == 2) {
                            // Open/closed folder header (appears above children in top-to-bottom order).
                            String parentPath = joinGroupPath(groupStack);
                            resolved[i] = new LayerNode(m.name, parentPath, 0, 0, 0, 0,
                                    m.opacity / 255.0f, m.visible, m.blendKey, false, true, null);
                            groupStack.push(m.name);
                        } else if (m.sectionDividerType == 3) {
                            // Bounding section divider (closes folder).
                            if (!groupStack.isEmpty()) {
                                groupStack.pop();
                            }
                            resolved[i] = null;
                        } else {
                            String parentPath = joinGroupPath(groupStack);
                            byte[] rgba = assembleRgba(rec.width, rec.height, rec.planes, colorMode);
                            resolved[i] = new LayerNode(
                                    m.name,
                                    parentPath,
                                    m.left,
                                    m.top,
                                    rec.width,
                                    rec.height,
                                    m.opacity / 255.0f,
                                    m.visible,
                                    m.blendKey,
                                    m.clipping != 0,
                                    false,
                                    rgba);
                        }
                    }
                    // Emit bottom-to-top paint order matching RigFlow draw order.
                    for (LayerNode node : resolved) {
                        if (node != null) {
                            layers.add(node);
                        }
                    }
                }
                c.pos = sectionEnd;
            }
        }
        return new LayeredDocument(title, canvasWidth, canvasHeight, layers, "PSD");
    }

    /** Writes a minimal valid 8-bit RGBA PSD v1 file (bottom-to-top layer order). */
    public static byte[] writeMinimalPsd(int canvasWidth, int canvasHeight, List<LayerNode> layers, boolean usePackBits) throws IOException {
        ByteArrayOutputStream layerInfo = new ByteArrayOutputStream();
        DataOutputStream li = new DataOutputStream(layerInfo);

        // Expand groups into PSD open-folder + bounding-divider records when needed.
        List<WriteEntry> entries = buildWriteEntries(layers);
        li.writeShort(-entries.size()); // negative count indicates merged alpha present

        List<byte[][]> encodedPlanesList = new ArrayList<>(entries.size());
        for (WriteEntry entry : entries) {
            LayerNode node = entry.node;
            int w = entry.isDivider ? 0 : node.width();
            int h = entry.isDivider ? 0 : node.height();
            int top = entry.isDivider ? 0 : node.top();
            int left = entry.isDivider ? 0 : node.left();
            int bottom = top + h;
            int right = left + w;
            byte[][] encodedPlanes = new byte[4][];
            int[] chIds = new int[] { -1, 0, 1, 2 };
            for (int cIdx = 0; cIdx < 4; cIdx++) {
                byte[] rawPlane = extractChannel(node, chIds[cIdx], w, h);
                encodedPlanes[cIdx] = encodeChannelPlane(rawPlane, w, h, usePackBits);
            }
            encodedPlanesList.add(encodedPlanes);

            li.writeInt(top);
            li.writeInt(left);
            li.writeInt(bottom);
            li.writeInt(right);
            li.writeShort(4); // A, R, G, B
            for (int cIdx = 0; cIdx < 4; cIdx++) {
                li.writeShort(chIds[cIdx]);
                li.writeInt(encodedPlanes[cIdx].length);
            }
            li.writeInt(EIGHT_BIM);
            writeFourCC(li, node.blendModeKey());
            li.writeByte(Math.round(node.opacity() * 255.0f));
            li.writeByte(node.clippingMask() ? 1 : 0);
            li.writeByte(node.visible() ? 0 : 0x02);
            li.writeByte(0); // filler

            ByteArrayOutputStream extra = new ByteArrayOutputStream();
            DataOutputStream ex = new DataOutputStream(extra);
            ex.writeInt(0); // layer mask data length
            ex.writeInt(0); // blending ranges length
            writePascalStringPadded4(ex, entry.isDivider ? "</Layer group>" : node.name());
            writeUnicodeNameTag(ex, entry.isDivider ? "</Layer group>" : node.name());
            if (entry.dividerType > 0) {
                writeSectionDividerTag(ex, entry.dividerType);
            }
            byte[] extraBytes = extra.toByteArray();
            li.writeInt(extraBytes.length);
            li.write(extraBytes);
        }
        for (byte[][] planes : encodedPlanesList) {
            for (byte[] plane : planes) {
                li.write(plane);
            }
        }
        if ((layerInfo.size() & 1) != 0) {
            li.writeByte(0); // pad to even length
        }
        li.flush();
        byte[] layerInfoBytes = layerInfo.toByteArray();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(out);
        d.writeInt(PSD_SIGNATURE);
        d.writeShort(1); // version
        d.write(new byte[6]); // reserved
        d.writeShort(4); // RGBA
        d.writeInt(canvasHeight);
        d.writeInt(canvasWidth);
        d.writeShort(8); // bit depth
        d.writeShort(COLOR_MODE_RGB);
        d.writeInt(0); // color mode data
        d.writeInt(0); // image resources
        d.writeInt(4 + layerInfoBytes.length); // layer & mask section length
        d.writeInt(layerInfoBytes.length);
        d.write(layerInfoBytes);
        // Minimal raw composite image data (empty transparent canvas)
        d.writeShort(0);
        int mergedSize = canvasWidth * canvasHeight * 4;
        d.write(new byte[mergedSize]);
        d.flush();
        return out.toByteArray();
    }

    private static List<WriteEntry> buildWriteEntries(List<LayerNode> layers) {
        List<WriteEntry> out = new ArrayList<>();
        for (LayerNode node : layers) {
            if (node.isGroup()) {
                // In PSD bottom-to-top storage, divider(3) precedes children, header(1) follows.
                out.add(new WriteEntry(node, true, 3));
            } else {
                out.add(new WriteEntry(node, false, 0));
            }
        }
        // Re-order properly if group nodes are included: keep simple helper matching top-to-bottom close.
        if (layers.stream().anyMatch(LayerNode::isGroup)) {
            out.clear();
            Map<String, List<LayerNode>> grouped = new LinkedHashMap<>();
            List<LayerNode> groupHeaders = new ArrayList<>();
            for (LayerNode node : layers) {
                if (node.isGroup()) {
                    groupHeaders.add(node);
                } else {
                    grouped.computeIfAbsent(node.groupPath(), k -> new ArrayList<>()).add(node);
                }
            }
            for (LayerNode rootLeaf : grouped.getOrDefault("", List.of())) {
                out.add(new WriteEntry(rootLeaf, false, 0));
            }
            for (LayerNode g : groupHeaders) {
                String path = g.groupPath().isEmpty() ? g.name() : (g.groupPath() + "/" + g.name());
                out.add(new WriteEntry(g, true, 3));
                for (LayerNode child : grouped.getOrDefault(path, List.of())) {
                    out.add(new WriteEntry(child, false, 0));
                }
                out.add(new WriteEntry(g, false, 1));
            }
        }
        return out;
    }

    private static RawLayerMeta readLayerRecord(Cursor c) throws IOException {
        int top = c.readInt();
        int left = c.readInt();
        int bottom = c.readInt();
        int right = c.readInt();
        int channelCount = c.readUnsignedShort();
        List<ChannelEntry> channels = new ArrayList<>(channelCount);
        for (int i = 0; i < channelCount; i++) {
            int channelId = c.readShort();
            int dataLen = c.readInt();
            channels.add(new ChannelEntry(channelId, dataLen));
        }
        int blendSig = c.readInt();
        if (blendSig != EIGHT_BIM) {
            throw new IOException("Invalid blend mode signature in PSD layer record");
        }
        String blendKey = c.readAscii(4);
        int opacity = c.readUnsignedByte();
        int clipping = c.readUnsignedByte();
        int flags = c.readUnsignedByte();
        c.skip(1); // filler
        boolean visible = (flags & 0x02) == 0;

        int extraLen = c.readInt();
        int extraEnd = c.pos + extraLen;
        String name = "layer";
        int sectionDividerType = 0;

        if (extraLen > 0 && extraEnd <= c.data.length) {
            int maskDataLen = c.readInt();
            c.skip(maskDataLen);
            int blendingRangesLen = c.readInt();
            c.skip(blendingRangesLen);
            name = readPascalStringPadded4(c);
            while (c.pos + 12 <= extraEnd) {
                int tagSig = c.readInt();
                if (tagSig != EIGHT_BIM && tagSig != EIGHT_B64) {
                    break;
                }
                String tagKey = c.readAscii(4);
                int tagLen = c.readInt();
                int tagEnd = c.pos + tagLen;
                if (tagEnd > extraEnd) {
                    break;
                }
                if ("luni".equals(tagKey) && tagLen >= 4) {
                    int charCount = c.readInt();
                    int byteCount = charCount * 2;
                    if (charCount >= 0 && c.pos + byteCount <= tagEnd) {
                        name = new String(c.data, c.pos, byteCount, StandardCharsets.UTF_16BE);
                        if (name.endsWith("\0")) {
                            name = name.substring(0, name.length() - 1);
                        }
                    }
                } else if (("lsct".equals(tagKey) || "lsdk".equals(tagKey)) && tagLen >= 4) {
                    sectionDividerType = c.readInt();
                }
                c.pos = tagEnd;
                if ((tagLen & 1) != 0 && c.pos < extraEnd) {
                    c.pos++;
                }
            }
            c.pos = extraEnd;
        }
        return new RawLayerMeta(top, left, bottom, right, channels, blendKey, opacity, clipping, visible, name, sectionDividerType);
    }

    private static byte[] decodeChannelPlane(Cursor c, int dataLength, int width, int height) throws IOException {
        int start = c.pos;
        int end = start + dataLength;
        if (dataLength < 2 || end > c.data.length) {
            c.pos = Math.min(c.data.length, end);
            return null;
        }
        int compression = c.readUnsignedShort();
        int expected = width * height;
        if (expected == 0) {
            c.pos = end;
            return new byte[0];
        }
        byte[] plane = new byte[expected];
        if (compression == 0) {
            int toCopy = Math.min(expected, end - c.pos);
            System.arraycopy(c.data, c.pos, plane, 0, toCopy);
        } else if (compression == 1) {
            int[] rowLengths = new int[height];
            for (int y = 0; y < height; y++) {
                rowLengths[y] = c.readUnsignedShort();
            }
            for (int y = 0; y < height; y++) {
                decodePackBitsRow(c.data, c.pos, rowLengths[y], plane, y * width, width);
                c.pos += rowLengths[y];
            }
        } else {
            throw new IOException("Unsupported PSD channel compression: " + compression);
        }
        c.pos = end;
        return plane;
    }

    private static void decodePackBitsRow(byte[] src, int srcOff, int srcLen, byte[] dst, int dstOff, int dstLen) {
        int si = srcOff;
        int sEnd = Math.min(src.length, srcOff + srcLen);
        int di = dstOff;
        int dEnd = dstOff + dstLen;
        while (si < sEnd && di < dEnd) {
            int n = src[si++];
            if (n >= 0) {
                int count = n + 1;
                for (int i = 0; i < count && si < sEnd && di < dEnd; i++) {
                    dst[di++] = src[si++];
                }
            } else if (n > -128) {
                int count = 1 - n;
                if (si >= sEnd) {
                    break;
                }
                byte val = src[si++];
                for (int i = 0; i < count && di < dEnd; i++) {
                    dst[di++] = val;
                }
            }
        }
    }

    private static byte[] encodeChannelPlane(byte[] raw, int width, int height, boolean usePackBits) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DataOutputStream d = new DataOutputStream(out);
        if (!usePackBits || width == 0 || height == 0) {
            d.writeShort(0);
            d.write(raw);
            d.flush();
            return out.toByteArray();
        }
        d.writeShort(1);
        byte[][] rows = new byte[height][];
        for (int y = 0; y < height; y++) {
            rows[y] = encodePackBitsRow(raw, y * width, width);
            d.writeShort(rows[y].length);
        }
        for (byte[] row : rows) {
            d.write(row);
        }
        d.flush();
        return out.toByteArray();
    }

    private static byte[] encodePackBitsRow(byte[] src, int offset, int length) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(length + 4);
        int i = 0;
        while (i < length) {
            int run = 1;
            while (i + run < length && run < 128 && src[offset + i + run] == src[offset + i]) {
                run++;
            }
            if (run >= 3) {
                out.write(257 - run);
                out.write(src[offset + i] & 0xFF);
                i += run;
            } else {
                int litStart = i;
                int litLen = 0;
                while (i < length && litLen < 128) {
                    int ahead = 1;
                    while (i + ahead < length && ahead < 3 && src[offset + i + ahead] == src[offset + i]) {
                        ahead++;
                    }
                    if (ahead >= 3 && litLen > 0) {
                        break;
                    }
                    i++;
                    litLen++;
                }
                out.write(litLen - 1);
                out.write(src, offset + litStart, litLen);
            }
        }
        return out.toByteArray();
    }

    private static byte[] extractChannel(LayerNode node, int channelId, int width, int height) {
        int pxCount = width * height;
        byte[] plane = new byte[pxCount];
        if (pxCount == 0 || !node.hasPixels()) {
            return plane;
        }
        int compOffset = switch (channelId) {
            case 0 -> 0;
            case 1 -> 1;
            case 2 -> 2;
            case -1 -> 3;
            default -> -1;
        };
        if (compOffset < 0) {
            return plane;
        }
        byte[] rgba = node.rgbaPixels();
        for (int i = 0; i < pxCount; i++) {
            plane[i] = rgba[i * 4 + compOffset];
        }
        return plane;
    }

    private static byte[] assembleRgba(int width, int height, Map<Integer, byte[]> planes, int colorMode) {
        int pxCount = width * height;
        if (pxCount <= 0) {
            return null;
        }
        byte[] rgba = new byte[pxCount * 4];
        byte[] r = planes.get(0);
        byte[] g = colorMode == COLOR_MODE_GRAYSCALE ? r : planes.get(1);
        byte[] b = colorMode == COLOR_MODE_GRAYSCALE ? r : planes.get(2);
        byte[] a = planes.get(-1);
        for (int i = 0; i < pxCount; i++) {
            int o = i * 4;
            rgba[o] = r != null && i < r.length ? r[i] : 0;
            rgba[o + 1] = g != null && i < g.length ? g[i] : 0;
            rgba[o + 2] = b != null && i < b.length ? b[i] : 0;
            rgba[o + 3] = a != null && i < a.length ? a[i] : (byte) 0xFF;
        }
        return rgba;
    }

    private static String joinGroupPath(Deque<String> stack) {
        if (stack.isEmpty()) {
            return "";
        }
        List<String> parts = new ArrayList<>(stack);
        StringBuilder sb = new StringBuilder();
        for (int i = parts.size() - 1; i >= 0; i--) {
            if (sb.length() > 0) {
                sb.append('/');
            }
            sb.append(parts.get(i));
        }
        return sb.toString();
    }

    private static String readPascalStringPadded4(Cursor c) throws IOException {
        int len = c.readUnsignedByte();
        String text = c.readAscii(len);
        int total = 1 + len;
        int pad = (4 - (total % 4)) % 4;
        c.skip(pad);
        return text;
    }

    private static void writePascalStringPadded4(DataOutputStream d, String s) throws IOException {
        byte[] bytes = s.getBytes(StandardCharsets.ISO_8859_1);
        int len = Math.min(255, bytes.length);
        d.writeByte(len);
        d.write(bytes, 0, len);
        int total = 1 + len;
        int pad = (4 - (total % 4)) % 4;
        for (int i = 0; i < pad; i++) {
            d.writeByte(0);
        }
    }

    private static void writeUnicodeNameTag(DataOutputStream d, String name) throws IOException {
        byte[] utf16 = name.getBytes(StandardCharsets.UTF_16BE);
        d.writeInt(EIGHT_BIM);
        writeFourCC(d, "luni");
        d.writeInt(4 + utf16.length);
        d.writeInt(name.length());
        d.write(utf16);
    }

    private static void writeSectionDividerTag(DataOutputStream d, int type) throws IOException {
        d.writeInt(EIGHT_BIM);
        writeFourCC(d, "lsct");
        d.writeInt(4);
        d.writeInt(type);
    }

    private static void writeFourCC(DataOutputStream d, String key) throws IOException {
        byte[] out = new byte[] { ' ', ' ', ' ', ' ' };
        byte[] raw = key.getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(raw, 0, out, 0, Math.min(4, raw.length));
        d.write(out);
    }

    private static String stripExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private record ChannelEntry(int channelId, int dataLength) {}

    private record RawLayerMeta(
            int top, int left, int bottom, int right,
            List<ChannelEntry> channels, String blendKey, int opacity,
            int clipping, boolean visible, String name, int sectionDividerType) {}

    private record RawLayerRecord(RawLayerMeta meta, int width, int height, Map<Integer, byte[]> planes) {}

    private record WriteEntry(LayerNode node, boolean isDivider, int dividerType) {}

    private static final class Cursor {
        final byte[] data;
        int pos;

        Cursor(byte[] data) {
            this.data = data;
        }

        int remaining() {
            return Math.max(0, this.data.length - this.pos);
        }

        void ensure(int count) throws EOFException {
            if (this.pos + count > this.data.length) {
                throw new EOFException("Unexpected end of PSD stream at offset " + this.pos);
            }
        }

        void skip(int count) throws EOFException {
            if (count < 0) {
                throw new EOFException("Negative skip in PSD stream: " + count);
            }
            this.pos = Math.min(this.data.length, this.pos + count);
        }

        int readUnsignedByte() throws EOFException {
            ensure(1);
            return this.data[this.pos++] & 0xFF;
        }

        short readShort() throws EOFException {
            ensure(2);
            int val = ((this.data[this.pos] & 0xFF) << 8) | (this.data[this.pos + 1] & 0xFF);
            this.pos += 2;
            return (short) val;
        }

        int readUnsignedShort() throws EOFException {
            return readShort() & 0xFFFF;
        }

        int readInt() throws EOFException {
            ensure(4);
            int val = ((this.data[this.pos] & 0xFF) << 24)
                    | ((this.data[this.pos + 1] & 0xFF) << 16)
                    | ((this.data[this.pos + 2] & 0xFF) << 8)
                    | (this.data[this.pos + 3] & 0xFF);
            this.pos += 4;
            return val;
        }

        String readAscii(int len) throws EOFException {
            ensure(len);
            String s = new String(this.data, this.pos, len, StandardCharsets.ISO_8859_1);
            this.pos += len;
            return s;
        }
    }
}
