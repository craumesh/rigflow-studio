package com.ownProject.rigflow.editor.lib.media;

import java.nio.charset.StandardCharsets;

public final class FourCc {
    public static String fourCcToString(int code) {
        byte[] bytes = new byte[4];
        bytes[0] = (byte)(code >>> 24);
        bytes[1] = (byte)(code >>> 16);
        bytes[2] = (byte)(code >>> 8);
        bytes[3] = (byte)code;
        return new String(bytes, StandardCharsets.US_ASCII);
    }
}

