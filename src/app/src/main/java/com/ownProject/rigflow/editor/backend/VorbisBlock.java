package com.ownProject.rigflow.editor.backend;

import com.ownProject.rigflow.editor.lib.vorbis.AudioByteUtils;
import com.ownProject.rigflow.editor.lib.vorbis.OggPacket;
import com.ownProject.rigflow.editor.lib.vorbis.VorbisDspState;
import com.ownProject.rigflow.editor.lib.vorbis.VorbisInfo;
import com.ownProject.rigflow.editor.lib.vorbis.VorbisMappingFunc;

public final class VorbisBlock {
    public float[][] pcm = new float[0][];
    public AudioByteUtils bitReader = new AudioByteUtils();
    public int lastWindow;
    public int currentWindow;
    public int nextWindow;
    public int pcmEnd;
    public int mode;
    public int eofFlag;
    public long granulePos;
    public long sequence;
    public VorbisDspState dspState;
    public int glueBits;
    public int timeBits;
    public int floorBits;
    public int residueBits;

    public VorbisBlock(VorbisDspState dsp) {
        this.dspState = dsp;
        if (dsp.analysisMode != 0) {
            AudioByteUtils bitReader = this.bitReader;
            this.bitReader.buffer = new byte[256];
            bitReader.pointer = 0;
            bitReader.buffer[0] = 0;
            bitReader.storage = 256;
        }
    }

    public int clear() {
        if (this.dspState != null && this.dspState.analysisMode != 0) {
            this.bitReader.buffer = null;
        }
        return 0;
    }

    public int synthesis(OggPacket packet) {
        VorbisInfo info = this.dspState.info;
        this.bitReader.readInit(packet.packetBase, packet.packet, packet.bytes);
        if (this.bitReader.readBits(1) != 0) {
            return -1;
        }
        int modeIndex = this.bitReader.readBits(this.dspState.modeBits);
        if (modeIndex == -1) {
            return -1;
        }
        this.mode = modeIndex;
        this.currentWindow = info.modeParam[this.mode].blockFlag;
        if (this.currentWindow != 0) {
            this.lastWindow = this.bitReader.readBits(1);
            this.nextWindow = this.bitReader.readBits(1);
            if (this.nextWindow == -1) {
                return -1;
            }
        } else {
            this.lastWindow = 0;
            this.nextWindow = 0;
        }
        this.granulePos = packet.granulePos;
        this.sequence = packet.packetNo - 3L;
        this.eofFlag = packet.endOfStream;
        this.pcmEnd = info.blockSizes[this.currentWindow];
        if (this.pcm.length < info.channels) {
            this.pcm = new float[info.channels][];
        }
        int channel = 0;
        while (channel < info.channels) {
            if (this.pcm[channel] == null || this.pcm[channel].length < this.pcmEnd) {
                this.pcm[channel] = new float[this.pcmEnd];
            } else {
                modeIndex = 0;
                while (modeIndex < this.pcmEnd) {
                    this.pcm[channel][modeIndex] = 0.0f;
                    ++modeIndex;
                }
            }
            ++channel;
        }
        modeIndex = info.mapType[info.modeParam[this.mode].mapping];
        return VorbisMappingFunc.mappingFunctions[modeIndex].inverse(this, this.dspState.modes[this.mode]);
    }
}

