package org.rigflow.editor.lib.lame;

import org.rigflow.editor.lib.mp3.Mp3MdctTables;
import org.rigflow.editor.lib.mp3.Mp3XingHeader;

public class LameFrameEncoder {
    public LamePsyModel psyModel;
    LameBitStream bitStream;
    Mp3XingHeader mp3XingHeader;
    LameQuantizePvt quantizePvt;
    private Mp3MdctTables mdct = new Mp3MdctTables();
}

