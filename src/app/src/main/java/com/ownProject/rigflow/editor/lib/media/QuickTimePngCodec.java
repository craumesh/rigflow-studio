package com.ownProject.rigflow.editor.lib.media;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.utils.StreamUtils;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportImage;
import com.ownProject.rigflow.editor.export.ExportVideo;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import com.ownProject.rigflow.editor.export.encoder.PngEncoder;
import com.ownProject.rigflow.editor.files.OptimizedByteArrayOutputStream;
import java.io.IOException;

public class QuickTimePngCodec extends AbstractVideoCodec {
    private PngEncoder pngEncoder;
    private OptimizedByteArrayOutputStream outputStream;

    public QuickTimePngCodec() {
        super(new MediaFormat[]{new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image")}, new MediaFormat[]{new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "png ", VideoFormatKeys.DATA_CLASS_KEY, byte[].class), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, "png ", VideoFormatKeys.DATA_CLASS_KEY, byte[].class)});
    }

    @Override
    public final MediaFormat setOutputFormat(MediaFormat format) {
        String mimeType = (String)format.getOrDefault(VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime");
        if (mimeType != null && !mimeType.equals("video/avi")) {
            return super.setOutputFormat(new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "png ", VideoFormatKeys.DATA_CLASS_KEY, byte[].class).append(format));
        }
        return super.setOutputFormat(new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, "png ", VideoFormatKeys.DATA_CLASS_KEY, byte[].class).append(format));
    }

    @Override
    public final int process(MediaBuffer inputBuffer, MediaBuffer outputBuffer) {
        outputBuffer.setMetaTo(inputBuffer);
        outputBuffer.mediaFormat = this.outputFormat;
        if (inputBuffer.isFlag(CodecBufferFlag.DISCARD)) {
            return 0;
        }
        if (!(inputBuffer.sampleData instanceof Pixmap)) {
            outputBuffer.setFlag(CodecBufferFlag.DISCARD, true);
            return 1;
        }
        Pixmap sampleData = (Pixmap)inputBuffer.sampleData;
        try {
            if (this.pngEncoder == null) {
                this.pngEncoder = new PngEncoder();
                this.outputStream = new OptimizedByteArrayOutputStream(4096);
            }
            ImageExportOperation exportOperation = (ImageExportOperation)this.outputFormat.get(VideoFormatKeys.PLAN_KEY);
            ExportImage exportImage = exportOperation.exportImage;
            if (!(exportImage instanceof ExportVideo)) {
                throw new RuntimeException();
            }
            ExportVideo exportVideo = (ExportVideo)exportImage;
            this.pngEncoder.start(exportOperation, this.outputStream, sampleData.getWidth(), sampleData.getHeight(), exportVideo.compression, false);
            this.pngEncoder.writeImage(sampleData.getPixels());
            this.pngEncoder.end();
            outputBuffer.setFlag(CodecBufferFlag.KEYFRAME, true);
            outputBuffer.sampleData = this.outputStream.getBuf();
            outputBuffer.offset = 0;
            outputBuffer.length = this.outputStream.size();
            this.outputStream.reset();
            return 0;
        }
        catch (IOException e) {
            EditorGlobals.logWarning("PNG codec failed: ", e);
            if (this.pngEncoder != null) {
                StreamUtils.closeQuietly(this.pngEncoder);
                this.pngEncoder = null;
            }
            this.outputStream = null;
            outputBuffer.setFlag(CodecBufferFlag.DISCARD, true);
            return 1;
        }
    }
}

