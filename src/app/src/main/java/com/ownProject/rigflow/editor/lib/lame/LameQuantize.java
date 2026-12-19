package com.ownProject.rigflow.editor.lib.lame;

import com.ownProject.rigflow.editor.lib.mp3.Mp3VbrQuantize;

public class LameQuantize {
    LameBitStream bitStream;
    LameReservoir reservoir;
    LameQuantizePvt quantizePvt;
    Mp3VbrQuantize vbrQuantize = new Mp3VbrQuantize();
    LameHuffmanBitCounter huffmanBitCounter;
}

