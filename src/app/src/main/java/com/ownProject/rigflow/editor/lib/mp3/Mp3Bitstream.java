package com.ownProject.rigflow.editor.lib.mp3;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PushbackInputStream;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;

public final class Mp3Bitstream {
    static byte initialSync = 0;
    static byte strictSync = 1;
    final int[] frameBuffer = new int[433];
    int frameSize;
    byte[] frameBytes = new byte[1732];
    int wordPointer;
    int bitIndex;
    int syncWord;
    private Float replayGainScale;
    boolean singleChannelMode;
    private final int[] bitmask = new int[]{0, 1, 3, 7, 15, 31, 63, 127, 255, 511, 1023, 2047, 4095, 8191, 16383, Short.MAX_VALUE, 65535, 131071};
    private final PushbackInputStream pushbackInputStream;
    private final Mp3FrameHeader mp3FrameHeader = new Mp3FrameHeader();
    private final byte[] syncBuffer = new byte[4];
    private Mp3Crc16[] crc = new Mp3Crc16[1];
    private byte[] rawId3v2 = null;
    private boolean firstFrame = true;

    public Mp3Bitstream(InputStream inputStream) {
        if (inputStream == null) {
            throw new NullPointerException("in");
        }
        InputStream bufferedStream = new BufferedInputStream(inputStream);
        int id3Size = -1;
        try {
            bufferedStream.mark(10);
            byte[] bytes = new byte[4];
            int tagSize = -10;
            bufferedStream.read(bytes, 0, 3);
            if (bytes[0] == 73 && bytes[1] == 68 && bytes[2] == 51) {
                bufferedStream.read(bytes, 0, 3);
                bufferedStream.read(bytes, 0, 4);
                tagSize = (bytes[0] << 21) + (bytes[1] << 14) + (bytes[2] << 7) + bytes[3];
            }
            id3Size = tagSize + 10;
        }
        catch (IOException ignored) {
            // no readable ID3v2 header: id3Size stays -1
        }
        finally {
            try {
                bufferedStream.reset();
            }
            catch (IOException ignored) {
                // the stream is read from where it is
            }
        }
        try {
            if (id3Size > 0) {
                this.rawId3v2 = new byte[id3Size];
                bufferedStream.read(this.rawId3v2, 0, this.rawId3v2.length);
                this.parseId3v2Frames(this.rawId3v2);
            }
        }
        catch (IOException ignored) {
            // the ID3v2 tag is optional
        }
        this.firstFrame = true;
        this.pushbackInputStream = new PushbackInputStream(bufferedStream, 1732);
        this.closeFrame();
    }

    private void parseId3v2Frames(byte[] tagData) {
        if (tagData == null) {
            return;
        }
        if (!"ID3".equals(new String(tagData, 0, 3, StandardCharsets.US_ASCII))) {
            return;
        }
        int majorVersion = tagData[3] & 0xFF;
        if (majorVersion < 2 || majorVersion > 4) {
            return;
        }
        try {
            Float gain = null;
            Float peak = null;
            int frameLength;
            for (int j = 10; j < tagData.length && tagData[j] > 0; j += frameLength) {
                String frameId;
                if (majorVersion == 3 || majorVersion == 4) {
                    frameId = new String(tagData, j, 4, StandardCharsets.US_ASCII);
                    frameLength = tagData[j + 4] << 24 & 0xFF000000 | tagData[j + 5] << 16 & 0xFF0000 | tagData[j + 6] << 8 & 0xFF00 | tagData[j + 7] & 0xFF;
                    j += 10;
                } else {
                    frameId = new String(tagData, j, 3, StandardCharsets.US_ASCII);
                    frameLength = 0 + (tagData[j + 3] << 16) + (tagData[j + 4] << 8) + tagData[j + 5];
                    j += 6;
                }
                if (!frameId.equals("TXXX")) continue;
                String text = this.parseText(tagData, j, frameLength, 1);
                String[] keyAndValue = text.split("\u0000");
                if (keyAndValue.length != 2) continue;
                String key = keyAndValue[0];
                String value = keyAndValue[1];
                if (key.equals("replaygain_track_peak")) {
                    peak = Float.parseFloat(value);
                    if (gain != null) break;
                } else if (key.equals("replaygain_track_gain")) {
                    gain = Float.parseFloat(value.replace(" dB", "")) + 3.0f;
                    if (peak != null) break;
                }
            }
            if (gain != null && peak != null) {
                this.replayGainScale = (float)Math.pow(10.0, gain / 20.0f);
                this.replayGainScale = Math.min(1.0f / peak, this.replayGainScale);
            }
        }
        catch (RuntimeException ignored) {
            // a malformed tag only means no replay gain
        }
    }

