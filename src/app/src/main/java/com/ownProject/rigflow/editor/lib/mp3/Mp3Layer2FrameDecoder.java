package com.ownProject.rigflow.editor.lib.mp3;

public final class Mp3Layer2FrameDecoder extends Mp3Layer1FrameDecoder implements Mp3LayerFrameDecoder {
    protected void createSubbands() {
        if (this.mode == 3) {
            for (int j = 0; j < this.subbandCount; ++j) {
                this.subbands[j] = new Mp3Layer2Subband(j);
            }
        } else if (this.mode == 1) {
            int subband = 0;
            while (subband < this.mp3FrameHeader.intensityStereoBound) {
                this.subbands[subband] = new Mp3Layer2StereoSubband(subband);
                ++subband;
            }
            while (subband < this.subbandCount) {
                this.subbands[subband] = new Mp3Layer2Subband(subband) {
                    private int channel2Scfsi;
                    private float channel2ScaleFactor1;
                    private float channel2ScaleFactor2;
                    private float channel2ScaleFactor3;

                    public void readAllocation(Mp3Bitstream mp3Bitstream, Mp3FrameHeader mp3FrameHeader, Mp3Crc16 crc) {
                        super.readAllocation(mp3Bitstream, mp3FrameHeader, crc);
                    }

                    public void readScaleFactorSelection(Mp3Bitstream mp3Bitstream, Mp3Crc16 crc) {
                        if (this.allocation != 0) {
                            this.scfsi = mp3Bitstream.getBits(2);
                            this.channel2Scfsi = mp3Bitstream.getBits(2);
                            if (crc != null) {
                                crc.addBits(this.scfsi, 2);
                                crc.addBits(this.channel2Scfsi, 2);
                            }
                        }
                    }

                    public void readScaleFactor(Mp3Bitstream mp3Bitstream, Mp3FrameHeader mp3FrameHeader) {
                        if (this.allocation != 0) {
                            super.readScaleFactor(mp3Bitstream, mp3FrameHeader);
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
                                    this.channel2ScaleFactor1 = this.channel2ScaleFactor2 = this.channel2ScaleFactor3 = Mp3Layer1FrameDecoder.scaleFactors[mp3Bitstream.getBits(6)];
                                    break;
                                case 3:
                                    this.channel2ScaleFactor1 = Mp3Layer1FrameDecoder.scaleFactors[mp3Bitstream.getBits(6)];
                                    this.channel2ScaleFactor2 = this.channel2ScaleFactor3 = Mp3Layer1FrameDecoder.scaleFactors[mp3Bitstream.getBits(6)];
                            }
                        }
                    }

                    public boolean readSampleData(Mp3Bitstream mp3Bitstream) {
                        return super.readSampleData(mp3Bitstream);
                    }

                    public boolean putNextSample(int channels, SerializedFieldDictionary leftFilter, SerializedFieldDictionary rightFilter) {
                        if (this.allocation != 0) {
                            float sample = this.samples[this.sampleNumber];
                            if (this.groupingTable[0] == null) {
                                sample = (sample + this.requantD[0]) * this.requantC[0];
                            }
                            if (channels == 0) {
                                float rightSample = sample;
                                if (this.groupNumber <= 4) {
                                    sample *= this.scaleFactor1;
                                    rightSample *= this.channel2ScaleFactor1;
                                } else if (this.groupNumber <= 8) {
                                    sample *= this.scaleFactor2;
                                    rightSample *= this.channel2ScaleFactor2;
                                } else {
                                    sample *= this.scaleFactor3;
                                    rightSample *= this.channel2ScaleFactor3;
                                }
                                leftFilter.samples[this.subbandNumber] = sample;
                                rightFilter.samples[this.subbandNumber] = rightSample;
                            } else if (channels == 1) {
                                if (this.groupNumber <= 4) {
                                    sample *= this.scaleFactor1;
                                } else if (this.groupNumber <= 8) {
                                    sample *= this.scaleFactor2;
                                } else {
                                    sample *= this.scaleFactor3;
                                }
                                leftFilter.samples[this.subbandNumber] = sample;
                            } else {
                                if (this.groupNumber <= 4) {
                                    sample *= this.channel2ScaleFactor1;
                                } else if (this.groupNumber <= 8) {
                                    sample *= this.channel2ScaleFactor2;
                                } else {
                                    sample *= this.channel2ScaleFactor3;
                                }
                                leftFilter.samples[this.subbandNumber] = sample;
                            }
                        }
                        return ++this.sampleNumber == 3;
                    }
                };
                ++subband;
            }
        } else {
            for (int j = 0; j < this.subbandCount; ++j) {
                this.subbands[j] = new Mp3Layer2StereoSubband(j);
            }
        }
    }

    protected void readScaleFactorSelection() {
        for (int j = 0; j < this.subbandCount; ++j) {
            ((Mp3Layer2Subband)this.subbands[j]).readScaleFactorSelection(this.mp3Bitstream, this.crc);
        }
    }
}

