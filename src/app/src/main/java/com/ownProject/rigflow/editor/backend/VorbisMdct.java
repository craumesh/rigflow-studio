package com.ownProject.rigflow.editor.backend;

public final class VorbisMdct {
    private int size;
    private int log2Size;
    private float[] trig;
    private int[] bitReverse;
    private float scale;
    private float[] bufferX = new float[1024];
    private float[] bufferW = new float[1024];

    public void init(int sampleCount) {
        this.bitReverse = new int[sampleCount / 4];
        this.trig = new float[sampleCount + sampleCount / 4];
        int aEven = sampleCount >>> 1;
        this.log2Size = (int)Math.rint(Math.log(sampleCount) / Math.log(2.0));
        this.size = sampleCount;
        aEven = 0;
        int aOdd = 1;
        int bEven = aEven + sampleCount / 2;
        int bOdd = bEven + 1;
        int cEven = bEven + sampleCount / 2;
        int cOdd = cEven + 1;
        int index = 0;
        while (index < sampleCount / 4) {
            this.trig[aEven + (index << 1)] = (float)Math.cos(Math.PI / sampleCount * (4 * index));
            this.trig[aOdd + (index << 1)] = (float)(-Math.sin(Math.PI / sampleCount * (4 * index)));
            this.trig[bEven + (index << 1)] = (float)Math.cos(Math.PI / (2 * sampleCount) * (2 * index + 1));
            this.trig[bOdd + (index << 1)] = (float)Math.sin(Math.PI / (2 * sampleCount) * (2 * index + 1));
            ++index;
        }
        aEven = 0;
        while (aEven < sampleCount / 8) {
            this.trig[cEven + (aEven << 1)] = (float)Math.cos(Math.PI / sampleCount * (4 * aEven + 2));
            this.trig[cOdd + (aEven << 1)] = (float)(-Math.sin(Math.PI / sampleCount * (4 * aEven + 2)));
            ++aEven;
        }
        aEven = (1 << this.log2Size - 1) - 1;
        aOdd = 1 << this.log2Size - 2;
        bEven = 0;
        while (bEven < sampleCount / 8) {
            bOdd = 0;
            cEven = 0;
            while (aOdd >>> cEven != 0) {
                if ((aOdd >>> cEven & bEven) != 0) {
                    bOdd |= 1 << cEven;
                }
                ++cEven;
            }
            this.bitReverse[bEven << 1] = ~bOdd & aEven;
            this.bitReverse[(bEven << 1) + 1] = bOdd;
            ++bEven;
        }
        this.scale = 4.0f / sampleCount;
    }

