package com.ownProject.rigflow.editor.lib.media;

import java.awt.image.IndexColorModel;
import java.io.IOException;

public final class QuickTimeOutputStreamWrite extends QuickTimeTrack {
    public float videoQuality;
    protected int videoWidth;
    protected int videoHeight;
    protected int videoDepth;
    private IndexColorModel indexColorModel;
    private QuickTimeStreamBase movieStream;

    public QuickTimeOutputStreamWrite(QuickTimeStreamBase stream) {
        super(stream, MediaType.VIDEO);
        this.movieStream = stream;
        this.videoQuality = 0.97f;
        this.videoWidth = -1;
        this.videoHeight = -1;
        this.videoDepth = -1;
    }

    @Override
    protected void writeMediaInformationHeaderAtom(QuickTimeSubCompositeAtom minfAtom) throws IOException {
        QuickTimeDataAtom vmhdAtom = new QuickTimeDataAtom(this.movieStream, "vmhd");
        minfAtom.add(vmhdAtom);
        QuickTimeCompositeAtomWriteFilterOutputStream vmhdOut = vmhdAtom.getOutputStream();
        vmhdOut.write(0);
        vmhdOut.write(0);
        vmhdOut.write(0);
        vmhdOut.write(1);
        vmhdOut.writeShort(64);
        vmhdOut.writeUShort(0);
        vmhdOut.writeUShort(0);
        vmhdOut.writeUShort(0);
    }

    @Override
    protected void writeSampleDescriptionAtom(QuickTimeSubCompositeAtom stblAtom) throws IOException {
        QuickTimeSubCompositeAtom stsdAtom = new QuickTimeSubCompositeAtom(this.movieStream, "stsd");
        stblAtom.add(stsdAtom);
        QuickTimeCompositeAtomWriteFilterOutputStream stsdOut = stsdAtom.getOutputStream();
        stsdOut.write(0);
        stsdOut.write(0);
        stsdOut.write(0);
        stsdOut.write(0);
        stsdOut.writeInt(1);
        stsdOut.writeInt(86);
        stsdOut.writeType(this.mediaCompressionType);
        stsdOut.write(new byte[6]);
        stsdOut.writeShort(1);
        stsdOut.writeShort(0);
        stsdOut.writeShort(0);
        stsdOut.writeType("java");
        stsdOut.writeInt(0);
        stsdOut.writeInt(512);
        stsdOut.writeUShort(this.videoWidth);
        stsdOut.writeUShort(this.videoHeight);
        stsdOut.writeFixed16D16(72.0);
        stsdOut.writeFixed16D16(72.0);
        stsdOut.writeInt(0);
        stsdOut.writeShort(1);
        stsdOut.writeFixedPString(this.mediaCompressorName, 32);
        stsdOut.writeShort(this.videoDepth);
        stsdOut.writeShort(this.indexColorModel == null ? -1 : 0);
        if (this.indexColorModel != null) {
            QuickTimeDataAtom ctabAtom = new QuickTimeDataAtom(this.movieStream, "ctab");
            stsdAtom.add(ctabAtom);
            QuickTimeCompositeAtomWriteFilterOutputStream outputStream = ctabAtom.getOutputStream();
            outputStream.writeUInt(0L);
            outputStream.writeUShort(32768);
            outputStream.writeUShort(this.indexColorModel.getMapSize() - 1);
            int colorCount = this.indexColorModel.getMapSize();
            for (int j = 0; j < colorCount; ++j) {
                outputStream.writeUShort(0);
                outputStream.writeUShort(this.indexColorModel.getRed(j) << 8 | this.indexColorModel.getRed(j));
                outputStream.writeUShort(this.indexColorModel.getGreen(j) << 8 | this.indexColorModel.getGreen(j));
                outputStream.writeUShort(this.indexColorModel.getBlue(j) << 8 | this.indexColorModel.getBlue(j));
            }
        }
    }
}

