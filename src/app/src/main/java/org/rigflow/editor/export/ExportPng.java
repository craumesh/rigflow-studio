package org.rigflow.editor.export;

import org.rigflow.editor.export.encoder.ImageSequenceEncoder;
import org.rigflow.editor.export.encoder.PngSequenceEncoder;
import org.rigflow.editor.model.ModelField;

public class ExportPng extends ExportAtlasImage {
    @ModelField(id=5301, group="settings")
    public int compression;

    public ExportPng() {
        super("PNG");
    }

    @Override
    public final float getRenderProgressWeight() {
        return 0.95f;
    }

    @Override
    public final ImageSequenceEncoder createEncoder() {
        return new PngSequenceEncoder();
    }
}

