package com.ownProject.rigflow.editor.export.encoder;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.utils.StreamUtils;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.SafeTempFiles;
import com.ownProject.rigflow.editor.export.ExportPsd;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import com.ownProject.rigflow.editor.files.OptimizedByteArrayOutputStream;
import com.ownProject.rigflow.editor.lib.kryo.KryoOutput;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

public final class PsdSequenceEncoder extends ImageSequenceEncoder {
    private final Deflater deflater = new Deflater();
    private KryoOutput output;
    private int imageWidth;
    private int imageHeight;
    private int layerCount;
    private FileHandle channelDataFile;
    private FileHandle layerInfoFile;
    private KryoOutput channelOutput;
    private KryoOutput layerOutput;
    private DeflaterOutputStream deflaterStream;
    private int headerSize;

    @Override
    public void begin(ImageExportOperation imageExportOperation, OutputStream outputStream, int width, int height, int frameCount) throws IOException {
        this.output = new KryoOutput(outputStream);
        this.imageWidth = width;
        this.imageHeight = height;
        this.layerCount = frameCount;
        this.output.writeLowByte(56);
        this.output.writeLowByte(66);
        this.output.writeLowByte(80);
        this.output.writeLowByte(83);
        this.output.writeShort(1);
        for (int j = 0; j < 6; ++j) {
            this.output.writeLowByte(0);
        }
        this.output.writeShort(4);
        this.output.writeInt(height);
        this.output.writeInt(width);
        this.output.writeShort(8);
        this.output.writeShort(3);
        this.output.writeInt(0);
        this.output.writeInt(28);
        this.output.writeLowByte(56);
        this.output.writeLowByte(66);
        this.output.writeLowByte(73);
        this.output.writeLowByte(77);
        this.output.writeShort(1005);
        this.output.writeShort(0);
        this.output.writeInt(16);
        this.output.writeShort(72);
        this.output.writeShort(1);
        this.output.writeShort(1);
        this.output.writeShort(1);
        this.output.writeShort(72);
        this.output.writeShort(1);
        this.output.writeShort(1);
        this.output.writeShort(1);
        this.channelDataFile = new FileHandle(SafeTempFiles.createTempFile("psd.C", false, null));
        this.channelOutput = new KryoOutput(this.channelDataFile.write(false));
        ExportPsd settings = (ExportPsd)this.exportImage;
        if (settings.encoding.equals("ZLIB") && settings.compression > 0) {
            this.deflater.setLevel(settings.compression);
            this.deflaterStream = new DeflaterOutputStream(this.channelOutput, this.deflater);
        }
        this.layerInfoFile = new FileHandle(SafeTempFiles.createTempFile("psd.L", false, null));
        this.layerOutput = new KryoOutput(this.layerInfoFile.write(false));
    }

