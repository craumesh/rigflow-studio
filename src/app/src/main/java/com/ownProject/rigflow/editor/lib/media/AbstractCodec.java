package com.ownProject.rigflow.editor.lib.media;

import java.util.ArrayList;

public abstract class AbstractCodec implements MediaCodec {
    private MediaFormat[] inputFormats;
    private MediaFormat[] outputFormats;
    private MediaFormat inputFormat;
    protected MediaFormat outputFormat;
    protected String name = "unnamed codec";

    public AbstractCodec(MediaFormat[] supportedInputFormats, MediaFormat[] supportedOutputFormats) {
        this.inputFormats = supportedInputFormats;
        this.outputFormats = supportedOutputFormats;
    }

    @Override
    public final MediaFormat setInputFormat(MediaFormat format) {
        if (format != null) {
            for (MediaFormat supportedFormat : this.inputFormats.clone()) {
                if (!supportedFormat.matches(format)) continue;
                this.inputFormat = supportedFormat.append(format);
                return this.inputFormat;
            }
        }
        this.inputFormat = null;
        return null;
    }

    @Override
    public MediaFormat setOutputFormat(MediaFormat format) {
        ArrayList<MediaFormat> derivedFormats = new ArrayList<MediaFormat>(this.outputFormats.length);
        for (MediaFormat supportedFormat : this.outputFormats) {
            derivedFormats.add(format == null ? supportedFormat : supportedFormat.append(format));
        }
        for (MediaFormat candidate : derivedFormats.toArray(new MediaFormat[derivedFormats.size()])) {
            if (!candidate.matches(format)) continue;
            this.outputFormat = format;
            return candidate;
        }
        this.outputFormat = null;
        return null;
    }

    @Override
    public final MediaFormat getOutputFormat() {
        return this.outputFormat;
    }

    public String toString() {
        String className = this.getClass().getName();
        int dotIndex = className.lastIndexOf('.');
        return className.substring(dotIndex + 1) + "{inputFormat=" + this.inputFormat + ", outputFormat=" + this.outputFormat + '}';
    }
}