    private String parseText(byte[] data, int offset, int length, int skip) {
        String text = null;
        try {
            String[] encodings = new String[]{"ISO-8859-1", "UTF16", "UTF-16BE", "UTF-8"};
            text = new String(data, offset + skip, length - skip, encodings[data[offset]]);
        }
        catch (UnsupportedEncodingException ignored) {
            // unknown encoding: no text
        }
        return text;
    }

    public void close() throws Mp3BitstreamException {
        try {
            this.pushbackInputStream.close();
        }
        catch (IOException e) {
            throw this.wrapBitstreamException(258, e);
        }
    }

    public Mp3FrameHeader readFrame() throws Mp3BitstreamException {
        Mp3FrameHeader result = null;
        try {
            result = this.readNextFrame();
            if (!this.firstFrame) return result;
            byte[] frameData = this.frameBytes;
            Mp3FrameHeader vbrHeader = result;
            String xingTag = "Xing";
            byte[] word = new byte[4];
            int offset = vbrHeader.version == 1 ? (vbrHeader.mode == 3 ? 17 : 32) : (vbrHeader.mode == 3 ? 9 : 17);
            try {
                System.arraycopy(frameData, offset, word, 0, 4);
                if (xingTag.equals(new String(word, StandardCharsets.US_ASCII))) {
                    vbrHeader.vbr = true;
                    vbrHeader.vbrFrames = -1;
                    vbrHeader.vbrBytes = -1;
                    vbrHeader.vbrScale = -1;
                    vbrHeader.vbrToc = new byte[100];
                    int xingPos = 4;
                    byte[] xingFlags = new byte[4];
                    System.arraycopy(frameData, offset + xingPos, xingFlags, 0, xingFlags.length);
                    xingPos += xingFlags.length;
                    if ((xingFlags[3] & 1) != 0) {
                        System.arraycopy(frameData, offset + xingPos, word, 0, word.length);
                        vbrHeader.vbrFrames = word[0] << 24 & 0xFF000000 | word[1] << 16 & 0xFF0000 | word[2] << 8 & 0xFF00 | word[3] & 0xFF;
                        xingPos += 4;
                    }
                    if ((xingFlags[3] & 2) != 0) {
                        System.arraycopy(frameData, offset + xingPos, word, 0, word.length);
                        vbrHeader.vbrBytes = word[0] << 24 & 0xFF000000 | word[1] << 16 & 0xFF0000 | word[2] << 8 & 0xFF00 | word[3] & 0xFF;
                        xingPos += 4;
                    }
                    if ((xingFlags[3] & 4) != 0) {
                        System.arraycopy(frameData, offset + xingPos, vbrHeader.vbrToc, 0, vbrHeader.vbrToc.length);
                        xingPos += vbrHeader.vbrToc.length;
                    }
                    if ((xingFlags[3] & 8) != 0) {
                        System.arraycopy(frameData, offset + xingPos, word, 0, word.length);
                        vbrHeader.vbrScale = word[0] << 24 & 0xFF000000 | word[1] << 16 & 0xFF0000 | word[2] << 8 & 0xFF00 | word[3] & 0xFF;
                        xingPos += 4;
                    }
                }
            }
            catch (ArrayIndexOutOfBoundsException e) {
                throw new Mp3BitstreamException("XingVBRHeader Corrupted", e);
            }
            String vbriTag = "VBRI";
            offset = 32;
            try {
                System.arraycopy(frameData, offset, word, 0, 4);
                if (vbriTag.equals(new String(word, StandardCharsets.US_ASCII))) {
                    vbrHeader.vbr = true;
                    vbrHeader.vbrFrames = -1;
                    vbrHeader.vbrBytes = -1;
                    vbrHeader.vbrScale = -1;
                    vbrHeader.vbrToc = new byte[100];
                    int vbriPos = 10;
                    System.arraycopy(frameData, offset + vbriPos, word, 0, word.length);
                    vbrHeader.vbrBytes = word[0] << 24 & 0xFF000000 | word[1] << 16 & 0xFF0000 | word[2] << 8 & 0xFF00 | word[3] & 0xFF;
                    System.arraycopy(frameData, offset + (vbriPos += 4), word, 0, word.length);
                    vbrHeader.vbrFrames = word[0] << 24 & 0xFF000000 | word[1] << 16 & 0xFF0000 | word[2] << 8 & 0xFF00 | word[3] & 0xFF;
                    vbriPos += 4;
                }
            }
            catch (ArrayIndexOutOfBoundsException e) {
                throw new Mp3BitstreamException("VBRIVBRHeader Corrupted", e);
            }
            this.firstFrame = false;
        }
        catch (Mp3BitstreamException ex) {
            Mp3BitstreamException lastEx = ex;
            Mp3BitstreamException currentEx = ex;
            if (ex.errorCode == 261) {
                try {
                    this.closeFrame();
                    result = this.readNextFrame();
                }
                catch (Mp3BitstreamException retryEx) {
                    lastEx = retryEx;
                    currentEx = retryEx;
                    if (retryEx.errorCode != 260) {
                        currentEx = lastEx;
                        throw this.wrapBitstreamException(currentEx.errorCode, lastEx);
                    }
                    return result;
                }
            }
            currentEx = lastEx;
            if (currentEx.errorCode == 260) return result;
            currentEx = lastEx;
            throw this.wrapBitstreamException(currentEx.errorCode, lastEx);
        }
        return result;
    }

