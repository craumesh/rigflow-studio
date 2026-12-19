package com.ownProject.rigflow.editor.lib.mp3;

abstract class Mp3Subband {
    public abstract void readAllocation(Mp3Bitstream mp3Bitstream, Mp3FrameHeader mp3FrameHeader, Mp3Crc16 crc) throws Mp3DecoderException;

    public abstract void readScaleFactor(Mp3Bitstream mp3Bitstream, Mp3FrameHeader mp3FrameHeader);

    public abstract boolean readSampleData(Mp3Bitstream mp3Bitstream);

    public abstract boolean putNextSample(int channels, SerializedFieldDictionary leftFilter, SerializedFieldDictionary rightFilter);
}

