package org.rigflow.editor.export;

import org.rigflow.editor.export.encoder.ImageSequenceEncoder;
import org.rigflow.editor.export.encoder.MovVideoEncoder;

public class ExportMov extends ExportVideo {
    public ExportMov() {
        super("MOV");
    }

    @Override
    public final ImageSequenceEncoder createEncoder() {
        return new MovVideoEncoder();
    }
}

