package org.rigflow.editor.export;

import org.rigflow.editor.export.encoder.ApngSequenceEncoder;
import org.rigflow.editor.export.encoder.ImageSequenceEncoder;
import org.rigflow.editor.model.ModelField;

public class ExportApng extends ExportAnimation {
    @ModelField(id=5401, group="settings")
    public int compression;
    @ModelField(id=5402, group="settings")
    public int repeat;

    public ExportApng() {
        super("APNG");
        this.excludeRepeatFrameBytes = true;
    }

    @Override
    public final boolean isSingleFile() {
        return this.outputType == ExportOutputType.singleFile;
    }

    @Override
    public final float getRenderProgressWeight() {
        return 0.95f;
    }

    @Override
    public final ImageSequenceEncoder createEncoder() {
        return new ApngSequenceEncoder();
    }
}

