package com.ownProject.rigflow.editor.export;

import com.ownProject.rigflow.editor.export.encoder.ImageSequenceEncoder;
import com.ownProject.rigflow.editor.export.encoder.PngSequenceEncoder;
import com.ownProject.rigflow.editor.model.ModelField;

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

