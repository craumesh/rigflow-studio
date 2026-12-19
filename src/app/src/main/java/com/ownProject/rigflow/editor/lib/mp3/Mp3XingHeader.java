package com.ownProject.rigflow.editor.lib.mp3;

import com.ownProject.rigflow.editor.lib.lame.LameBitStream;
import com.ownProject.rigflow.editor.lib.lame.LameCodec;
import com.ownProject.rigflow.editor.lib.lame.LameEncoderTables;
import com.ownProject.rigflow.editor.lib.lame.LameVersion;
import java.nio.charset.Charset;

public class Mp3XingHeader {
    private static final Charset charset = Charset.forName("ISO-8859-1");
    public LameCodec lameCodec;
    public LameBitStream bitStream;
    private LameVersion version = new LameVersion();

    private int extractInteger(byte[] buffer, int position) {
        int result = buffer[position] & 0xFF;
        result <<= 8;
        result |= buffer[position + 1] & 0xFF;
        result <<= 8;
        result |= buffer[position + 2] & 0xFF;
        result <<= 8;
        return result |= buffer[position + 3] & 0xFF;
    }

    public byte shiftInBitsValue(byte current, int bitCount, int bits) {
        return (byte)(current << bitCount | bits & ~(-1 << bitCount));
    }

    public final Mp3XingHeaderData getVbrTag(byte[] buffer) {
        Mp3XingHeaderData tagData = new Mp3XingHeaderData();
        int position = 0;
        tagData.flags = 0;
        int versionId = buffer[position + 1] >> 3 & 1;
        int sampleRateIndex = buffer[position + 2] >> 2 & 3;
        int channelMode = buffer[position + 3] >> 6 & 3;
        int bitrate = buffer[position + 2] >> 4 & 0xF;
        bitrate = LameEncoderTables.BITRATE_TABLE[versionId][bitrate];
        tagData.sampleRate = buffer[position + 1] >> 4 == 14 ? LameEncoderTables.SAMPLERATE_TABLE[2][sampleRateIndex] : LameEncoderTables.SAMPLERATE_TABLE[versionId][sampleRateIndex];
        position = versionId != 0 ? (channelMode != 3 ? (position += 36) : (position += 21)) : (channelMode != 3 ? (position += 21) : (position += 13));
        int tagPosition = position;
        if (!(new String(buffer, tagPosition, 4, charset).equals("Xing") || new String(buffer, tagPosition, 4, charset).equals("Info"))) {
            return null;
        }
        tagData.versionId = versionId;
        int headFlags = tagData.flags = this.extractInteger(buffer, position += 4);
        position += 4;
        if ((headFlags & 1) != 0) {
            tagData.frames = this.extractInteger(buffer, position);
            position += 4;
        }
        if ((headFlags & 2) != 0) {
            tagData.bytes = this.extractInteger(buffer, position);
            position += 4;
        }
        if ((headFlags & 4) != 0) {
            if (tagData.toc != null) {
                for (int j = 0; j < 100; ++j) {
                    tagData.toc[j] = buffer[position + j];
                }
            }
            position += 100;
        }
        tagData.vbrScale = -1;
        if ((headFlags & 8) != 0) {
            tagData.vbrScale = this.extractInteger(buffer, position);
            position += 4;
        }
        tagData.headerSize = (versionId + 1) * 72000 * bitrate / tagData.sampleRate;
        int encoderDelay = buffer[position += 21] << 4;
        versionId = (buffer[position + 1] & 0xF) << 8;
        versionId += buffer[position + 2] & 0xFF;
        if ((encoderDelay += buffer[position + 1] >> 4) < 0 || encoderDelay > 3000) {
            encoderDelay = -1;
        }
        if (versionId < 0 || versionId > 3000) {
            versionId = -1;
        }
        tagData.encoderDelay = encoderDelay;
        tagData.encoderPadding = versionId;
        return tagData;
    }
}

