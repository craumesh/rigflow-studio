package com.ownProject.rigflow.editor.live;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure-Java OSC 1.0 binary packet encoder and decoder (java.base only).
 * Supports OSC messages with type tags i (int32), f (float32), s (null-terminated padded UTF-8 string),
 * T (true), F (false), and nested #bundle containers with 4-byte alignment.
 */
public final class OscPacketCodec {
    public record OscMessage(String address, List<Object> arguments) {
        public OscMessage {
            address = address == null ? "" : address;
            arguments = arguments == null ? List.of() : List.copyOf(arguments);
        }

        public String stringArg(int index, String fallback) {
            if (index >= 0 && index < this.arguments.size() && this.arguments.get(index) instanceof String s) {
                return s;
            }
            return fallback;
        }

        public float floatArg(int index, float fallback) {
            if (index >= 0 && index < this.arguments.size()) {
                Object v = this.arguments.get(index);
                if (v instanceof Float f) return f;
                if (v instanceof Integer i) return i;
                if (v instanceof Double d) return d.floatValue();
            }
            return fallback;
        }

        public int intArg(int index, int fallback) {
            if (index >= 0 && index < this.arguments.size()) {
                Object v = this.arguments.get(index);
                if (v instanceof Integer i) return i;
                if (v instanceof Float f) return f.intValue();
            }
            return fallback;
        }
    }

    private OscPacketCodec() {}

    public static byte[] encodeMessage(String address, Object... args) {
        if (address == null || !address.startsWith("/")) {
            throw new IllegalArgumentException("OSC address must start with '/': " + address);
        }
        StringBuilder tags = new StringBuilder(",");
        List<byte[]> stringBytes = new ArrayList<>();
        int payloadSize = 0;
        if (args != null) {
            for (Object arg : args) {
                if (arg instanceof Integer) {
                    tags.append('i');
                    payloadSize += 4;
                } else if (arg instanceof Float || arg instanceof Double) {
                    tags.append('f');
                    payloadSize += 4;
                } else if (arg instanceof String s) {
                    tags.append('s');
                    byte[] raw = s.getBytes(StandardCharsets.UTF_8);
                    stringBytes.add(raw);
                    payloadSize += paddedSize(raw.length + 1);
                } else if (arg instanceof Boolean b) {
                    tags.append(b ? 'T' : 'F');
                }
            }
        }
        byte[] addrRaw = address.getBytes(StandardCharsets.UTF_8);
        byte[] tagRaw = tags.toString().getBytes(StandardCharsets.UTF_8);
        int total = paddedSize(addrRaw.length + 1) + paddedSize(tagRaw.length + 1) + payloadSize;
        ByteBuffer buf = ByteBuffer.allocate(total).order(ByteOrder.BIG_ENDIAN);
        writePaddedString(buf, addrRaw);
        writePaddedString(buf, tagRaw);
        int strIdx = 0;
        if (args != null) {
            for (Object arg : args) {
                if (arg instanceof Integer i) {
                    buf.putInt(i);
                } else if (arg instanceof Float f) {
                    buf.putFloat(f);
                } else if (arg instanceof Double d) {
                    buf.putFloat(d.floatValue());
                } else if (arg instanceof String) {
                    writePaddedString(buf, stringBytes.get(strIdx++));
                }
            }
        }
        return buf.array();
    }

    public static byte[] encodeBundle(long timetag, List<byte[]> elements) {
        byte[] header = "#bundle".getBytes(StandardCharsets.UTF_8);
        int total = paddedSize(header.length + 1) + 8;
        if (elements != null) {
            for (byte[] el : elements) {
                total += 4 + el.length;
            }
        }
        ByteBuffer buf = ByteBuffer.allocate(total).order(ByteOrder.BIG_ENDIAN);
        writePaddedString(buf, header);
        buf.putLong(timetag);
        if (elements != null) {
            for (byte[] el : elements) {
                buf.putInt(el.length);
                buf.put(el);
            }
        }
        return buf.array();
    }

    public static List<OscMessage> decodePacket(byte[] packet, int offset, int length) {
        List<OscMessage> out = new ArrayList<>();
        if (packet == null || length <= 0 || offset < 0 || offset + length > packet.length) {
            return out;
        }
        decodeInto(ByteBuffer.wrap(packet, offset, length).order(ByteOrder.BIG_ENDIAN), out, 0);
        return out;
    }

    private static void decodeInto(ByteBuffer buf, List<OscMessage> out, int depth) {
        if (depth > 8 || !buf.hasRemaining()) {
            return;
        }
        String address = readPaddedString(buf);
        if (address.isEmpty()) {
            return;
        }
        if ("#bundle".equals(address)) {
            if (buf.remaining() < 8) {
                return;
            }
            buf.getLong(); // NTP timetag
            while (buf.remaining() >= 4) {
                int elemSize = buf.getInt();
                if (elemSize <= 0 || elemSize > buf.remaining()) {
                    break;
                }
                int end = buf.position() + elemSize;
                ByteBuffer slice = buf.slice().order(ByteOrder.BIG_ENDIAN);
                slice.limit(elemSize);
                decodeInto(slice, out, depth + 1);
                buf.position(end);
            }
            return;
        }
        if (!address.startsWith("/") || !buf.hasRemaining()) {
            return;
        }
        String typeTag = readPaddedString(buf);
        List<Object> args = new ArrayList<>();
        if (typeTag.startsWith(",")) {
            for (int i = 1; i < typeTag.length(); i++) {
                char tag = typeTag.charAt(i);
                switch (tag) {
                    case 'i' -> {
                        if (buf.remaining() >= 4) args.add(buf.getInt());
                    }
                    case 'f' -> {
                        if (buf.remaining() >= 4) args.add(buf.getFloat());
                    }
                    case 's' -> args.add(readPaddedString(buf));
                    case 'T' -> args.add(Boolean.TRUE);
                    case 'F' -> args.add(Boolean.FALSE);
                    default -> {
                        // Ignore unsupported OSC extended tags cleanly
                    }
                }
            }
        }
        out.add(new OscMessage(address, args));
    }

    private static int paddedSize(int lenWithNull) {
        return (lenWithNull + 3) & ~3;
    }

    private static void writePaddedString(ByteBuffer buf, byte[] raw) {
        buf.put(raw);
        buf.put((byte) 0);
        int pad = paddedSize(raw.length + 1) - (raw.length + 1);
        for (int i = 0; i < pad; i++) {
            buf.put((byte) 0);
        }
    }

    private static String readPaddedString(ByteBuffer buf) {
        int start = buf.position();
        int end = start;
        int limit = buf.limit();
        while (end < limit && buf.get(end) != 0) {
            end++;
        }
        byte[] raw = new byte[end - start];
        buf.get(raw);
        if (buf.hasRemaining()) {
            buf.get(); // consume null terminator
        }
        int nextPos = start + paddedSize((end - start) + 1);
        buf.position(Math.min(limit, nextPos));
        return new String(raw, StandardCharsets.UTF_8);
    }
}
