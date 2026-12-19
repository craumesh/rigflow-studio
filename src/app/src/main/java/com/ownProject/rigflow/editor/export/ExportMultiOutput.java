package com.ownProject.rigflow.editor.export;

import com.ownProject.rigflow.editor.model.ModelField;

public abstract class ExportMultiOutput extends ExportImage {
    @ModelField(id=5201, group="settings")
    public ExportOutputType outputType;

    public ExportMultiOutput(String typeName) {
        super(typeName);
    }

    @Override
    public boolean isSingleFile() {
        return this.hasMultipleOutputs() && this.outputType == ExportOutputType.singleFile;
    }

    @Override
    public final boolean isFilePerFrame() {
        return this.outputType == ExportOutputType.filePerFrame;
    }
}

