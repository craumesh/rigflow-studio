package com.ownProject.rigflow.editor.backend;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.StreamUtils;
import com.ownProject.rigflow.editor.lib.vorbis.OggPacket;
import com.ownProject.rigflow.editor.lib.vorbis.OggPage;
import com.ownProject.rigflow.editor.lib.vorbis.OggSyncState;
import com.ownProject.rigflow.editor.lib.vorbis.VorbisCodeBook;
import com.ownProject.rigflow.editor.lib.vorbis.VorbisCodeBookDecodeAux;
import com.ownProject.rigflow.editor.lib.vorbis.VorbisDspState;
import com.ownProject.rigflow.editor.lib.vorbis.VorbisInfo;
import com.ownProject.rigflow.editor.lib.vorbis.VorbisMappingFunc;
import com.ownProject.rigflow.editor.lib.vorbis.VorbisStaticCodeBook;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteOrder;

public final class OggInputStream extends InputStream {
    private int convSize = 2048;
    private byte[] convBuffer;
    private InputStream input;
    public VorbisInfo oggInfo = new VorbisInfo();
    private boolean endOfStream;
    private OggSyncState syncState = new OggSyncState();
    private OggStreamState streamState = new OggStreamState();
    private OggPage page = new OggPage();
    private OggPacket packet = new OggPacket();
    private VorbisComment comment = new VorbisComment();
    private VorbisDspState dspState = new VorbisDspState();
    private VorbisBlock vorbisBlock = new VorbisBlock(this.dspState);
    private byte[] buffer;
    private int bytes = 0;
    private boolean isBigEndian = ByteOrder.nativeOrder().equals(ByteOrder.BIG_ENDIAN);
    private boolean endOfBitStream = true;
    private boolean isInitialized = false;
    private int readIndex;
    private byte[] pcmBuffer;
    private int pcmLength;

    public OggInputStream(InputStream inputStream, OggInputStream previousStream) {
        if (previousStream == null) {
            this.convBuffer = new byte[this.convSize];
            this.pcmBuffer = new byte[2048000];
        } else {
            this.convBuffer = previousStream.convBuffer;
            this.pcmBuffer = previousStream.pcmBuffer;
        }
        this.input = inputStream;
        try {
            inputStream.available();
        }
        catch (IOException e) {
            throw new GdxRuntimeException(e);
        }
        this.readPcm();
    }

    @Override
    public int available() {
        return this.endOfStream ? 0 : 1;
    }

