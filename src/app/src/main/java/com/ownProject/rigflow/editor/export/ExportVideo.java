package com.ownProject.rigflow.editor.export;

import com.ownProject.rigflow.editor.model.ModelField;

public abstract class ExportVideo extends ExportAnimation {
    @ModelField(id=5401, group="settings")
    public String encoding = "";
    @ModelField(id=5402, group="settings")
    public int quality;
    @ModelField(id=5403, group="settings")
    public int compression;
    @ModelField(id=5404, group="settings")
    public boolean audio;

    public ExportVideo(String typeName) {
        super(typeName);
    }

    @Override
    public final boolean isSingleFile() {
        return this.outputType == ExportOutputType.singleFile;
    }

    @Override
    public final float getRenderProgressWeight() {
        if (this.encoding.equals("RLE")) {
            return 0.9f;
        }
        if (this.encoding.equals("TSSC")) {
            return 0.8f;
        }
        return 0.95f;
    }

    @Override
    public final boolean hasAudio() {
        return this.audio;
    }
}

