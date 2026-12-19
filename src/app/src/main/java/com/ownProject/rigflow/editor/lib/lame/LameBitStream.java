package com.ownProject.rigflow.editor.lib.lame;

import com.ownProject.rigflow.editor.lib.mp3.Mp3MpgLibDecoder;
import com.ownProject.rigflow.editor.lib.mp3.Mp3XingHeader;

public class LameBitStream {
    LameGainAnalysis gainAnalysis;
    Mp3MpgLibDecoder mpgLib;
    Mp3XingHeader mp3XingHeader;
    private LameVersion version = new LameVersion();
    byte[] buffer;
    int totalBits;
    int bufferByteIndex;
    int bufferBitIndex;

    public static boolean nearlyEqual(float x, float y) {
        return Math.abs(x) > Math.abs(y) ? Math.abs(x - y) <= Math.abs(x) * 1.0E-6f : Math.abs(x - y) <= Math.abs(y) * 1.0E-6f;
    }

    public final void addDummyByte(LameGlobalFlags globalFlags, int byteValue, int count) {
        LameInternalFlags internalFlags = globalFlags.internalFlags;
        while (count-- > 0) {
            int bitCount = 8;
            assert bitCount < 30;
            while (bitCount > 0) {
                if (this.bufferBitIndex == 0) {
                    this.bufferBitIndex = 8;
                    ++this.bufferByteIndex;
                    assert this.bufferByteIndex < 147456;
                    this.buffer[this.bufferByteIndex] = 0;
                }
                int chunk = Math.min(bitCount, this.bufferBitIndex);
                this.bufferBitIndex -= chunk;
                bitCount -= chunk; // was inside the assertion test, so it never ran with assertions disabled (endless loop)
                assert bitCount < 32;
                assert this.bufferBitIndex < 32;
                int byteIndex = this.bufferByteIndex;
                this.buffer[byteIndex] = (byte)(this.buffer[byteIndex] | byteValue >> bitCount << this.bufferBitIndex);
                this.totalBits += chunk;
            }
            for (int j = 0; j < 256; ++j) {
                internalFlags.headers[j].writeTiming += 8;
            }
        }
    }
}