    private boolean initVorbis() {
        int bufferOffset = this.syncState.buffer(512);
        if (bufferOffset == -1) {
            return false;
        }
        this.buffer = this.syncState.data;
        if (this.buffer == null) {
            this.endOfStream = true;
            return false;
        }
        try {
            this.bytes = this.input.read(this.buffer, bufferOffset, 512);
        }
        catch (Exception e) {
            throw new GdxRuntimeException("Failure reading Vorbis.", e);
        }
        this.syncState.wrote(this.bytes);
        if (this.syncState.pageOut(this.page) != 1) {
            if (this.bytes < 512) {
                return false;
            }
            throw new GdxRuntimeException("Input does not appear to be an Ogg bitstream.");
        }
        int headerCount = this.page.serialNo();
        OggStreamState stream = this.streamState;
        if (stream.bodyData == null) {
            stream.init();
        } else {
            int index = 0;
            while (index < stream.bodyData.length) {
                stream.bodyData[index] = 0;
                ++index;
            }
            int lacingIndex = 0;
            while (lacingIndex < stream.lacingValues.length) {
                stream.lacingValues[lacingIndex] = 0;
                ++lacingIndex;
            }
            index = 0;
            while (index < stream.granuleValues.length) {
                stream.granuleValues[index] = 0L;
                ++index;
            }
        }
        stream.serialNo = headerCount;
        this.oggInfo.rate = 0;
        VorbisComment vorbisComment = this.comment;
        this.comment.userComments = null;
        vorbisComment.comments = 0;
        vorbisComment.vendor = null;
        if (this.streamState.pageIn(this.page) < 0) {
            throw new GdxRuntimeException("Error reading first page of Ogg bitstream.");
        }
        if (this.streamState.packetOut(this.packet) != 1) {
            throw new GdxRuntimeException("Error reading initial header packet.");
        }
        if (this.oggInfo.synthesisHeaderIn(this.comment, this.packet) < 0) {
            throw new GdxRuntimeException("Ogg bitstream does not contain Vorbis audio data.");
        }
        headerCount = 0;
        while (headerCount < 2) {
            int result;
            while (headerCount < 2 && (result = this.syncState.pageOut(this.page)) != 0) {
                if (result != 1) continue;
                this.streamState.pageIn(this.page);
                while (headerCount < 2 && (result = this.streamState.packetOut(this.packet)) != 0) {
                    if (result == -1) {
                        throw new GdxRuntimeException("Corrupt secondary header.");
                    }
                    this.oggInfo.synthesisHeaderIn(this.comment, this.packet);
                    ++headerCount;
                }
            }
            int offset = this.syncState.buffer(512);
            if (offset == -1) {
                return false;
            }
            this.buffer = this.syncState.data;
            try {
                this.bytes = this.input.read(this.buffer, offset, 512);
            }
            catch (Exception e) {
                throw new GdxRuntimeException("Failed to read Vorbis.", e);
            }
            if (this.bytes == 0 && headerCount < 2) {
                throw new GdxRuntimeException("End of file before finding all Vorbis headers.");
            }
            this.syncState.wrote(this.bytes);
        }
        this.convSize = 512 / this.oggInfo.channels;
        VorbisInfo vorbisInfo = this.oggInfo;
        VorbisDspState dsp = this.dspState;
        dsp.info = vorbisInfo;
        int remainingModes = vorbisInfo.modes;
        int modeBits = 0;
        while (remainingModes > 1) {
            ++modeBits;
            remainingModes >>>= 1;
        }
        dsp.modeBits = modeBits;
        dsp.transforms[0] = new Object[1];
        dsp.transforms[1] = new Object[1];
        dsp.transforms[0][0] = new VorbisMdct();
        dsp.transforms[1][0] = new VorbisMdct();
        ((VorbisMdct)dsp.transforms[0][0]).init(vorbisInfo.blockSizes[0]);
        ((VorbisMdct)dsp.transforms[1][0]).init(vorbisInfo.blockSizes[1]);
        dsp.windows[0][0][0] = new float[1][];
        dsp.windows[0][0][1] = dsp.windows[0][0][0];
        dsp.windows[0][1][0] = dsp.windows[0][0][0];
        dsp.windows[0][1][1] = dsp.windows[0][0][0];
        dsp.windows[1][0][0] = new float[1][];
        dsp.windows[1][0][1] = new float[1][];
        dsp.windows[1][1][0] = new float[1][];
        dsp.windows[1][1][1] = new float[1][];
        int bookIndex = 0;
        while (bookIndex < 1) {
            int windowIndexA = bookIndex;
            dsp.windows[0][0][0][windowIndexA] = VorbisDspState.computeWindow(windowIndexA, vorbisInfo.blockSizes[0], vorbisInfo.blockSizes[0] / 2, vorbisInfo.blockSizes[0] / 2);
            int windowIndexB = bookIndex;
            dsp.windows[1][0][0][windowIndexB] = VorbisDspState.computeWindow(windowIndexB, vorbisInfo.blockSizes[1], vorbisInfo.blockSizes[0] / 2, vorbisInfo.blockSizes[0] / 2);
            int windowIndexC = bookIndex;
            dsp.windows[1][0][1][windowIndexC] = VorbisDspState.computeWindow(windowIndexC, vorbisInfo.blockSizes[1], vorbisInfo.blockSizes[0] / 2, vorbisInfo.blockSizes[1] / 2);
            int windowIndexD = bookIndex;
            dsp.windows[1][1][0][windowIndexD] = VorbisDspState.computeWindow(windowIndexD, vorbisInfo.blockSizes[1], vorbisInfo.blockSizes[1] / 2, vorbisInfo.blockSizes[0] / 2);
            int windowIndexE = bookIndex++;
            dsp.windows[1][1][1][windowIndexE] = VorbisDspState.computeWindow(windowIndexE, vorbisInfo.blockSizes[1], vorbisInfo.blockSizes[1] / 2, vorbisInfo.blockSizes[1] / 2);
        }
        dsp.fullBooks = new VorbisCodeBook[vorbisInfo.books];
        bookIndex = 0;
        while (bookIndex < vorbisInfo.books) {
            dsp.fullBooks[bookIndex] = new VorbisCodeBook();
            VorbisStaticCodeBook staticBook = vorbisInfo.bookParam[bookIndex];
            VorbisCodeBook codeBook = dsp.fullBooks[bookIndex];
            dsp.fullBooks[bookIndex].staticBook = staticBook;
            codeBook.entries = staticBook.entries;
            codeBook.dimensions = staticBook.dim;
            int cursor;
            int nodeCount;
            float[] valueList;
            int entryIndex;
            if (staticBook.mapType == 1 || staticBook.mapType == 2) {
                float minValue = VorbisStaticCodeBook.float32Unpack(staticBook.qMin);
                float delta = VorbisStaticCodeBook.float32Unpack(staticBook.qDelta);
                float[] valueArray = new float[staticBook.entries * staticBook.dim];
                switch (staticBook.mapType) {
                    case 1:
                        nodeCount = staticBook.maptype1QuantVals();
                        int valueIndex = 0;
                        while (valueIndex < staticBook.entries) {
                            float lastValue = 0.0f;
                            int indexDivisor = 1;
                            int dimension = 0;
                            while (dimension < staticBook.dim) {
                                cursor = valueIndex / indexDivisor % nodeCount;
                                float listValue = staticBook.quantList[cursor];
                                listValue = Math.abs(listValue) * delta + minValue + lastValue;
                                if (staticBook.qSequenceP != 0) {
                                    lastValue = listValue;
                                }
                                valueArray[valueIndex * staticBook.dim + dimension] = listValue;
                                indexDivisor *= nodeCount;
                                ++dimension;
                            }
                            ++valueIndex;
                        }
                        break;
                    case 2:
                        entryIndex = 0;
                        while (entryIndex < staticBook.entries) {
                            float previousValue = 0.0f;
                            int component = 0;
                            while (component < staticBook.dim) {
                                float currentValue = staticBook.quantList[entryIndex * staticBook.dim + component];
                                currentValue = Math.abs(currentValue) * delta + minValue + previousValue;
                                if (staticBook.qSequenceP != 0) {
                                    previousValue = currentValue;
                                }
                                valueArray[entryIndex * staticBook.dim + component] = currentValue;
                                ++component;
                            }
                            ++entryIndex;
                        }
                        break;
                }
                valueList = valueArray;
            } else {
                valueList = null;
            }
            codeBook.valueList = valueList;
            VorbisCodeBook vorbisCodeBook = codeBook;
            nodeCount = 0;
            VorbisCodeBookDecodeAux decodeAux = new VorbisCodeBookDecodeAux();
            decodeAux.leftBranches = new int[vorbisCodeBook.entries << 1];
            int[] leftBranches = decodeAux.leftBranches;
            decodeAux.rightBranches = new int[vorbisCodeBook.entries << 1];
            int[] rightBranches = decodeAux.rightBranches;
            entryIndex = vorbisCodeBook.staticBook.entries;
            int[] lengths = vorbisCodeBook.staticBook.lengthList;
            int[] codewords = makeCodewords(lengths, entryIndex);
            if (codewords != null) {
                lengths = codewords;
                decodeAux.auxSize = vorbisCodeBook.entries << 1;
                entryIndex = 0;
                while (entryIndex < vorbisCodeBook.entries) {
                    if (vorbisCodeBook.staticBook.lengthList[entryIndex] > 0) {
                        int ptr = 0;
                        int bit = 0;
                        while (bit < vorbisCodeBook.staticBook.lengthList[entryIndex] - 1) {
                            cursor = lengths[entryIndex] >>> bit & 1;
                            if (cursor == 0) {
                                if (leftBranches[ptr] == 0) {
                                    leftBranches[ptr] = ++nodeCount;
                                }
                                ptr = leftBranches[ptr];
                            } else {
                                if (rightBranches[ptr] == 0) {
                                    rightBranches[ptr] = ++nodeCount;
                                }
                                ptr = rightBranches[ptr];
                            }
                            ++bit;
                        }
                        if ((lengths[entryIndex] >>> bit & 1) == 0) {
                            leftBranches[ptr] = -entryIndex;
                        } else {
                            rightBranches[ptr] = -entryIndex;
                        }
                    }
                    ++entryIndex;
                }
                int remaining = vorbisCodeBook.entries;
                entryIndex = 0;
                while (remaining != 0) {
                    ++entryIndex;
                    remaining >>>= 1;
                }
                decodeAux.tableBits = entryIndex - 4;
                if (decodeAux.tableBits < 5) {
                    decodeAux.tableBits = 5;
                }
                int tableSize = 1 << decodeAux.tableBits;
                decodeAux.table = new int[tableSize];
                decodeAux.tableLengths = new int[tableSize];
                int tableIndex = 0;
                while (tableIndex < tableSize) {
                    cursor = 0;
                    int entryLength = 0;
                    while (entryLength < decodeAux.tableBits && (cursor > 0 || entryLength == 0)) {
                        cursor = (tableIndex & 1 << entryLength) != 0 ? rightBranches[cursor] : leftBranches[cursor];
                        ++entryLength;
                    }
                    decodeAux.table[tableIndex] = cursor;
                    decodeAux.tableLengths[tableIndex] = entryLength;
                    ++tableIndex;
                }
                codeBook.decodeTree = decodeAux;
            }
            ++bookIndex;
        }
        dsp.pcmStorage = 8192;
        dsp.pcm = new float[vorbisInfo.channels][];
        bookIndex = 0;
        while (bookIndex < vorbisInfo.channels) {
            dsp.pcm[bookIndex] = new float[dsp.pcmStorage];
            ++bookIndex;
        }
        dsp.lastWindow = 0;
        dsp.currentWindow = 0;
        dsp.pcmCurrent = dsp.centerWindow = vorbisInfo.blockSizes[1] / 2;
        dsp.modes = new Object[vorbisInfo.modes];
        bookIndex = 0;
        while (bookIndex < vorbisInfo.modes) {
            int mapping = vorbisInfo.modeParam[bookIndex].mapping;
            int mapType = vorbisInfo.mapType[mapping];
            dsp.modes[bookIndex] = VorbisMappingFunc.mappingFunctions[mapType].look(dsp, vorbisInfo.modeParam[bookIndex], vorbisInfo.mapParam[mapping]);
            ++bookIndex;
        }
        dsp.pcmReturned = dsp.centerWindow;
        dsp.centerWindow -= vorbisInfo.blockSizes[dsp.currentWindow] / 4 + vorbisInfo.blockSizes[dsp.lastWindow] / 4;
        dsp.granulePos = -1L;
        dsp.sequence = -1L;
        VorbisDspState blockDsp = this.dspState;
        this.vorbisBlock.dspState = blockDsp;
        return true;
    }

