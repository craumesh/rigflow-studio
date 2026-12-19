package com.ownProject.rigflow.editor.export;

import com.ownProject.rigflow.editor.export.encoder.AviVideoEncoder;
import com.ownProject.rigflow.editor.export.encoder.ImageSequenceEncoder;

public class ExportAvi extends ExportVideo {
    public ExportAvi() {
        super("AVI");
    }

    @Override
    public final ImageSequenceEncoder createEncoder() {
        return new AviVideoEncoder();
    }
}

