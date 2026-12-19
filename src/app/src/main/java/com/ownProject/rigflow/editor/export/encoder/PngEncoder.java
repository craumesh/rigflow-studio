package com.ownProject.rigflow.editor.export.encoder;

import com.ownProject.rigflow.editor.export.ExportOperation;
import java.io.Closeable;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

public final class PngEncoder implements Closeable {
    private static final byte[] SIGNATURE = new byte[]{-119, 80, 78, 71, 13, 10, 26, 10};
    public final PngChunkWriter pngChunkWriter = new PngChunkWriter(65536);
    public final Deflater deflater = new Deflater();
    private final DeflaterOutputStream deflaterOutputStream;
    private ExportOperation exportOperation;
    public DataOutputStream dataOutputStream;
    private int width;
    private int height;
    private byte[] lineOut;
    private byte[] curLine;
    private byte[] prevLine;
    private boolean flipY;
    private int sequenceNumber;

    public PngEncoder() {
        this.deflater.setLevel(6);
        this.deflaterOutputStream = new DeflaterOutputStream(this.pngChunkWriter, this.deflater);
    }

    public void start(ExportOperation operation, OutputStream outputStream, int imageWidth, int imageHeight, int compressionLevel, boolean flip) throws IOException {
        this.exportOperation = operation;
        this.dataOutputStream = new DataOutputStream(outputStream);
        this.width = imageWidth;
        this.height = imageHeight;
        this.deflater.setLevel(compressionLevel);
        this.flipY = flip;
        int lineLength = imageWidth << 2;
        if (this.lineOut == null || this.lineOut.length < lineLength) {
            this.lineOut = new byte[lineLength];
            this.curLine = new byte[lineLength];
            this.prevLine = new byte[lineLength];
        }
        this.sequenceNumber = 0;
        this.dataOutputStream.write(SIGNATURE);
        this.pngChunkWriter.writeInt(1229472850);
        this.pngChunkWriter.writeInt(imageWidth);
        this.pngChunkWriter.writeInt(imageHeight);
        this.pngChunkWriter.writeByte(8);
        this.pngChunkWriter.writeByte(6);
        this.pngChunkWriter.writeByte(0);
        this.pngChunkWriter.writeByte(0);
        this.pngChunkWriter.writeByte(0);
        this.pngChunkWriter.endChunk(this.dataOutputStream);
    }

    public void writeImage(ByteBuffer pixels) throws IOException {
        this.pngChunkWriter.writeInt(1229209940);
        this.writeImageData(pixels, 0, 0, this.width, this.height);
    }

    public void writeFrame(ByteBuffer pixels, int frameX, int frameY, int frameWidth, int frameHeight, int disposeOp, int blendOp, int delayNum, int delayDen) throws IOException {
        if (this.sequenceNumber == 0) {
            frameX = 0;
            frameY = 0;
            frameWidth = this.width;
            frameHeight = this.height;
        }
        this.pngChunkWriter.writeInt(1717785676);
        this.pngChunkWriter.writeInt(this.sequenceNumber++);
        this.pngChunkWriter.writeInt(frameWidth);
        this.pngChunkWriter.writeInt(frameHeight);
        this.pngChunkWriter.writeInt(frameX);
        this.pngChunkWriter.writeInt(frameY);
        this.pngChunkWriter.writeShort(delayNum);
        this.pngChunkWriter.writeShort(delayDen);
        this.pngChunkWriter.writeByte(disposeOp - 1);
        this.pngChunkWriter.writeByte(blendOp - 1);
        this.pngChunkWriter.endChunk(this.dataOutputStream);
        if (this.sequenceNumber == 1) {
            this.pngChunkWriter.writeInt(1229209940);
        } else {
            this.pngChunkWriter.writeInt(1717846356);
            this.pngChunkWriter.writeInt(this.sequenceNumber++);
        }
        this.writeImageData(pixels, frameX, frameY, frameWidth, frameHeight);
    }

    private void writeImageData(ByteBuffer pixels, int regionX, int regionY, int regionWidth, int regionHeight) throws IOException {
        this.deflater.reset();
        int byteX = regionX << 2;
        byte[] lineOutBuffer = this.lineOut;
        byte[] curLineBuffer = this.curLine;
        byte[] prevLineBuffer = this.prevLine;
        int lineStride = this.width << 2;
        int rowBytes = regionWidth << 2;
        for (int j = 0; j < regionHeight; ++j) {
            if (this.exportOperation.isCancelled()) {
                return;
            }
            int row = regionY + (this.flipY ? regionHeight - j - 1 : j);
            pixels.position(row * lineStride + byteX);
            pixels.get(curLineBuffer, 0, rowBytes);
            lineOutBuffer[0] = (byte)(curLineBuffer[0] - prevLineBuffer[0]);
            lineOutBuffer[1] = (byte)(curLineBuffer[1] - prevLineBuffer[1]);
            lineOutBuffer[2] = (byte)(curLineBuffer[2] - prevLineBuffer[2]);
            lineOutBuffer[3] = (byte)(curLineBuffer[3] - prevLineBuffer[3]);
            for (int x = 4; x < rowBytes; ++x) {
                int left = curLineBuffer[x - 4] & 0xFF;
                int up = prevLineBuffer[x] & 0xFF;
                int upLeft = prevLineBuffer[x - 4] & 0xFF;
                int estimate = left + up - upLeft;
                int distLeft = estimate - left;
                if (distLeft < 0) {
                    distLeft = -distLeft;
                }
                int distUp = estimate - up;
                if (distUp < 0) {
                    distUp = -distUp;
                }
                int distUpLeft = estimate - upLeft;
                if (distUpLeft < 0) {
                    distUpLeft = -distUpLeft;
                }
                int predictor = upLeft;
                if (distLeft <= distUp && distLeft <= distUpLeft) {
                    predictor = left;
                } else if (distUp <= distUpLeft) {
                    predictor = up;
                }
                lineOutBuffer[x] = (byte)(curLineBuffer[x] - predictor);
            }
            this.deflaterOutputStream.write(4);
            this.deflaterOutputStream.write(lineOutBuffer, 0, rowBytes);
            byte[] swap = curLineBuffer;
            curLineBuffer = prevLineBuffer;
            prevLineBuffer = swap;
        }
        pixels.position(0);
        Arrays.fill(curLineBuffer, 0, rowBytes, (byte)0);
        Arrays.fill(prevLineBuffer, 0, rowBytes, (byte)0);
        this.deflaterOutputStream.finish();
        this.pngChunkWriter.endChunk(this.dataOutputStream);
    }

    public void end() throws IOException {
        if (this.exportOperation == null) {
            return;
        }
        if (!this.exportOperation.isCancelled()) {
            this.pngChunkWriter.writeInt(1229278788);
            this.pngChunkWriter.endChunk(this.dataOutputStream);
        }
        this.dataOutputStream.close();
        this.exportOperation = null;
    }

    @Override
    public void close() throws IOException {
        if (this.dataOutputStream != null) {
            this.dataOutputStream.close();
        }
        this.deflater.end();
    }
}

