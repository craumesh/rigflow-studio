package com.ownProject.rigflow.editor.lib.mp3;

import java.util.ArrayList;

public final class Mp3MpglibState {
    ArrayList<Mp3InputChunk> chunks;
    boolean vbrHeader;
    int numFrames;
    int encDelay;
    int encPadding;
    boolean headerParsed;
    boolean sideParsed;
    boolean dataParsed;
    boolean freeFormat;
    boolean oldFreeFormat;
    int bsize;
    int frameSize;
    int ssize;
    int dsize;
    int fsizeOld;
    int fsizeOldNoPadding;
    Mp3FrameParams frame = new Mp3FrameParams();
    byte[][] bsspace = new byte[2][3904];
    float[][][] hybridBlock = new float[2][2][576];
    int[] hybridBlc = new int[2];
    long header;
    int bsnum;
    float[][][] synthBuffs = new float[2][2][272];
    int synthBo;
    boolean syncBitstream;
    int bitIndex;
    byte[] wordPointer;
    int wordPointerPos;
    Mp3FrameAnalyzerData plotData;
}

