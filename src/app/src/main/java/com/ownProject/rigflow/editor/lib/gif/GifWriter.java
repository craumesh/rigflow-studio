package com.ownProject.rigflow.editor.lib.gif;

import java.io.Closeable;
import java.io.IOException;
import java.io.OutputStream;

public final class GifWriter implements Closeable {
    private final JavaHelper lzwEncoder = new JavaHelper();
    public int width;
    public int height;
    public OutputStream output;
    public int globalColorTableBits;

    public void writeFrame(byte[] pixels, int frameX, int frameY, int frameWidth, int frameHeight, byte[] localColorTable, int transparentIndex, int disposal, int delay) throws IOException {
        if (pixels == null) {
            throw new IllegalArgumentException("pixels cannot be null.");
        }
        if (pixels.length != this.width * this.height) {
            throw new IllegalArgumentException("pixels length must be " + this.width + " * " + this.height + ": " + pixels.length);
        }
        int localTableBits = 0;
        int colorCount;
        if (localColorTable != null) {
            colorCount = localColorTable.length / 3;
            if (!GifWriter.isPowerOfTwo(colorCount)) {
                throw new IllegalArgumentException("lct length / 3 must be a power of 2: " + localColorTable.length);
            }
            localTableBits = Integer.bitCount(colorCount - 1);
            if (localTableBits < 1 || localTableBits > 8) {
                throw new IllegalArgumentException("lct length / 3 must be >= 2 and <= 256: " + localColorTable.length);
            }
        } else {
            if (this.globalColorTableBits == 0) {
                throw new IllegalArgumentException("lct cannot be null when no GCT has been set.");
            }
            colorCount = (int)Math.pow(2.0, this.globalColorTableBits);
        }
        if (transparentIndex != -1 && transparentIndex >= colorCount) {
            throw new IllegalArgumentException("transparentIndex must be >= -1 and <= " + (colorCount - 1) + ": " + transparentIndex);
        }
        if (disposal == 0) {
            throw new IllegalArgumentException("disposal cannot be null.");
        }
        if (delay < 0 || delay > 65535) {
            throw new IllegalArgumentException("delay must be >= 0 and <= 65535: " + delay);
        }
        colorCount = delay;
        delay = disposal;
        disposal = transparentIndex;
        this.output.write(33);
        this.output.write(249);
        this.output.write(4);
        int transparencyFlag;
        if (disposal == -1) {
            transparencyFlag = 0;
            disposal = 0;
        } else {
            transparencyFlag = 1;
        }
        this.output.write(0 | delay - 1 << 2 | transparencyFlag);
        this.writeShort(colorCount);
        this.output.write(disposal);
        this.output.write(0);
        int savedTableBits = localTableBits;
        localTableBits = frameHeight;
        transparencyFlag = frameWidth;
        colorCount = frameY;
        delay = frameX;
        disposal = savedTableBits;
        this.output.write(44);
        this.writeShort(delay);
        this.writeShort(colorCount);
        this.writeShort(transparencyFlag);
        this.writeShort(localTableBits);
        if (disposal == 0) {
            this.output.write(0);
        } else {
            this.output.write(0x80 | disposal - 1);
        }
        if (localColorTable != null) {
            this.writeBytes(localColorTable);
        }
        localTableBits = frameHeight;
        transparencyFlag = frameWidth;
        colorCount = this.width;
        delay = frameY * this.width + frameX;
        int minCodeSize = 8;
        int rowCount = localTableBits;
        frameHeight = transparencyFlag;
        frameWidth = colorCount;
        frameY = delay;
        JavaHelper encoder = this.lzwEncoder;
        this.lzwEncoder.pixels = pixels;
        encoder.startOffset = frameY;
        encoder.stride = frameWidth;
        encoder.width = frameHeight;
        encoder.height = rowCount;
        encoder.initCodeSize = Math.max(2, minCodeSize);
        encoder.currentBits = 0;
        OutputStream out = this.output;
        JavaHelper pixelEncoder = this.lzwEncoder;
        out.write(pixelEncoder.initCodeSize);
        pixelEncoder.remaining = pixelEncoder.width * pixelEncoder.height;
        pixelEncoder.currentX = 0;
        pixelEncoder.currentY = 0;
        pixelEncoder.compress(pixelEncoder.initCodeSize + 1, out);
        out.write(0);
    }

    @Override
    public void close() throws IOException {
        this.output.write(59);
        this.output.close();
    }

    public void writeNetscapeExtension(int loopCount) throws IOException {
        this.output.write(33);
        this.output.write(255);
        this.output.write(11);
        this.writeString("NETSCAPE2.0");
        this.output.write(3);
        this.output.write(1);
        this.writeShort(loopCount);
        this.output.write(0);
    }

    public void writeBytes(byte[] bytes) throws IOException {
        this.output.write(bytes, 0, bytes.length);
    }

    public void writeShort(int shortValue) throws IOException {
        this.output.write(shortValue & 0xFF);
        this.output.write(shortValue >> 8 & 0xFF);
    }

    public void writeString(String text) throws IOException {
        for (int j = 0; j < text.length(); ++j) {
            this.output.write((byte)text.charAt(j));
        }
    }

    public static boolean isPowerOfTwo(int value) {
        if (value == 0) return false;
        return (value & value - 1) == 0;
    }

