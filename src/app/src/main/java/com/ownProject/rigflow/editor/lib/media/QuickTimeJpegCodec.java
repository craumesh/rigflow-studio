package com.ownProject.rigflow.editor.lib.media;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;

public class QuickTimeJpegCodec extends AbstractVideoCodec {
    private ByteArrayImageOutputStream byteArrayImageOutputStream;

    public QuickTimeJpegCodec() {
        super(new MediaFormat[]{new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image"), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "jpeg", VideoFormatKeys.COMPRESSOR_NAME_KEY, "Photo - JPEG", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.DEPTH_KEY, 24), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, "MJPG", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.DEPTH_KEY, 24)}, new MediaFormat[]{new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "Java", VideoFormatKeys.ENCODING_KEY, "image"), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/quicktime", VideoFormatKeys.ENCODING_KEY, "jpeg", VideoFormatKeys.COMPRESSOR_NAME_KEY, "Photo - JPEG", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.DEPTH_KEY, 24), new MediaFormat(VideoFormatKeys.MEDIA_TYPE_KEY, MediaType.VIDEO, VideoFormatKeys.MIME_TYPE_KEY, "video/avi", VideoFormatKeys.ENCODING_KEY, "MJPG", VideoFormatKeys.DATA_CLASS_KEY, byte[].class, VideoFormatKeys.DEPTH_KEY, 24)});
        this.name = "JPEG Codec";
    }

    @Override
    public final int process(MediaBuffer inputBuffer, MediaBuffer outputBuffer) {
        return this.encode(inputBuffer, outputBuffer);
    }

    private int encode(MediaBuffer inputBuffer, MediaBuffer outputBuffer) {
        outputBuffer.setMetaTo(inputBuffer);
        outputBuffer.mediaFormat = this.outputFormat;
        if (inputBuffer.isFlag(CodecBufferFlag.DISCARD)) {
            return 0;
        }
        BufferedImage image = inputBuffer.sampleData instanceof BufferedImage ? (BufferedImage)inputBuffer.sampleData : null;
        if (image == null) {
            outputBuffer.setFlag(CodecBufferFlag.DISCARD, true);
            return 1;
        }
        ByteArrayImageOutputStream byteArrayImageOutputStream;
        if (outputBuffer.sampleData instanceof byte[]) {
            byteArrayImageOutputStream = new ByteArrayImageOutputStream((byte[])outputBuffer.sampleData);
        } else {
            if (this.byteArrayImageOutputStream == null) {
                this.byteArrayImageOutputStream = new ByteArrayImageOutputStream(4096);
            }
            byteArrayImageOutputStream = this.byteArrayImageOutputStream;
            byteArrayImageOutputStream.clear();
        }
        try {
            ImageWriter writer = ImageIO.getImageWritersByMIMEType("image/jpeg").next();
            ImageWriteParam imageWriteParam = writer.getDefaultWriteParam();
            imageWriteParam.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            float quality = ((Float)this.outputFormat.getOrDefault(VideoFormatKeys.QUALITY_KEY, 1.0f));
            imageWriteParam.setCompressionQuality(quality);
            writer.setOutput(byteArrayImageOutputStream);
            IIOImage iioImage = new IIOImage(image, null, null);
            writer.write(null, iioImage, imageWriteParam);
            writer.dispose();
            outputBuffer.sampleCount = 1;
            outputBuffer.setFlag(CodecBufferFlag.KEYFRAME, true);
            outputBuffer.sampleData = byteArrayImageOutputStream.getBuffer();
            outputBuffer.offset = 0;
            outputBuffer.length = (int)byteArrayImageOutputStream.getStreamPosition();
            return 0;
        }
        catch (IOException e) {
            EditorGlobals.logWarning("JPEG codec failed: ", e);
            outputBuffer.setFlag(CodecBufferFlag.DISCARD, true);
            return 1;
        }
    }
}