    @Override
    public void writeFrame(Pixmap pixmap, String layerName, int frameIndex, int digits) throws IOException {
        ByteBuffer pixels = pixmap.getPixels();
        ExportPsd settings = (ExportPsd)this.exportImage;
        int redSize;
        int greenSize;
        int blueSize;
        int alphaSize;
        if (settings.encoding.equals("RLE")) {
            redSize = this.writeRleChannel(pixels, 0);
            greenSize = this.writeRleChannel(pixels, 1);
            blueSize = this.writeRleChannel(pixels, 2);
            alphaSize = this.writeRleChannel(pixels, 3);
        } else if (settings.encoding.equals("ZLIB") && settings.compression > 0) {
            redSize = this.writeZipChannel(pixels, 0);
            greenSize = this.writeZipChannel(pixels, 1);
            blueSize = this.writeZipChannel(pixels, 2);
            alphaSize = this.writeZipChannel(pixels, 3);
        } else {
            blueSize = alphaSize = this.imageWidth * this.imageHeight;
            greenSize = alphaSize;
            redSize = alphaSize;
            KryoOutput channelOut = this.channelOutput;
            int byteCount = redSize << 2;
            for (int channel = 0; channel < 4; ++channel) {
                channelOut.writeShort(0);
                for (int j = channel; j < byteCount; j += 4) {
                    channelOut.writeByte(pixels.get(j));
                }
            }
        }
        KryoOutput out = this.layerOutput;
        out.writeInt(0);
        out.writeInt(0);
        out.writeInt(this.imageHeight);
        out.writeInt(this.imageWidth);
        out.writeShort(4);
        out.writeShort(0);
        out.writeInt(redSize + 2);
        out.writeShort(1);
        out.writeInt(greenSize + 2);
        out.writeShort(2);
        out.writeInt(blueSize + 2);
        out.writeShort(-1);
        out.writeInt(alphaSize + 2);
        out.writeLowByte(56);
        out.writeLowByte(66);
        out.writeLowByte(73);
        out.writeLowByte(77);
        out.writeLowByte(110);
        out.writeLowByte(111);
        out.writeLowByte(114);
        out.writeLowByte(109);
        out.writeLowByte(255);
        out.writeLowByte(0);
        out.writeLowByte(8);
        out.writeLowByte(0);
        if (frameIndex >= 0) {
            layerName = layerName + " " + EditorGlobals.zeroPad(frameIndex, digits);
        }
        if (layerName.length() > 256) {
            layerName = layerName.substring(0, 256);
        }
        int padding = 4 - (layerName.length() + 1) % 4;
        out.writeInt(49 + layerName.length() + padding);
        out.writeInt(0);
        out.writeInt(40);
        out.writeInt(65535);
        out.writeInt(65535);
        out.writeInt(65535);
        out.writeInt(65535);
        out.writeInt(65535);
        out.writeInt(65535);
        out.writeInt(65535);
        out.writeInt(65535);
        out.writeInt(65535);
        out.writeInt(65535);
        out.writeLowByte(layerName.length());
        out.writeBytes(layerName.getBytes("ISO-8859-1"));
        for (int j = 0; j < padding; ++j) {
            out.writeLowByte(0);
        }
    }

    @Override
    public void finish() throws IOException {
        try {
            KryoOutput out = this.output;
            if (out == null) {
                return;
            }
            if ((this.channelOutput.total() & 1) != 0) {
                this.channelOutput.writeLowByte(0);
            }
            this.channelOutput.close();
            this.layerOutput.close();
            out.writeInt(6 + this.layerOutput.total() + this.channelOutput.total() + 4);
            out.writeInt(2 + this.layerOutput.total() + this.channelOutput.total());
            out.writeShort(this.layerCount);
            StreamUtils.copyStream(this.layerInfoFile.read(), out);
            StreamUtils.copyStream(this.channelDataFile.read(), out);
            out.writeInt(0);
            int dataStart = out.total();
            ExportPsd settings = (ExportPsd)this.exportImage;
            if (settings.encoding.equals("RLE") || settings.encoding.equals("ZLIB") && settings.compression > 0) {
                out.writeShort(1);
                OptimizedByteArrayOutputStream rowBuffer = new OptimizedByteArrayOutputStream(this.imageWidth);
                int lastRunStart = this.imageWidth - 2;
                int runStart = 0;
                for (int remaining = this.imageWidth; remaining > 0; ) {
                    int runLength = remaining < 128 ? remaining : 128;
                    if (runStart <= lastRunStart) {
                        rowBuffer.write(257 - runLength);
                        rowBuffer.write(0);
                    } else {
                        rowBuffer.write(runLength - 1);
                        for (int i = 0; i < runLength; ++i) {
                            rowBuffer.write(0);
                        }
                    }
                    runStart += runLength;
                    remaining -= runLength;
                }
                int rowCount = this.imageHeight << 2;
                for (int i = 0; i < rowCount; ++i) {
                    out.writeShort(rowBuffer.size());
                }
                for (int i = 0; i < rowCount; ++i) {
                    out.writeByteRange(rowBuffer.getBuf(), 0, rowBuffer.size());
                }
            } else {
                out.writeShort(0);
                int byteCount = this.imageWidth * this.imageHeight << 2;
                for (int j = 0; j < byteCount; ++j) {
                    out.write(0);
                }
            }
            this.headerSize = out.total() - dataStart;
            out.close();
        }
        finally {
            StreamUtils.closeQuietly(this.output);
            this.output = null;
            StreamUtils.closeQuietly(this.channelOutput);
            if (this.channelDataFile != null) {
                this.channelDataFile.delete();
            }
            this.channelDataFile = null;
            this.deflaterStream = null;
            this.channelOutput = null;
            StreamUtils.closeQuietly(this.layerOutput);
            if (this.layerInfoFile != null) {
                this.layerInfoFile.delete();
            }
            this.layerInfoFile = null;
            this.layerOutput = null;
        }
    }

