package com.ownProject.rigflow.editor.export.encoder;

import com.ownProject.rigflow.editor.lib.media.MediaFormat;
import com.ownProject.rigflow.editor.lib.media.MovieWriter;
import com.ownProject.rigflow.editor.lib.media.QuickTimeWriter;
import java.io.IOException;
import java.nio.ByteOrder;
import javax.imageio.stream.ImageOutputStream;

public final class MovVideoEncoder extends VideoSequenceEncoder {
    public static final String[] encodingNames = new String[]{"JPEG", "PNG", "RAW", "RLE", "TSCC"};
    private static final MediaFormat[] supportedFormats = new MediaFormat[]{QuickTimeWriter.VIDEO_JPEG, QuickTimeWriter.VIDEO_PNG, QuickTimeWriter.VIDEO_RAW, QuickTimeWriter.VIDEO_ANIMATION, QuickTimeWriter.VIDEO_TSCC};

    public MovVideoEncoder() {
        super(encodingNames, supportedFormats);
    }

    @Override
    public MovieWriter createMovieWriter(ImageOutputStream imageOutputStream) throws IOException {
        return new QuickTimeWriter(imageOutputStream);
    }

    @Override
    protected void addAudioTrack() throws IOException {
        ((QuickTimeWriter)this.movieWriter).addAudioTrack("sowt", 44100L, 44100.0, 2, 16, false, 1, 2, true, ByteOrder.BIG_ENDIAN);
    }

    @Override
    protected void writeAudioSamples(byte[] bytes, int offset, int length) throws IOException {
        ((QuickTimeWriter)this.movieWriter).writeSamples(1, length / 4, bytes, offset, length, 1L, true);
    }

    @Override
    public String getExtension() {
        return ".mov";
    }
}