    private Mp3FrameHeader readNextFrame() throws Mp3BitstreamException {
        if (this.frameSize == -1) {
            this.nextFrame();
        }
        return this.mp3FrameHeader;
    }

    private void nextFrame() throws Mp3BitstreamException {
        this.mp3FrameHeader.readHeader(this, this.crc);
    }

    public void unreadFrame() throws Mp3BitstreamException {
        if (this.wordPointer == -1 && this.bitIndex == -1 && this.frameSize > 0) {
            try {
                this.pushbackInputStream.unread(this.frameBytes, 0, this.frameSize);
            }
            catch (IOException e) {
                throw this.newBitstreamException(258);
            }
        }
    }

    public void closeFrame() {
        this.frameSize = -1;
        this.wordPointer = -1;
        this.bitIndex = -1;
    }

    public boolean isSyncCurrentPosition(int syncMode) throws Mp3BitstreamException {
        int bytesRead = this.readBytes(this.syncBuffer, 0, 4);
        int headerString = this.syncBuffer[0] << 24 & 0xFF000000 | this.syncBuffer[1] << 16 & 0xFF0000 | this.syncBuffer[2] << 8 & 0xFF00 | this.syncBuffer[3] & 0xFF;
        try {
            this.pushbackInputStream.unread(this.syncBuffer, 0, bytesRead);
        }
        catch (IOException ignored) {
            // the pushback buffer always has room for the four bytes just read
        }
        boolean isSync = false;
        switch (bytesRead) {
            case 0:
                isSync = true;
                break;
            case 4:
                isSync = this.isSyncMark(headerString, syncMode, this.syncWord);
        }
        return isSync;
    }

