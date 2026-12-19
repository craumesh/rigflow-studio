package com.ownProject.rigflow.editor.format;

import java.io.IOException;

/**
 * Minimal stream abstraction shared by {@link RfbReader} (RFB v2.0 chunks) and {@link SkeletonBinaryReader} (legacy
 * {@code .skel} streams) so both decode skeleton sections through {@link BinarySkeletonDecoder}.
 */
interface BinarySkeletonInput {
    byte readByte() throws IOException;

    boolean readBoolean() throws IOException;

    short readShort() throws IOException;

    int readInt() throws IOException;

    float readFloat() throws IOException;

    int readVarInt(boolean optimizePositive) throws IOException;

    /** Reads a string from the format's shared string table (may be null). */
    String readStringRef() throws IOException;

    /** Reads a section-level string: inline UTF-8 in legacy {@code .skel}, pooled string reference in {@code .rfb}. */
    String readString() throws IOException;

    /** Exact number of unread bytes left in the current chunk or stream. */
    int remainingBytes();
}
