package com.ownProject.rigflow.editor.lib.mp3;

final class Mp3Layer2StereoSubband extends Mp3Layer2Subband {
    private int channel2Allocation;
    private int channel2Scfsi;
    private float channel2ScaleFactor1;
    private float channel2ScaleFactor2;
    private float channel2ScaleFactor3;
    private int[] channel2CodeLength = new int[]{0};
    private float[] channel2Factor = new float[]{0.0f};
    private float[] channel2Samples;
    private float[] channel2RequantC = new float[]{0.0f};
    private float[] channel2RequantD = new float[]{0.0f};

    public Mp3Layer2StereoSubband(int number) {
        super(number);
        this.channel2Samples = new float[3];
    }

    public void readAllocation(Mp3Bitstream mp3Bitstream, Mp3FrameHeader mp3FrameHeader, Mp3Crc16 crc) {
        int allocationLength = this.getAllocationLength(mp3FrameHeader);
        this.allocation = mp3Bitstream.getBits(allocationLength);
        this.channel2Allocation = mp3Bitstream.getBits(allocationLength);
        if (crc != null) {
            crc.addBits(this.allocation, allocationLength);
            crc.addBits(this.channel2Allocation, allocationLength);
        }
    }

    public void readScaleFactorSelection(Mp3Bitstream mp3Bitstream, Mp3Crc16 crc) {
        if (this.allocation != 0) {
            this.scfsi = mp3Bitstream.getBits(2);
            if (crc != null) {
                crc.addBits(this.scfsi, 2);
            }
        }
        if (this.channel2Allocation != 0) {
            this.channel2Scfsi = mp3Bitstream.getBits(2);
            if (crc != null) {
                crc.addBits(this.channel2Scfsi, 2);
            }
        }
    }

    public void readScaleFactor(Mp3Bitstream mp3Bitstream, Mp3FrameHeader mp3FrameHeader) {
        super.readScaleFactor(mp3Bitstream, mp3FrameHeader);
        if (this.channel2Allocation != 0) {
            switch (this.channel2Scfsi) {
                case 0:
                    this.channel2ScaleFactor1 = Mp3Layer1FrameDecoder.scaleFactors[mp3Bitstream.getBits(6)];
                    this.channel2ScaleFactor2 = Mp3Layer1FrameDecoder.scaleFactors[mp3Bitstream.getBits(6)];
                    this.channel2ScaleFactor3 = Mp3Layer1FrameDecoder.scaleFactors[mp3Bitstream.getBits(6)];
                    break;
                case 1:
                    this.channel2ScaleFactor1 = this.channel2ScaleFactor2 = Mp3Layer1FrameDecoder.scaleFactors[mp3Bitstream.getBits(6)];
                    this.channel2ScaleFactor3 = Mp3Layer1FrameDecoder.scaleFactors[mp3Bitstream.getBits(6)];
                    break;
                case 2:
                    this.channel2ScaleFactor2 = this.channel2ScaleFactor3 = Mp3Layer1FrameDecoder.scaleFactors[mp3Bitstream.getBits(6)];
                    this.channel2ScaleFactor1 = this.channel2ScaleFactor2;
                    break;
                case 3:
                    this.channel2ScaleFactor1 = Mp3Layer1FrameDecoder.scaleFactors[mp3Bitstream.getBits(6)];
                    this.channel2ScaleFactor2 = this.channel2ScaleFactor3 = Mp3Layer1FrameDecoder.scaleFactors[mp3Bitstream.getBits(6)];
            }
            this.prepareSampleReading(mp3FrameHeader, this.channel2Allocation, 1, this.channel2Factor, this.channel2CodeLength, this.channel2RequantC, this.channel2RequantD);
        }
    }

    public boolean readSampleData(Mp3Bitstream mp3Bitstream) {
        boolean ready = super.readSampleData(mp3Bitstream);
        if (this.channel2Allocation != 0) {
            if (this.groupingTable[1] != null) {
                int sampleCode = mp3Bitstream.getBits(this.channel2CodeLength[0]);
                sampleCode += sampleCode << 1;
                float[] target = this.channel2Samples;
                float[] groupingRow = this.groupingTable[1];
                int targetIndex = 0;
                target[targetIndex] = groupingRow[sampleCode];
                target[++targetIndex] = groupingRow[++sampleCode];
                target[++targetIndex] = groupingRow[++sampleCode];
            } else {
                this.channel2Samples[0] = (float)((double)((float)mp3Bitstream.getBits(this.channel2CodeLength[0]) * this.channel2Factor[0]) - 1.0);
                this.channel2Samples[1] = (float)((double)((float)mp3Bitstream.getBits(this.channel2CodeLength[0]) * this.channel2Factor[0]) - 1.0);
                this.channel2Samples[2] = (float)((double)((float)mp3Bitstream.getBits(this.channel2CodeLength[0]) * this.channel2Factor[0]) - 1.0);
            }
        }
        return ready;
    }

    public boolean putNextSample(int channels, SerializedFieldDictionary leftFilter, SerializedFieldDictionary rightFilter) {
        boolean ready = super.putNextSample(channels, leftFilter, rightFilter);
        if (this.channel2Allocation != 0 && channels != 1) {
            float sample = this.channel2Samples[(this.sampleNumber - 1)];
            if (this.groupingTable[1] == null) {
                sample = (sample + this.channel2RequantD[0]) * this.channel2RequantC[0];
            }
            if (this.groupNumber <= 4) {
                sample *= this.channel2ScaleFactor1;
            } else if (this.groupNumber <= 8) {
                sample *= this.channel2ScaleFactor2;
            } else {
                sample *= this.channel2ScaleFactor3;
            }
            if (channels == 0) {
                rightFilter.samples[this.subbandNumber] = sample;
            } else {
                leftFilter.samples[this.subbandNumber] = sample;
            }
        }
        return ready;
    }
}

