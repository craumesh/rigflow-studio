package com.ownProject.rigflow.editor.lib.media;

public final class AviAudioTrack extends AviTrack {
    protected int formatTag;
    protected int channels;
    protected long samplesPerSec;
    protected long avgBytesPerSec;
    protected int blockAlign;
    protected int bitsPerSample;
    private String sampleChunkFourCC;

    public AviAudioTrack(int trackIndex, String fourCC) {
        super(trackIndex, AviTrackType.AUDIO, fourCC);
        this.sampleChunkFourCC = this.twoCC + "wb";
    }

    @Override
    public long getStrfSize() {
        return 18L;
    }

    @Override
    public String getSampleChunkType(boolean isSync) {
        return this.sampleChunkFourCC;
    }
}

