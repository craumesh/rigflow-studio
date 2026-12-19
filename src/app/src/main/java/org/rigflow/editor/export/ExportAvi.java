package org.rigflow.editor.export;

import org.rigflow.editor.export.encoder.AviVideoEncoder;
import org.rigflow.editor.export.encoder.ImageSequenceEncoder;

public class ExportAvi extends ExportVideo {
    public ExportAvi() {
        super("AVI");
    }

    @Override
    public final ImageSequenceEncoder createEncoder() {
        return new AviVideoEncoder();
    }
}

