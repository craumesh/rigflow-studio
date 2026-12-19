package com.ownProject.rigflow.editor.lib.lame;

import com.ownProject.rigflow.editor.lib.mp3.Mp3StreamInfo;
import java.nio.ByteOrder;

public final class LameParseOptions {
    public boolean swapBytes = false;
    public int silentLevel;
    public boolean inSigned = true;
    public ByteOrder byteOrder = ByteOrder.LITTLE_ENDIAN;
    public int inBitWidth = 16;
    LameId3Tag id3Tag;
    LamePresets presets;
    private LameVersion version = new LameVersion();
    public int inputFormat;
    public Mp3StreamInfo mp3InputData = new Mp3StreamInfo();

    static {
    }
}

