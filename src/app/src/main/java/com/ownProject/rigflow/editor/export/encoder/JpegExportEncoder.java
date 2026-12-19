package com.ownProject.rigflow.editor.export.encoder;

import com.ownProject.rigflow.editor.export.ExportJpeg;
import javax.imageio.ImageWriteParam;

public final class JpegExportEncoder extends ImageWriterEncoder {
    public JpegExportEncoder() {
        super("JPEG", true);
    }

    @Override
    public void configureWriteParam(ImageWriteParam imageWriteParam) {
        imageWriteParam.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        imageWriteParam.setCompressionQuality(((ExportJpeg)this.exportImage).quality / 100.0f);
    }

    @Override
    public String getExtension() {
        return ".jpg";
    }
}

