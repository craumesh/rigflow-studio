package com.ownProject.rigflow.editor.lib.media;

import java.util.EnumSet;

public final class MediaBuffer {
    public EnumSet<CodecBufferFlag> flags = EnumSet.noneOf(CodecBufferFlag.class);
    private int track;
    public Object header;
    public Object sampleData;
    public int offset;
    public int length;
    public Rational sampleDuration;
    private Rational timeStamp;
    public MediaFormat mediaFormat;
    public int sampleCount = 1;

    public void setMetaTo(MediaBuffer source) {
        this.flags = EnumSet.copyOf(source.flags);
        this.track = source.track;
        this.sampleDuration = source.sampleDuration;
        this.timeStamp = source.timeStamp;
        this.mediaFormat = source.mediaFormat;
        this.sampleCount = source.sampleCount;
        this.mediaFormat = source.mediaFormat;
    }

    public boolean isFlag(CodecBufferFlag flag) {
        return this.flags.contains(flag);
    }

    public void setFlag(CodecBufferFlag bufferFlag, boolean enabled) {
        if (enabled) {
            this.flags.add(bufferFlag);
        } else {
            this.flags.remove(bufferFlag);
        }
    }
}

