package com.ownProject.rigflow.editor.lib.mp3;

public final class Mp3AlbumArtMimeType {
    private static final int NONE = 1;
    public static final int JPEG = 2;
    public static final int PNG = 3;
    public static final int GIF = 4;
    private static final int[] VALUES = new int[]{NONE, JPEG, PNG, GIF};

    public static int[] values() {
        return VALUES.clone();
    }
}