    private static int[] makeCodewords(int[] lengths, int entryIndex) {
        int[] marker = new int[33];
        int[] codes = new int[entryIndex];
        int cursor = 0;
        int bitIndex;
        int entry;
        int entryLength;
        while (cursor < entryIndex) {
            entryLength = lengths[cursor];
            if (entryLength > 0) {
                entry = marker[entryLength];
                if (entryLength < 32 && entry >>> entryLength != 0) {
                    return null;
                }
                codes[cursor] = entry;
                bitIndex = entryLength;
                while (bitIndex > 0) {
                    if ((marker[bitIndex] & 1) != 0) {
                        if (bitIndex == 1) {
                            marker[1] = marker[1] + 1;
                            break;
                        }
                        marker[bitIndex] = marker[bitIndex - 1] << 1;
                        break;
                    }
                    int markerIndex = bitIndex--;
                    marker[markerIndex] = marker[markerIndex] + 1;
                }
                bitIndex = entryLength + 1;
                while (bitIndex < 33) {
                    if (marker[bitIndex] >>> 1 != entry) break;
                    entry = marker[bitIndex];
                    marker[bitIndex] = marker[bitIndex - 1] << 1;
                    ++bitIndex;
                }
            }
            ++cursor;
        }
        entryLength = 0;
        while (entryLength < entryIndex) {
            entry = 0;
            bitIndex = 0;
            while (bitIndex < lengths[entryLength]) {
                entry <<= 1;
                entry |= codes[entryLength] >>> bitIndex & 1;
                ++bitIndex;
            }
            codes[entryLength] = entry;
            ++entryLength;
        }
        return codes;
    }

