package com.ownProject.rigflow.editor.lib.mp3;

final class Mp3Layer1StereoSubband extends Mp3Layer1Subband {
    private int channel2Allocation;
    private float channel2ScaleFactor;
    private int channel2SampleLength;
    private float channel2Sample;
    private float channel2Factor;
    private float channel2Offset;

    public Mp3Layer1StereoSubband(int number) {
        super(number);
    }

    public void readAllocation(Mp3Bitstream mp3Bitstream, Mp3FrameHeader mp3FrameHeader, Mp3Crc16 crc) throws Mp3DecoderException {
        this.allocation = mp3Bitstream.getBits(4);
        this.channel2Allocation = mp3Bitstream.getBits(4);
        if (crc != null) {
            crc.addBits(this.allocation, 4);
            crc.addBits(this.channel2Allocation, 4);
        }
        if (this.allocation != 0) {
            this.sampleLength = this.allocation + 1;
            this.factor = tableFactor[this.allocation];
            this.offset = (int)tableOffset[this.allocation];
        }
        if (this.channel2Allocation != 0) {
            this.channel2SampleLength = this.channel2Allocation + 1;
            this.channel2Factor = tableFactor[this.channel2Allocation];
            this.channel2Offset = tableOffset[this.channel2Allocation];
        }
    }

    public void readScaleFactor(Mp3Bitstream mp3Bitstream, Mp3FrameHeader mp3FrameHeader) {
        if (this.allocation != 0) {
            this.scaleFactor = Mp3Layer1FrameDecoder.scaleFactors[mp3Bitstream.getBits(6)];
        }
        if (this.channel2Allocation != 0) {
            this.channel2ScaleFactor = Mp3Layer1FrameDecoder.scaleFactors[mp3Bitstream.getBits(6)];
        }
    }

    public boolean readSampleData(Mp3Bitstream mp3Bitstream) {
        boolean ready = super.readSampleData(mp3Bitstream);
        if (this.channel2Allocation != 0) {
            this.channel2Sample = mp3Bitstream.getBits(this.channel2SampleLength);
        }
        return ready;
    }

    public boolean putNextSample(int channels, SerializedFieldDictionary leftFilter, SerializedFieldDictionary rightFilter) {
        super.putNextSample(channels, leftFilter, rightFilter);
        if (this.channel2Allocation != 0 && channels != 1) {
            float requantized = (this.channel2Sample * this.channel2Factor + this.channel2Offset) * this.channel2ScaleFactor;
            if (channels == 0) {
                int rightSubband = this.subbandNumber;
                rightFilter.samples[rightSubband] = requantized;
            } else {
                int leftSubband = this.subbandNumber;
                leftFilter.samples[leftSubband] = requantized;
            }
        }
        return true;
    }
}

