package com.ownProject.rigflow.editor.lib.media;

import java.util.ArrayList;

public abstract class AviTrack {
    protected MediaFormat mediaFormat;
    protected ArrayList<AviSample> samples;
    protected int syncInterval = 30;
    protected String twoCC;
    protected final AviTrackType aviTrackType;
    protected String fourCC;
    protected int flags;
    protected int priority = 0;
    protected int language = 0;
    protected long initialFrames = 0L;
    protected long scale = 1L;
    protected long rate = 30L;
    protected long startTime = 0L;
    protected long length;
    protected int quality = -1;
    int frameLeft;
    int frameTop;
    int frameRight;
    int frameBottom;
    protected AviFixedSizeDataChunk strhChunk;
    protected AviFixedSizeDataChunk strfChunk;
    protected String name;
    protected MediaCodec mediaCodec;
    protected MediaBuffer outputBuffer;
    protected ArrayList<RiffChunk> extraHeaders;

    public AviTrack(int trackIndex, AviTrackType trackType, String handlerFourCC) {
        this.aviTrackType = trackType;
        this.twoCC = "00" + Integer.toString(trackIndex);
        this.twoCC = this.twoCC.substring(this.twoCC.length() - 2);
        this.fourCC = handlerFourCC;
        this.samples = new ArrayList<>();
        this.extraHeaders = new ArrayList<>();
    }

    public abstract long getStrfSize();

    public abstract String getSampleChunkType(boolean isKeyframe);

    public void addSample(AviSample sample) {
        if (!this.samples.isEmpty()) {
            sample.timeStamp = this.samples.get(this.samples.size() - 1).timeStamp + this.samples.get(this.samples.size() - 1).duration;
        }
        this.samples.add(sample);
        ++this.length;
    }
}

