package com.ownProject.rigflow.editor.lib.mp3;

public class Mp3Layer1FrameDecoder implements Mp3LayerFrameDecoder {
    protected Mp3Bitstream mp3Bitstream;
    protected Mp3FrameHeader mp3FrameHeader;
    private SerializedFieldDictionary leftFilter;
    private SerializedFieldDictionary rightFilter;
    private Mp3PcmSampleBuffer outputBuffer;
    private int whichChannels;
    protected int mode;
    protected int subbandCount;
    protected Mp3Subband[] subbands;
    protected Mp3Crc16 crc = new Mp3Crc16();
    static final float[] scaleFactors = new float[]{2.0f, 1.587401f, 1.2599211f, 1.0f, 0.7937005f, 0.62996054f, 0.5f, 0.39685026f, 0.31498027f, 0.25f, 0.19842513f, 0.15749013f, 0.125f, 0.099212565f, 0.07874507f, 0.0625f, 0.049606282f, 0.039372534f, 0.03125f, 0.024803141f, 0.019686267f, 0.015625f, 0.012401571f, 0.009843133f, 0.0078125f, 0.0062007853f, 0.0049215667f, 0.00390625f, 0.0031003926f, 0.0024607833f, 0.001953125f, 0.0015501963f, 0.0012303917f, 9.765625E-4f, 7.7509816E-4f, 6.1519584E-4f, 4.8828125E-4f, 3.8754908E-4f, 3.0759792E-4f, 2.4414062E-4f, 1.9377454E-4f, 1.5379896E-4f, 1.2207031E-4f, 9.688727E-5f, 7.689948E-5f, 6.1035156E-5f, 4.8443635E-5f, 3.844974E-5f, 3.0517578E-5f, 2.4221818E-5f, 1.922487E-5f, 1.5258789E-5f, 1.2110909E-5f, 9.612435E-6f, 7.6293945E-6f, 6.0554544E-6f, 4.8062175E-6f, 3.8146973E-6f, 3.0277272E-6f, 2.4031087E-6f, 1.9073486E-6f, 1.5138636E-6f, 1.2015544E-6f, 0.0f};

    public final void create(Mp3Bitstream stream, Mp3FrameHeader header, SerializedFieldDictionary leftChannelFilter, SerializedFieldDictionary rightChannelFilter, Mp3PcmSampleBuffer buffer, int channelSelection) {
        this.mp3Bitstream = stream;
        this.mp3FrameHeader = header;
        this.leftFilter = leftChannelFilter;
        this.rightFilter = rightChannelFilter;
        this.outputBuffer = buffer;
        this.whichChannels = channelSelection;
    }

    public final void decodeFrame() throws Mp3DecoderException {
        Mp3FrameHeader current = this.mp3FrameHeader;
        this.subbandCount = current.subbandCount;
        this.subbands = new Mp3Subband[32];
        Mp3FrameHeader header = this.mp3FrameHeader;
        this.mode = header.mode;
        this.createSubbands();
        int readReady;
        for (readReady = 0; readReady < this.subbandCount; ++readReady) {
            this.subbands[readReady].readAllocation(this.mp3Bitstream, this.mp3FrameHeader, this.crc);
        }
        this.readScaleFactorSelection();
        short writeReady;
        if (this.crc == null) {
            Mp3FrameHeader mp3FrameHeader = this.mp3FrameHeader;
            Mp3Crc16 headerCrc = mp3FrameHeader.crc;
            writeReady = headerCrc.crc;
            headerCrc.crc = (short)-1;
            if (mp3FrameHeader.checksum != writeReady) return;
        }
        for (readReady = 0; readReady < this.subbandCount; ++readReady) {
            this.subbands[readReady].readScaleFactor(this.mp3Bitstream, this.mp3FrameHeader);
        }
        readReady = 0;
        writeReady = 0;
        header = this.mp3FrameHeader;
        int frameMode = header.mode;
        do {
            int subband;
            for (subband = 0; subband < this.subbandCount; ++subband) {
                readReady = this.subbands[subband].readSampleData(this.mp3Bitstream) ? 1 : 0;
            }
            do {
                for (subband = 0; subband < this.subbandCount; ++subband) {
                    writeReady = (short)(this.subbands[subband].putNextSample(this.whichChannels, this.leftFilter, this.rightFilter) ? 1 : 0);
                }
                this.leftFilter.calculatePcmSamples(this.outputBuffer);
                if (this.whichChannels != 0 || frameMode == 3) continue;
                this.rightFilter.calculatePcmSamples(this.outputBuffer);
            } while (writeReady == 0);
        } while (readReady == 0);
    }

    protected void createSubbands() {
        if (this.mode == 3) {
            for (int j = 0; j < this.subbandCount; ++j) {
                this.subbands[j] = new Mp3Layer1Subband(j);
            }
        } else if (this.mode == 1) {
            int subband = 0;
            while (subband < this.mp3FrameHeader.intensityStereoBound) {
                this.subbands[subband] = new Mp3Layer1StereoSubband(subband);
                ++subband;
            }
            while (subband < this.subbandCount) {
                this.subbands[subband] = new Mp3Layer1Subband(subband) {
                    private float channel2ScaleFactor;

                    public void readAllocation(Mp3Bitstream mp3Bitstream, Mp3FrameHeader mp3FrameHeader, Mp3Crc16 crc) throws Mp3DecoderException {
                        super.readAllocation(mp3Bitstream, mp3FrameHeader, crc);
                    }

                    public void readScaleFactor(Mp3Bitstream mp3Bitstream, Mp3FrameHeader mp3FrameHeader) {
                        if (this.allocation != 0) {
                            this.scaleFactor = Mp3Layer1FrameDecoder.scaleFactors[mp3Bitstream.getBits(6)];
                            this.channel2ScaleFactor = Mp3Layer1FrameDecoder.scaleFactors[mp3Bitstream.getBits(6)];
                        }
                    }

                    public boolean readSampleData(Mp3Bitstream mp3Bitstream) {
                        return super.readSampleData(mp3Bitstream);
                    }

                    public boolean putNextSample(int channels, SerializedFieldDictionary leftFilter, SerializedFieldDictionary rightFilter) {
                        if (this.allocation != 0) {
                            this.sample = this.sample * this.factor + this.offset;
                            if (channels == 0) {
                                float leftSample = this.sample * this.scaleFactor;
                                float rightSample = this.sample * this.channel2ScaleFactor;
                                int subband = this.subbandNumber;
                                float outputSample = leftSample;
                                SerializedFieldDictionary filter = leftFilter;
                                filter.samples[subband] = outputSample;
                                subband = this.subbandNumber;
                                outputSample = rightSample;
                                filter = rightFilter;
                                filter.samples[subband] = outputSample;
                            } else if (channels == 1) {
                                float leftOnlySample = this.sample * this.scaleFactor;
                                int leftSubband = this.subbandNumber;
                                leftFilter.samples[leftSubband] = leftOnlySample;
                            } else {
                                float rightOnlySample = this.sample * this.channel2ScaleFactor;
                                int rightSubband = this.subbandNumber;
                                leftFilter.samples[rightSubband] = rightOnlySample;
                            }
                        }
                        return true;
                    }
                };
                ++subband;
            }
        } else {
            for (int j = 0; j < this.subbandCount; ++j) {
                this.subbands[j] = new Mp3Layer1StereoSubband(j);
            }
        }
    }

    protected void readScaleFactorSelection() {
    }
}