    private void readPcm() {
        boolean hasWritten = false;
        while (true) {
            if (this.endOfBitStream) {
                if (!this.initVorbis()) break;
                this.endOfBitStream = false;
            }
            if (!this.isInitialized) {
                this.isInitialized = true;
                return;
            }
            float[][][] pcmHolder = new float[1][][];
            int[] pcmIndices = new int[this.oggInfo.channels];
            while (!this.endOfBitStream) {
                int result;
                while (!this.endOfBitStream && (result = this.syncState.pageOut(this.page)) != 0) {
                    if (result == -1) {
                        Gdx.app.log("gdx-audio", "Error reading OGG: Corrupt or missing data in bitstream.");
                        continue;
                    }
                    this.streamState.pageIn(this.page);
                    while ((result = this.streamState.packetOut(this.packet)) != 0) {
                        if (result == -1) continue;
                        if (this.vorbisBlock.synthesis(this.packet) == 0) {
                            this.dspState.synthesisBlockIn(this.vorbisBlock);
                        }
                        int samples;
                        while ((samples = this.dspState.synthesisPcmOut(pcmHolder, pcmIndices)) > 0) {
                            float[][] pcm = pcmHolder[0];
                            samples = samples < this.convSize ? samples : this.convSize;
                            for (int channel = 0; channel < this.oggInfo.channels; ++channel) {
                                int bufferIndex = channel << 1;
                                int pcmOffset = pcmIndices[channel];
                                for (int j = 0; j < samples; ++j) {
                                    int sample = (int)(pcm[channel][pcmOffset + j] * 32767.0);
                                    if (sample > Short.MAX_VALUE) {
                                        sample = Short.MAX_VALUE;
                                    }
                                    if (sample < Short.MIN_VALUE) {
                                        sample = Short.MIN_VALUE;
                                    }
                                    if (sample < 0) {
                                        sample |= 0x8000;
                                    }
                                    if (this.isBigEndian) {
                                        this.convBuffer[bufferIndex] = (byte)(sample >>> 8);
                                        this.convBuffer[bufferIndex + 1] = (byte)sample;
                                    } else {
                                        this.convBuffer[bufferIndex] = (byte)sample;
                                        this.convBuffer[bufferIndex + 1] = (byte)(sample >>> 8);
                                    }
                                    bufferIndex += 2 * this.oggInfo.channels;
                                }
                            }
                            int bytesToWrite = 2 * this.oggInfo.channels * samples;
                            if (this.pcmLength + bytesToWrite > this.pcmBuffer.length) {
                                throw new GdxRuntimeException("Ogg block too big to be buffered: " + bytesToWrite + ", " + (this.pcmBuffer.length - this.pcmLength));
                            }
                            System.arraycopy(this.convBuffer, 0, this.pcmBuffer, this.pcmLength, bytesToWrite);
                            this.pcmLength += bytesToWrite;
                            hasWritten = true;
                            this.dspState.synthesisRead(samples);
                        }
                    }
                    if (this.page.endOfStream() != 0) {
                        this.endOfBitStream = true;
                    }
                    if (this.endOfBitStream || !hasWritten) continue;
                    return;
                }
                if (this.endOfBitStream) continue;
                this.bytes = 0;
                int index = this.syncState.buffer(512);
                if (index >= 0) {
                    this.buffer = this.syncState.data;
                    try {
                        this.bytes = this.input.read(this.buffer, index, 512);
                    }
                    catch (Exception e) {
                        throw new GdxRuntimeException("Error during Vorbis decoding.", e);
                    }
                } else {
                    this.bytes = 0;
                }
                this.syncState.wrote(this.bytes);
                if (this.bytes != 0) continue;
                this.endOfBitStream = true;
            }
            this.streamState.clear();
            this.vorbisBlock.clear();
            this.oggInfo.clear();
        }
        this.syncState.data = null;
        this.endOfStream = true;
    }

    @Override
    public int read() {
        if (this.readIndex >= this.pcmLength) {
            this.pcmLength = 0;
            this.readPcm();
            this.readIndex = 0;
            if (this.pcmLength == 0) {
                return -1;
            }
        }
        int value = this.pcmBuffer[this.readIndex];
        if (value < 0) {
            value += 256;
        }
        ++this.readIndex;
        return value;
    }

    public boolean atEnd() {
        return this.endOfStream && this.readIndex >= this.pcmLength;
    }

    @Override
    public int read(byte[] target, int offset, int length) {
        for (int i = 0; i < length; ++i) {
            int value = this.read();
            if (value < 0) {
                if (i == 0) {
                    return -1;
                }
                return i;
            }
            target[i] = (byte)value;
        }
        return length;
    }

    @Override
    public int read(byte[] target) {
        return this.read(target, 0, target.length);
    }

    @Override
    public void close() {
        StreamUtils.closeQuietly(this.input);
    }
}

