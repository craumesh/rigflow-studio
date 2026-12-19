package com.ownProject.rigflow.editor.export;

import com.ownProject.rigflow.editor.export.encoder.ImageSequenceEncoder;
import com.ownProject.rigflow.editor.export.encoder.PsdSequenceEncoder;
import com.ownProject.rigflow.editor.model.ModelField;

public class ExportPsd extends ExportMultiOutput {
    @ModelField(id=5301, group="settings")
    public String encoding = "";
    @ModelField(id=5302, group="settings")
    public int compression;

    public ExportPsd() {
        super("PSD");
    }

    @Override
    public final boolean isSingleFile() {
        return this.outputType == ExportOutputType.singleFile || this.outputType == ExportOutputType.frame || this.outputType == ExportOutputType.layers;
    }

    @Override
    public final boolean isLayeredOutput() {
        return this.outputType == ExportOutputType.layers;
    }

    @Override
    public final float getRenderProgressWeight() {
        return 0.95f;
    }

    @Override
    public final ImageSequenceEncoder createEncoder() {
        return new PsdSequenceEncoder();
    }
}

