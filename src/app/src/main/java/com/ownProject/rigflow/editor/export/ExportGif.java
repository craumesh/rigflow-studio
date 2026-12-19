package com.ownProject.rigflow.editor.export;

import com.ownProject.rigflow.editor.export.encoder.GifSequenceEncoder;
import com.ownProject.rigflow.editor.export.encoder.ImageSequenceEncoder;
import com.ownProject.rigflow.editor.model.ModelField;

public class ExportGif extends ExportAnimation {
    @ModelField(id=5401, group="settings")
    public int colors;
    @ModelField(id=5402, group="settings")
    public float colorDither;
    @ModelField(id=5403, group="settings")
    public int alphaThreshold;
    @ModelField(id=5404, group="settings")
    public float alphaDither;
    @ModelField(id=5405, group="settings")
    public int quality;
    @ModelField(id=5406, group="settings")
    public boolean transparency;
    @ModelField(id=5407, group="settings")
    public int repeat;

    public ExportGif() {
        super("GIF");
        this.excludeRepeatFrameBytes = true;
    }

    @Override
    public final float getRenderProgressWeight() {
        return 0.95f;
    }

    @Override
    public final ImageSequenceEncoder createEncoder() {
        return new GifSequenceEncoder();
    }
}

