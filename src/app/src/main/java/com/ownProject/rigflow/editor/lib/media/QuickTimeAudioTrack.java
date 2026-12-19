package com.ownProject.rigflow.editor.lib.media;

import java.io.IOException;

public final class QuickTimeAudioTrack extends QuickTimeTrack {
    protected int soundNumberOfChannels;
    protected int soundSampleSize;
    protected int soundCompressionId;
    protected long soundSamplesPerPacket;
    protected int soundBytesPerPacket;
    protected int soundBytesPerFrame;
    protected int soundBytesPerSample;
    protected double soundSampleRate;
    private byte[] stsdExtensions;
    private QuickTimeStreamBase movieStream;

    public QuickTimeAudioTrack(QuickTimeStreamBase stream) {
        super(stream, MediaType.AUDIO);
        this.movieStream = stream;
        this.stsdExtensions = new byte[0];
    }

    @Override
    protected void writeMediaInformationHeaderAtom(QuickTimeSubCompositeAtom minfAtom) throws IOException {
        QuickTimeDataAtom smhdAtom = new QuickTimeDataAtom(this.movieStream, "smhd");
        minfAtom.add(smhdAtom);
        QuickTimeCompositeAtomWriteFilterOutputStream smhdOut = smhdAtom.getOutputStream();
        smhdOut.write(0);
        smhdOut.write(0);
        smhdOut.write(0);
        smhdOut.write(0);
        smhdOut.writeFixed8D8(0.0f);
        smhdOut.writeUShort(0);
    }

    @Override
    protected void writeSampleDescriptionAtom(QuickTimeSubCompositeAtom stblAtom) throws IOException {
        QuickTimeDataAtom stsdAtom = new QuickTimeDataAtom(this.movieStream, "stsd");
        stblAtom.add(stsdAtom);
        QuickTimeCompositeAtomWriteFilterOutputStream stsdOut = stsdAtom.getOutputStream();
        stsdOut.write(0);
        stsdOut.write(0);
        stsdOut.write(0);
        stsdOut.write(0);
        stsdOut.writeInt(1);
        stsdOut.writeUInt(52 + this.stsdExtensions.length);
        stsdOut.writeType(this.mediaCompressionType);
        stsdOut.write(new byte[6]);
        stsdOut.writeUShort(1);
        stsdOut.writeUShort(1);
        stsdOut.writeUShort(0);
        stsdOut.writeUInt(0L);
        stsdOut.writeUShort(this.soundNumberOfChannels);
        stsdOut.writeUShort(this.soundSampleSize);
        stsdOut.writeUShort(this.soundCompressionId);
        stsdOut.writeUShort(0);
        stsdOut.writeFixed16D16(this.soundSampleRate);
        stsdOut.writeUInt(this.soundSamplesPerPacket);
        stsdOut.writeUInt(this.soundBytesPerPacket);
        stsdOut.writeUInt(this.soundBytesPerFrame);
        stsdOut.writeUInt(this.soundBytesPerSample);
        stsdOut.write(this.stsdExtensions);
    }
}

