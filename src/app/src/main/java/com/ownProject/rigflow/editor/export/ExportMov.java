package com.ownProject.rigflow.editor.export;

import com.ownProject.rigflow.editor.export.encoder.ImageSequenceEncoder;
import com.ownProject.rigflow.editor.export.encoder.MovVideoEncoder;

public class ExportMov extends ExportVideo {
    public ExportMov() {
        super("MOV");
    }

    @Override
    public final ImageSequenceEncoder createEncoder() {
        return new MovVideoEncoder();
    }
}

