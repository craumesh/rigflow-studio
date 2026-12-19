package com.ownProject.rigflow.editor.lib.mp3;

class Mp3Layer1Subband extends Mp3Subband {
    public static final float[] tableFactor = new float[]{0.0f, 0.6666667f, 0.2857143f, 0.13333334f, 0.06451613f, 0.031746034f, 0.015748031f, 0.007843138f, 0.0039138943f, 0.0019550342f, 9.770396E-4f, 4.884005E-4f, 2.4417043E-4f, 1.2207776E-4f, 6.103702E-5f};
    public static final float[] tableOffset = new float[]{0.0f, -0.6666667f, -0.85714287f, -0.93333334f, -0.9677419f, -0.984127f, -0.992126f, -0.99607843f, -0.99804306f, -0.9990225f, -0.9995115f, -0.9997558f, -0.9998779f, -0.99993896f, -0.9999695f};
    protected int subbandNumber;
    private int sampleNumber;
    protected int allocation;
    protected float scaleFactor;
    protected int sampleLength;
    protected float sample;
    protected float factor;
    protected float offset;

    public Mp3Layer1Subband(int number) {
        this.subbandNumber = number;
        this.sampleNumber = 0;
    }

    public void readAllocation(Mp3Bitstream mp3Bitstream, Mp3FrameHeader mp3FrameHeader, Mp3Crc16 crc) throws Mp3DecoderException {
        this.allocation = mp3Bitstream.getBits(4);
        if (this.allocation == 15) {
            throw new Mp3DecoderException(514, null);
        }
        if (crc != null) {
            crc.addBits(this.allocation, 4);
        }
        if (this.allocation != 0) {
            this.sampleLength = this.allocation + 1;
            this.factor = tableFactor[this.allocation];
            this.offset = tableOffset[this.allocation];
        }
    }

    public void readScaleFactor(Mp3Bitstream mp3Bitstream, Mp3FrameHeader mp3FrameHeader) {
        if (this.allocation != 0) {
            this.scaleFactor = Mp3Layer1FrameDecoder.scaleFactors[mp3Bitstream.getBits(6)];
        }
    }

    public boolean readSampleData(Mp3Bitstream mp3Bitstream) {
        if (this.allocation != 0) {
            this.sample = mp3Bitstream.getBits(this.sampleLength);
        }
        if (++this.sampleNumber == 12) {
            this.sampleNumber = 0;
            return true;
        }
        return false;
    }

    public boolean putNextSample(int channels, SerializedFieldDictionary leftFilter, SerializedFieldDictionary rightFilter) {
        if (this.allocation != 0 && channels != 2) {
            float requantized = (this.sample * this.factor + this.offset) * this.scaleFactor;
            int subband = this.subbandNumber;
            leftFilter.samples[subband] = requantized;
        }
        return true;
    }
}

