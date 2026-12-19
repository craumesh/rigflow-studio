package com.ownProject.rigflow.editor.lib.media;

import java.awt.image.IndexColorModel;

public final class AviVideoTrack extends AviTrack {
    public float videoQuality;
    protected IndexColorModel palette;
    protected IndexColorModel previousPalette;
    int planes;
    int bitCount;
    public String sampleChunkType;

    public AviVideoTrack(int trackIndex, String handlerFourCC, MediaFormat format) {
        super(trackIndex, AviTrackType.VIDEO, handlerFourCC);
        this.videoQuality = 0.97f;
        this.mediaFormat = format;
        this.sampleChunkType = format != null && ((String)format.get(VideoFormatKeys.ENCODING_KEY)).equals("DIB ") ? this.twoCC + "db" : this.twoCC + "dc";
    }

    @Override
    public long getStrfSize() {
        return this.palette == null ? 40L : (long)(40 + (this.palette.getMapSize() << 2));
    }

    @Override
    public String getSampleChunkType(boolean isKeyframe) {
        return this.sampleChunkType;
    }
}

