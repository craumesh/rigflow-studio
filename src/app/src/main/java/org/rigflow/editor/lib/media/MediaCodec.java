package org.rigflow.editor.lib.media;

public interface MediaCodec {
    MediaFormat setInputFormat(MediaFormat format);

    MediaFormat setOutputFormat(MediaFormat format);

    MediaFormat getOutputFormat();

    int process(MediaBuffer inputBuffer, MediaBuffer outputBuffer);
}

