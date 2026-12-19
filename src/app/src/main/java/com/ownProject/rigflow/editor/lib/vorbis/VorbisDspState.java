package com.ownProject.rigflow.editor.lib.vorbis;
import com.ownProject.rigflow.editor.backend.VorbisBlock;

public final class VorbisDspState {
    public int analysisMode;
    public VorbisInfo info;
    public int modeBits;
    public float[][] pcm;
    public int pcmStorage;
    public int pcmCurrent;
    public int pcmReturned;
    public int lastWindow;
    public int currentWindow;
    public int centerWindow;
    public long granulePos;
    public long sequence;
    private long glueBits;
    private long timeBits;
    private long floorBits;
    private long residueBits;
    public float[][][][][] windows;
    public Object[][] transforms = new Object[2][];
    public VorbisCodeBook[] fullBooks;
    public Object[] modes;

    public VorbisDspState() {
        this.windows = new float[2][][][][];
        this.windows[0] = new float[2][][][];
        this.windows[0][0] = new float[2][][];
        this.windows[0][1] = new float[2][][];
        this.windows[0][0][0] = new float[2][];
        this.windows[0][0][1] = new float[2][];
        this.windows[0][1][0] = new float[2][];
        this.windows[0][1][1] = new float[2][];
        this.windows[1] = new float[2][][][];
        this.windows[1][0] = new float[2][][];
        this.windows[1][1] = new float[2][][];
        this.windows[1][0][0] = new float[2][];
        this.windows[1][0][1] = new float[2][];
        this.windows[1][1][0] = new float[2][];
        this.windows[1][1][1] = new float[2][];
    }

    public static float[] computeWindow(int windowType, int windowSize, int leftSize, int rightSize) {
        float[] window = new float[windowSize];
        if (windowType != 0) {
            return null;
        }
        int leftBegin = windowSize / 4 - leftSize / 2;
        int rightBegin = windowSize - windowSize / 4 - rightSize / 2;
        for (int i = 0; i < leftSize; ++i) {
            float leftValue = (float)((i + 0.5) / leftSize * 3.1415927410125732 / 2.0);
            leftValue = (float)Math.sin(leftValue);
            leftValue *= leftValue;
            leftValue = (float)(leftValue * 1.5707963705062866);
            window[i + leftBegin] = (float)Math.sin(leftValue);
        }
        for (int i = leftBegin + leftSize; i < rightBegin; ++i) {
            window[i] = 1.0f;
        }
        for (int i = 0; i < rightSize; ++i) {
            float rightValue = (float)(((rightSize - i) - 0.5) / rightSize * 3.1415927410125732 / 2.0);
            rightValue = (float)Math.sin(rightValue);
            rightValue *= rightValue;
            rightValue = (float)(rightValue * 1.5707963705062866);
            window[i + rightBegin] = (float)Math.sin(rightValue);
        }
        return window;
    }

    public int synthesisBlockIn(VorbisBlock block) {
        int blockSize;
        int newCenter;
        if (this.centerWindow > this.info.blockSizes[1] / 2 && this.pcmReturned > 8192) {
            blockSize = this.centerWindow - this.info.blockSizes[1] / 2;
            blockSize = this.pcmReturned < blockSize ? this.pcmReturned : blockSize;
            this.pcmCurrent -= blockSize;
            this.centerWindow -= blockSize;
            this.pcmReturned -= blockSize;
            if (blockSize != 0) {
                newCenter = 0;
                while (newCenter < this.info.channels) {
                    float[] channelPcm = this.pcm[newCenter];
                    System.arraycopy(channelPcm, blockSize, channelPcm, 0, this.pcmCurrent);
                    ++newCenter;
                }
            }
        }
        this.lastWindow = this.currentWindow;
        this.currentWindow = block.currentWindow;
        this.glueBits += (long)block.glueBits;
        this.timeBits += (long)block.timeBits;
        this.floorBits += (long)block.floorBits;
        this.residueBits += (long)block.residueBits;
        if (this.sequence + 1L != block.sequence) {
            this.granulePos = -1L;
        }
        this.sequence = block.sequence;
        blockSize = this.info.blockSizes[this.currentWindow];
        newCenter = this.centerWindow + this.info.blockSizes[this.lastWindow] / 4 + blockSize / 4;
        int beginWindow = newCenter - blockSize / 2;
        int endWindow = beginWindow + blockSize;
        int beginSlope = 0;
        int endSlope = 0;
        int channel;
        if (endWindow > this.pcmStorage) {
            this.pcmStorage = endWindow + this.info.blockSizes[1];
            channel = 0;
            while (channel < this.info.channels) {
                float[] grownPcm = new float[this.pcmStorage];
                System.arraycopy(this.pcm[channel], 0, grownPcm, 0, this.pcm[channel].length);
                this.pcm[channel] = grownPcm;
                ++channel;
            }
        }
        switch (this.currentWindow) {
            case 0:
                beginSlope = 0;
                endSlope = this.info.blockSizes[0] / 2;
                break;
            case 1:
                beginSlope = this.info.blockSizes[1] / 4 - this.info.blockSizes[this.lastWindow] / 4;
                endSlope = beginSlope + this.info.blockSizes[this.lastWindow] / 2;
        }
        channel = 0;
        while (channel < this.info.channels) {
            int sample = beginSlope;
            while (sample < endSlope) {
                float[] targetPcm = this.pcm[channel];
                int targetIndex = beginWindow + sample;
                targetPcm[targetIndex] = targetPcm[targetIndex] + block.pcm[channel][sample];
                ++sample;
            }
            while (sample < blockSize) {
                this.pcm[channel][beginWindow + sample] = block.pcm[channel][sample];
                ++sample;
            }
            ++channel;
        }
        if (this.granulePos == -1L) {
            this.granulePos = block.granulePos;
        } else {
            this.granulePos += (long)(newCenter - this.centerWindow);
            if (block.granulePos != -1L && this.granulePos != block.granulePos) {
                if (this.granulePos > block.granulePos && block.eofFlag != 0) {
                    newCenter = (int)(newCenter - (this.granulePos - block.granulePos));
                }
                this.granulePos = block.granulePos;
            }
        }
        this.centerWindow = newCenter;
        this.pcmCurrent = endWindow;
        if (block.eofFlag != 0) {
        }
        return 0;
    }

    public int synthesisPcmOut(float[][][] pcmOut, int[] indices) {
        if (this.pcmReturned < this.centerWindow) {
            if (pcmOut != null) {
                int channel = 0;
                while (channel < this.info.channels) {
                    indices[channel] = this.pcmReturned;
                    ++channel;
                }
                pcmOut[0] = this.pcm;
            }
            return this.centerWindow - this.pcmReturned;
        }
        return 0;
    }

    public int synthesisRead(int samples) {
        if (samples != 0 && this.pcmReturned + samples > this.centerWindow) {
            return -1;
        }
        this.pcmReturned += samples;
        return 0;
    }
}

