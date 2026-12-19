package com.ownProject.rigflow.editor.export.encoder;

import com.ownProject.rigflow.editor.lib.media.AviWriter;
import com.ownProject.rigflow.editor.lib.media.MediaFormat;
import com.ownProject.rigflow.editor.lib.media.MovieWriter;
import java.io.IOException;
import javax.imageio.stream.ImageOutputStream;

public final class AviVideoEncoder extends VideoSequenceEncoder {
    public static final String[] encodingNames = new String[]{"JPEG", "PNG", "RAW", "TSCC"};
    private static final MediaFormat[] supportedFormats = new MediaFormat[]{AviWriter.VIDEO_JPEG, AviWriter.VIDEO_PNG, AviWriter.VIDEO_RAW, AviWriter.VIDEO_SCREEN_CAPTURE};

    public AviVideoEncoder() {
        super(encodingNames, supportedFormats);
    }

    @Override
    public MovieWriter createMovieWriter(ImageOutputStream imageOutputStream) throws IOException {
        return new AviWriter(imageOutputStream);
    }

    @Override
    protected void addAudioTrack() throws IOException {
        ((AviWriter)this.movieWriter).addAudioTrack(1, 1L, 44100L, 2, 16, false, 1, 2);
    }

    @Override
    protected void writeAudioSamples(byte[] data, int offset, int length) throws IOException {
        ((AviWriter)this.movieWriter).writeSamples(1, length / 4, data, offset, length, true);
    }

    @Override
    public String getExtension() {
        return ".avi";
    }
}

