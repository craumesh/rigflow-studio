package com.ownProject.rigflow.editor.lib.mp3;

public final class Mp3PcmSampleBuffer {
    Float replayGainScale;
    private int channels;
    public byte[] buffer;
    private int[] channelPointers;
    private boolean isBigEndian;

    public Mp3PcmSampleBuffer(int channelCount, boolean bigEndian) {
        this.channels = channelCount;
        this.isBigEndian = bigEndian;
        this.buffer = new byte[channelCount * 2304];
        this.channelPointers = new int[channelCount];
        this.reset();
    }

    void append(int channel, short sample) {
        byte firstByte;
        byte secondByte;
        if (this.isBigEndian) {
            firstByte = (byte)(sample >>> 8);
            secondByte = (byte)sample;
        } else {
            firstByte = (byte)sample;
            secondByte = (byte)(sample >>> 8);
        }
        this.buffer[this.channelPointers[channel]] = firstByte;
        this.buffer[this.channelPointers[channel] + 1] = secondByte;
        this.channelPointers[channel] = this.channelPointers[channel] + (this.channels << 1);
    }

    public int reset() {
        int position;
        int channel;
        try {
            position = this.channels - 1;
            position = this.channelPointers[position] - (position << 1);
            channel = 0;
        }
        catch (Throwable e) {
            int nextChannel = 0;
            while (nextChannel < this.channels) {
                int resetChannel = nextChannel++;
                this.channelPointers[resetChannel] = resetChannel << 1;
            }
            throw e;
        }
        while (channel < this.channels) {
            int currentChannel = channel++;
            this.channelPointers[currentChannel] = currentChannel << 1;
        }
        return position;
    }

     short clip(float sample) {
        return (sample > 32767.0f ? Short.MAX_VALUE : (sample < -32768.0f ? Short.MIN_VALUE : (short)sample));
    }
}