    static final class JavaHelper {
        private static int[] masks = new int[]{0, 1, 3, 7, 15, 31, 63, 127, 255, 511, 1023, 2047, 4095, 8191, 16383, Short.MAX_VALUE, 65535};
        int startOffset;
        int stride;
        int width;
        int height;
        byte[] pixels;
        int initCodeSize;
        int remaining;
        int currentX;
        int currentY;
        private int bitCount;
        private int maxBits = 12;
        private int maxCode;
        private int maxMaxCode = 4096;
        private int[] hashTable = new int[5003];
        private int[] codeTable = new int[5003];
        private int hashSize = 5003;
        private int freeEntry = 0;
        private boolean shouldClear = false;
        private int globalInitBits;
        private int clearCode;
        private int eofCode;
        private int currentAccumulator = 0;
        int currentBits = 0;
        private int packetSize;
        private byte[] packet = new byte[256];

        private void writeChar(byte charValue, OutputStream outputStream) throws IOException {
            this.packet[this.packetSize++] = charValue;
            if (this.packetSize >= 254) {
                this.flushPacket(outputStream);
            }
        }

        private void clearHashTable(int size) {
            for (int j = 0; j < size; ++j) {
                this.hashTable[j] = -1;
            }
        }

        void compress(int initBits, OutputStream outputStream) throws IOException {
            this.globalInitBits = initBits;
            this.shouldClear = false;
            this.bitCount = initBits;
            this.maxCode = (1 << initBits) - 1;
            this.clearCode = 1 << initBits - 1;
            this.eofCode = this.clearCode + 1;
            this.freeEntry = this.clearCode + 2;
            this.packetSize = 0;
            int ent = this.nextPixel();
            int hashShift = 0;
            for (int i = this.hashSize; i < 65536; i <<= 1) {
                ++hashShift;
            }
            hashShift = 8 - hashShift;
            int hashSizeReg = this.hashSize;
            this.clearHashTable(hashSizeReg);
            this.output(this.clearCode, outputStream);
            int pixel;
            pixelLoop: while ((pixel = this.nextPixel()) != -1) {
                int hashIndex = pixel << hashShift ^ ent;
                int fcode = (pixel << this.maxBits) + ent;
                if (this.hashTable[hashIndex] == fcode) {
                    ent = this.codeTable[hashIndex];
                    continue;
                }
                if (this.hashTable[hashIndex] >= 0) {
                    int displacement = hashSizeReg - hashIndex;
                    if (hashIndex == 0) {
                        displacement = 1;
                    }
                    do {
                        if ((hashIndex -= displacement) < 0) {
                            hashIndex += hashSizeReg;
                        }
                        if (this.hashTable[hashIndex] != fcode) continue;
                        ent = this.codeTable[hashIndex];
                        continue pixelLoop;
                    } while (this.hashTable[hashIndex] >= 0);
                }
                this.output(ent, outputStream);
                ent = pixel;
                if (this.freeEntry < this.maxMaxCode) {
                    this.codeTable[hashIndex] = this.freeEntry++;
                    this.hashTable[hashIndex] = fcode;
                    continue;
                }
                this.clearHashTable(this.hashSize);
                this.freeEntry = this.clearCode + 2;
                this.shouldClear = true;
                this.output(this.clearCode, outputStream);
            }
            this.output(ent, outputStream);
            this.output(this.eofCode, outputStream);
        }

        private void flushPacket(OutputStream outputStream) throws IOException {
            if (this.packetSize > 0) {
                outputStream.write(this.packetSize);
                outputStream.write(this.packet, 0, this.packetSize);
                this.packetSize = 0;
            }
        }

        private int nextPixel() {
            if (this.remaining == 0) {
                return -1;
            }
            int pixel = this.pixels[this.startOffset + this.currentY * this.stride + this.currentX] & 0xFF;
            --this.remaining;
            if (++this.currentX >= this.width) {
                this.currentX = 0;
                ++this.currentY;
            }
            return pixel;
        }

        private void output(int code, OutputStream outputStream) throws IOException {
            this.currentAccumulator &= masks[this.currentBits];
            this.currentAccumulator = this.currentBits > 0 ? (this.currentAccumulator |= code << this.currentBits) : code;
            this.currentBits += this.bitCount;
            while (this.currentBits >= 8) {
                this.writeChar((byte)this.currentAccumulator, outputStream);
                this.currentAccumulator >>= 8;
                this.currentBits -= 8;
            }
            if (this.freeEntry > this.maxCode || this.shouldClear) {
                int newBits;
                if (this.shouldClear) {
                    newBits = this.bitCount = this.globalInitBits;
                    this.maxCode = (1 << newBits) - 1;
                    this.shouldClear = false;
                } else {
                    ++this.bitCount;
                    if (this.bitCount == this.maxBits) {
                        this.maxCode = this.maxMaxCode;
                    } else {
                        newBits = this.bitCount;
                        this.maxCode = (1 << newBits) - 1;
                    }
                }
            }
            if (code == this.eofCode) {
                while (this.currentBits > 0) {
                    this.writeChar((byte)this.currentAccumulator, outputStream);
                    this.currentAccumulator >>= 8;
                    this.currentBits -= 8;
                }
                this.flushPacket(outputStream);
            }
        }
    }
}
