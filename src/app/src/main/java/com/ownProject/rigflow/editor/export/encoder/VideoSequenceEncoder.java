package com.ownProject.rigflow.editor.export.encoder;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.SafeTempFiles;
import com.ownProject.rigflow.editor.export.ExportJpeg;
import com.ownProject.rigflow.editor.export.ExportVideo;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import com.ownProject.rigflow.editor.files.NullOutputStream;
import com.ownProject.rigflow.editor.images.ImageIoUtils;
import com.ownProject.rigflow.editor.lib.media.CodecBufferFlag;
import com.ownProject.rigflow.editor.lib.media.MediaBuffer;
import com.ownProject.rigflow.editor.lib.media.MediaFormat;
import com.ownProject.rigflow.editor.lib.media.MovieWriter;
import com.ownProject.rigflow.editor.lib.media.Rational;
import com.ownProject.rigflow.editor.lib.media.VideoFormatKeys;
import com.ownProject.rigflow.editor.playback.AnimationPlaybackController;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import javax.imageio.stream.FileCacheImageOutputStream;
import javax.imageio.stream.ImageOutputStream;

public abstract class VideoSequenceEncoder extends ImageSequenceEncoder {
    private final String[] videoEncodingNames;
    private final MediaFormat[] videoSupportedFormats;
    protected MovieWriter movieWriter;
    private MediaBuffer mediaBuffer;
    private ImageExportOperation exportOperation;
    private JpegExportEncoder jpegExportEncoder;
    private File tempDirectory;

    public VideoSequenceEncoder(String[] encodingNames, MediaFormat[] supportedFormats) {
        this.videoEncodingNames = encodingNames;
        this.videoSupportedFormats = supportedFormats;
    }

    protected abstract MovieWriter createMovieWriter(ImageOutputStream imageOutputStream) throws IOException;

    protected abstract void addAudioTrack() throws IOException;

    protected abstract void writeAudioSamples(byte[] bytes, int offset, int length) throws IOException;

    @Override
    public final void begin(ImageExportOperation imageExportOperation, OutputStream outputStream, int width, int height, int frameCount) throws IOException {
        this.exportOperation = imageExportOperation;
        this.tempDirectory = SafeTempFiles.createTempDirectory("video", false);
        this.movieWriter = this.createMovieWriter(new FileCacheImageOutputStream(outputStream, this.tempDirectory));
        ExportVideo settings = (ExportVideo)this.exportImage;
        int encodingIndex = EditorGlobals.indexOf(settings.encoding, this.videoEncodingNames);
        if (encodingIndex == -1) {
            throw new RuntimeException("Unknown encoding: " + settings.encoding);
        }
        MediaFormat videoFormat = new MediaFormat(VideoFormatKeys.FRAME_RATE_KEY, new Rational((int)(settings.fps * 1000.0f), 1000L), VideoFormatKeys.WIDTH_KEY, width, VideoFormatKeys.HEIGHT_KEY, height, VideoFormatKeys.DEPTH_KEY, settings.background != null && settings.background.a == 1.0f ? 24 : 32).append(this.videoSupportedFormats[encodingIndex]);
        this.movieWriter.addTrack(videoFormat);
        if (settings.encoding.equals("JPEG")) {
            MediaFormat jpegFormat = this.movieWriter.getFormat(0);
            jpegFormat.properties.put(VideoFormatKeys.QUALITY_KEY, settings.quality / 100.0f);
        }
        if (settings.encoding.equals("PNG")) {
            MediaFormat pngFormat = this.movieWriter.getFormat(0);
            pngFormat.properties.put(VideoFormatKeys.PLAN_KEY, imageExportOperation);
        }
        this.mediaBuffer = new MediaBuffer();
        this.mediaBuffer.mediaFormat = new MediaFormat(VideoFormatKeys.ENCODING_KEY, "image", VideoFormatKeys.DATA_CLASS_KEY, BufferedImage.class).append(videoFormat);
        this.mediaBuffer.sampleDuration = ((Rational)videoFormat.get(VideoFormatKeys.FRAME_RATE_KEY)).inverse();
        CodecBufferFlag codecBufferFlag = CodecBufferFlag.KEYFRAME;
        this.mediaBuffer.setFlag(codecBufferFlag, true);
        if (imageExportOperation.hasAudio && !imageExportOperation.isPreview) {
            this.addAudioTrack();
        }
    }

    @Override
    public final void writeAudio(AnimationPlaybackController controller, float startTime, float endTime) throws IOException {
        if (!controller.hasAudio || this.exportOperation.isPreview) {
            return;
        }
        byte[] bytes = EditorGlobals.editor.audioManager.mixAudio(controller.animations, endTime);
        int startByte = (int)(startTime * 44100.0f * 2.0f * 2.0f);
        int frameSize = 4;
        int byteLength = (int)EditorGlobals.ceilSnap((endTime - startTime) * 44100.0f * 2.0f * 2.0f);
        startByte -= startByte % frameSize;
        byteLength -= byteLength % frameSize;
        byteLength = Math.min(byteLength + startByte, bytes.length) - startByte;
        this.writeAudioSamples(bytes, startByte, byteLength);
    }

    @Override
    public final void writeFrame(Pixmap pixmap, String name, int frame, int endFrame) throws IOException {
        ExportVideo settings = (ExportVideo)this.exportImage;
        if (settings.encoding.equals("PNG")) {
            this.mediaBuffer.sampleData = pixmap;
        } else {
            if (!(this.mediaBuffer.sampleData instanceof BufferedImage)) {
                this.mediaBuffer.sampleData = null;
            }
            this.mediaBuffer.sampleData = ImageIoUtils.toBufferedImage(pixmap, settings.background == null || settings.background.a < 1.0f, (BufferedImage)this.mediaBuffer.sampleData);
        }
        this.movieWriter.write(0, this.mediaBuffer);
        if (this.exportOperation.isPreview && settings.encoding.equals("JPEG")) {
            if (this.jpegExportEncoder == null) {
                this.jpegExportEncoder = new JpegExportEncoder();
                ExportJpeg jpegSettings = new ExportJpeg();
                this.jpegExportEncoder.exportImage = jpegSettings;
            }
            ((ExportJpeg)this.jpegExportEncoder.exportImage).quality = settings.quality;
            this.jpegExportEncoder.begin(this.exportOperation, NullOutputStream.nullOutputStream, pixmap.getWidth(), pixmap.getHeight(), 1);
            this.jpegExportEncoder.writeFrame(pixmap, name, 0, 0);
            this.jpegExportEncoder.finish();
        }
    }

    @Override
    public final void finish() throws IOException {
        if (this.movieWriter != null) {
            this.movieWriter.close();
        }
        if (this.tempDirectory != null) {
            new FileHandle(this.tempDirectory).deleteDirectory();
        }
        this.exportOperation = null;
        this.movieWriter = null;
        this.tempDirectory = null;
    }

    @Override
    public void close() throws IOException {
        this.finish();
        if (this.mediaBuffer != null) {
            if (this.mediaBuffer.sampleData instanceof BufferedImage) {
                ((BufferedImage)this.mediaBuffer.sampleData).flush();
            }
            this.mediaBuffer = null;
        }
        if (this.jpegExportEncoder != null) {
            this.jpegExportEncoder.close();
        }
    }

    @Override
    public final Color getColor() {
        Color background = ((ExportVideo)this.exportImage).background;
        return background == null ? Color.CLEAR : background;
    }
}

