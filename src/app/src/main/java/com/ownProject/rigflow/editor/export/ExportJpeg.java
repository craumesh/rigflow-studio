package com.ownProject.rigflow.editor.export;

import com.ownProject.rigflow.editor.export.encoder.ImageSequenceEncoder;
import com.ownProject.rigflow.editor.export.encoder.JpegExportEncoder;
import com.ownProject.rigflow.editor.model.ModelField;

public class ExportJpeg extends ExportImage {
    @ModelField(id=5201, group="settings")
    public int quality;

    public ExportJpeg() {
        super("JPEG");
    }

    @Override
    public final float getRenderProgressWeight() {
        return 0.95f;
    }

    @Override
    public final ImageSequenceEncoder createEncoder() {
        return new JpegExportEncoder();
    }
}

