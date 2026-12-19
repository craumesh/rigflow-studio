package org.rigflow.editor.export;

import org.rigflow.editor.export.encoder.ImageSequenceEncoder;
import org.rigflow.editor.export.encoder.JpegExportEncoder;
import org.rigflow.editor.model.ModelField;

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