    @Override
    public void close() throws IOException {
        this.finish();
        this.deflater.end();
    }

    @Override
    public Color getColor() {
        Color background = ((ExportPsd)this.exportImage).background;
        return background == null ? Color.CLEAR : background;
    }

    @Override
    public String getExtension() {
        return ".psd";
    }

    @Override
    public long getHeaderSize() {
        return this.headerSize;
    }

    private int writeRleChannel(ByteBuffer pixels, int channel) throws IOException {
        KryoOutput out = this.channelOutput;
        out.writeShort(1);
        int start = out.total();
        for (int row = 0; row < this.imageHeight; ++row) {
            out.writeShort(this.measureRleRow(pixels, (row * this.imageWidth << 2) + channel, this.imageWidth << 2));
        }
        for (int row = 0; row < this.imageHeight; ++row) {
            this.writeRleRow(pixels, (row * this.imageWidth << 2) + channel, this.imageWidth << 2, out);
        }
        return out.total() - start;
    }

    private int writeZipChannel(ByteBuffer pixels, int offset) throws IOException {
        this.channelOutput.writeShort(2);
        this.deflater.reset();
        DeflaterOutputStream stream = this.deflaterStream;
        int end = this.imageWidth * this.imageHeight << 2;
        while (offset < end) {
            stream.write(pixels.get(offset));
            offset += 4;
        }
        stream.finish();
        return (int)this.deflater.getBytesWritten();
    }

    private void writeRleRow(ByteBuffer pixels, int offset, int length, OutputStream outputStream) throws IOException {
        int end = offset + length;
        int repeatLimit = end - 8;
        int literalLimit = end - 12;
        int position = offset;
        while (length > 0) {
            int chunkEnd = position + (length < 512 ? length : 512);
            int scan;
            int runBytes;
            if (position <= repeatLimit && pixels.get(position + 4) == pixels.get(position)) {
                int repeated = pixels.get(position);
                for (scan = position + 8; scan < chunkEnd && pixels.get(scan) == repeated; scan += 4) {
                }
                runBytes = scan - position;
                outputStream.write(257 - (runBytes >> 2));
                outputStream.write(repeated);
            } else {
                for (scan = position; scan < chunkEnd && (scan > literalLimit || pixels.get(scan) != pixels.get(scan + 4) || pixels.get(scan) != pixels.get(scan + 8)); scan += 4) {
                }
                runBytes = scan - position;
                outputStream.write((runBytes >> 2) - 1);
                for (int i = position; i < scan; i += 4) {
                    outputStream.write(pixels.get(i));
                }
            }
            position = scan;
            length -= runBytes;
        }
    }

    private int measureRleRow(ByteBuffer pixels, int offset, int length) {
        int size = 0;
        int end = offset + length;
        int repeatLimit = end - 8;
        int literalLimit = end - 12;
        int position = offset;
        while (length > 0) {
            int chunkEnd = position + (length < 512 ? length : 512);
            int scan;
            int runBytes;
            if (position <= repeatLimit && pixels.get(position + 4) == pixels.get(position)) {
                byte repeated = pixels.get(position);
                for (scan = position + 8; scan < chunkEnd && pixels.get(scan) == repeated; scan += 4) {
                }
                runBytes = scan - position;
                size += 2;
            } else {
                for (scan = position; scan < chunkEnd && (scan > literalLimit || pixels.get(scan) != pixels.get(scan + 4) || pixels.get(scan) != pixels.get(scan + 8)); scan += 4) {
                }
                runBytes = scan - position;
                size += 1 + (runBytes >> 2);
            }
            position = scan;
            length -= runBytes;
        }
        return size;
    }
}