    protected Mp3BitstreamException newBitstreamException(int errorCode) {
        return new Mp3BitstreamException(errorCode, null);
    }

    private Mp3BitstreamException wrapBitstreamException(int errorCode, Throwable cause) {
        return new Mp3BitstreamException(errorCode, cause);
    }

     int syncHeader(byte syncMode) throws Mp3BitstreamException {
        int bytesRead = this.readBytes(this.syncBuffer, 0, 3);
        if (bytesRead != 3) {
            throw this.wrapBitstreamException(260, null);
        }
        int headerString = this.syncBuffer[0] << 16 & 0xFF0000 | this.syncBuffer[1] << 8 & 0xFF00 | this.syncBuffer[2] & 0xFF;
        boolean isSync;
        do {
            headerString <<= 8;
            if (this.readBytes(this.syncBuffer, 3, 1) != 1) {
                throw this.wrapBitstreamException(260, null);
            }
            isSync = this.isSyncMark(headerString |= this.syncBuffer[3] & 0xFF, (int)syncMode, this.syncWord);
            bytesRead = isSync ? 1 : 0;
        } while (!isSync);
        return headerString;
    }

    private boolean isSyncMark(int headerString, int syncMode, int word) {
        boolean isSync = false;
        if (syncMode == initialSync) {
            isSync = (headerString & 0xFFE00000) == -2097152;
        } else {
            isSync = (headerString & 0xFFF80C00) == word && (headerString & 0xC0) == 192 == this.singleChannelMode;
        }
        if (isSync) {
            isSync = (headerString >>> 10 & 3) != 3;
        }
        if (isSync) {
            isSync = (headerString >>> 17 & 3) != 0;
        }
        if (isSync) {
            isSync = (headerString >>> 19 & 3) != 1;
        }
        return isSync;
    }

    public int getBits(int bitCount) {
        int result = 0;
        int sum = this.bitIndex + bitCount;
        if (this.wordPointer < 0) {
            this.wordPointer = 0;
        }
        if (sum <= 32) {
            result = this.frameBuffer[this.wordPointer] >>> 32 - sum & this.bitmask[bitCount];
            if ((this.bitIndex += bitCount) == 32) {
                this.bitIndex = 0;
                ++this.wordPointer;
            }
            return result;
        }
        result = this.frameBuffer[this.wordPointer] & 0xFFFF;
        ++this.wordPointer;
        int left = this.frameBuffer[this.wordPointer] & 0xFFFF0000;
        result = result << 16 & 0xFFFF0000 | left >>> 16 & 0xFFFF;
        result >>>= 48 - sum;
        this.bitIndex = sum - 32;
        return result &= this.bitmask[bitCount];
    }

    int readFully(byte[] buffer, int offset, int length) throws Mp3BitstreamException {
        int totalRead = 0;
        try {
            while (length > 0) {
                int bytesRead = this.pushbackInputStream.read(buffer, offset, length);
                if (bytesRead == -1) {
                    while (length-- > 0) {
                        buffer[offset++] = 0;
                    }
                    break;
                }
                totalRead += bytesRead;
                offset += bytesRead;
                length -= bytesRead;
            }
        }
        catch (IOException e) {
            throw this.wrapBitstreamException(258, e);
        }
        return totalRead;
    }

    private int readBytes(byte[] buffer, int offset, int length) throws Mp3BitstreamException {
        int totalRead = 0;
        try {
            int bytesRead;
            while (length > 0 && (bytesRead = this.pushbackInputStream.read(buffer, offset, length)) != -1) {
                totalRead += bytesRead;
                offset += bytesRead;
                length -= bytesRead;
            }
        }
        catch (IOException e) {
            throw this.wrapBitstreamException(258, e);
        }
        return totalRead;
    }
}