    public synchronized void backward(float[] input, float[] output) {
        if (this.bufferX.length < this.size / 2) {
            this.bufferX = new float[this.size / 2];
        }
        if (this.bufferW.length < this.size / 2) {
            this.bufferW = new float[this.size / 2];
        }
        float[] workX = this.bufferX;
        float[] workW = this.bufferW;
        int halfSize = this.size >>> 1;
        int quarterSize = this.size >>> 2;
        int eighthSize = this.size >>> 3;
        int inOffset = 1;
        int xOffset = 0;
        int trigOffset = halfSize;
        int pos = 0;
        while (pos < eighthSize) {
            workX[xOffset++] = -input[inOffset + 2] * this.trig[(trigOffset -= 2) + 1] - input[inOffset] * this.trig[trigOffset];
            workX[xOffset++] = input[inOffset] * this.trig[trigOffset + 1] - input[inOffset + 2] * this.trig[trigOffset];
            inOffset += 4;
            ++pos;
        }
        inOffset = halfSize - 4;
        pos = 0;
        while (pos < eighthSize) {
            workX[xOffset++] = input[inOffset] * this.trig[(trigOffset -= 2) + 1] + input[inOffset + 2] * this.trig[trigOffset];
            workX[xOffset++] = input[inOffset] * this.trig[trigOffset] - input[inOffset + 2] * this.trig[trigOffset + 1];
            inOffset -= 4;
            ++pos;
        }
        trigOffset = eighthSize;
        xOffset = quarterSize;
        inOffset = halfSize;
        eighthSize = this.size;
        pos = xOffset;
        int posB = 0;
        int halfOffset = xOffset;
        int trigIndex = inOffset;
        int index = 0;
        while (index < xOffset) {
            float firstDiff = workX[pos] - workX[posB];
            workW[halfOffset + index] = workX[pos++] + workX[posB++];
            float secondDiff = workX[pos] - workX[posB];
            workW[index++] = firstDiff * this.trig[trigIndex -= 4] + secondDiff * this.trig[trigIndex + 1];
            workW[index] = secondDiff * this.trig[trigIndex] - firstDiff * this.trig[trigIndex + 1];
            workW[halfOffset + index] = workX[pos++] + workX[posB++];
            ++index;
        }
        int stage = 0;
        int upperIndex;
        float oddDiff;
        float evenDiff;
        float trigB;
        float trigA;
        while (stage < this.log2Size - 3) {
            int stride = eighthSize >>> stage + 2;
            xOffset = 1 << stage + 3;
            pos = inOffset - 2;
            trigIndex = 0;
            index = 0;
            while (index < stride >>> 2) {
                upperIndex = pos;
                halfOffset = upperIndex - (stride >> 1);
                trigA = this.trig[trigIndex];
                trigB = this.trig[trigIndex + 1];
                pos -= 2;
                ++stride;
                int block = 0;
                while (block < 2 << stage) {
                    evenDiff = workW[upperIndex] - workW[halfOffset];
                    workX[upperIndex] = workW[upperIndex] + workW[halfOffset];
                    oddDiff = workW[++upperIndex] - workW[++halfOffset];
                    workX[upperIndex] = workW[upperIndex] + workW[halfOffset];
                    workX[halfOffset] = oddDiff * trigA - evenDiff * trigB;
                    workX[halfOffset - 1] = evenDiff * trigA + oddDiff * trigB;
                    upperIndex -= stride;
                    halfOffset -= stride;
                    ++block;
                }
                --stride;
                trigIndex += xOffset;
                ++index;
            }
            float[] swap = workW;
            workW = workX;
            workX = swap;
            ++stage;
        }
        stage = eighthSize;
        int bitIndex = 0;
        xOffset = 0;
        pos = inOffset - 1;
        int step = 0;
        while (step < trigOffset) {
            index = this.bitReverse[bitIndex++];
            upperIndex = this.bitReverse[bitIndex++];
            trigA = workW[index] - workW[upperIndex + 1];
            oddDiff = workW[index - 1] + workW[upperIndex];
            trigB = workW[index] + workW[upperIndex + 1];
            evenDiff = workW[index - 1] - workW[upperIndex];
            float prodA = trigA * this.trig[stage];
            float prodB = oddDiff * this.trig[stage++];
            float prodC = trigA * this.trig[stage];
            float prodD = oddDiff * this.trig[stage++];
            workX[xOffset++] = (trigB + prodC + prodB) * 0.5f;
            workX[pos--] = (-evenDiff + prodD - prodA) * 0.5f;
            workX[xOffset++] = (evenDiff + prodD - prodA) * 0.5f;
            workX[pos--] = (trigB - prodC - prodB) * 0.5f;
            ++step;
        }
        float[] result = workX;
        xOffset = 0;
        trigOffset = halfSize;
        pos = quarterSize;
        int outB = pos - 1;
        int outC = quarterSize + halfSize;
        int outD = outC - 1;
        halfSize = 0;
        while (halfSize < quarterSize) {
            float rotatedA = result[xOffset] * this.trig[trigOffset + 1] - result[xOffset + 1] * this.trig[trigOffset];
            float rotatedB = -(result[xOffset] * this.trig[trigOffset] + result[xOffset + 1] * this.trig[trigOffset + 1]);
            output[pos] = -rotatedA;
            output[outB] = rotatedA;
            output[outC] = rotatedB;
            output[outD] = rotatedB;
            ++pos;
            --outB;
            ++outC;
            --outD;
            xOffset += 2;
            trigOffset += 2;
            ++halfSize;
        }
    }
}

