package com.ownProject.rigflow.editor.export;

import com.badlogic.gdx.graphics.Color;
import com.ownProject.rigflow.editor.export.encoder.ImageSequenceEncoder;
import com.ownProject.rigflow.editor.model.ModelField;

public abstract class ExportImage extends ExportSettings {
    @ModelField(id=5101, group="settings")
    public String exportType;
    @ModelField(id=5102, group="settings")
    public ExportScopeType skeletonType;
    @ModelField(id=5103, group="settings")
    public String skeleton;
    @ModelField(id=5104, group="settings")
    public ExportScopeType animationType;
    @ModelField(id=5105, group="settings")
    public String animation;
    @ModelField(id=5106, group="settings")
    public ExportScopeType skinType;
    @ModelField(id=5107, group="settings")
    public boolean skinNone;
    @ModelField(id=5108, group="settings")
    public String skin;
    @ModelField(id=5109, group="settings")
    public boolean maxBounds;
    @ModelField(id=5110, group="settings")
    public boolean renderImages;
    @ModelField(id=5111, group="settings")
    public boolean renderBones;
    @ModelField(id=5112, group="settings")
    public boolean renderOthers;
    @ModelField(id=5113, group="settings")
    public boolean linearFiltering = true;
    @ModelField(id=5114, group="settings")
    public float scale = 100.0f;
    @ModelField(id=5115, group="settings")
    public int fitWidth;
    @ModelField(id=5116, group="settings")
    public int fitHeight;
    @ModelField(id=5117, group="settings")
    public boolean enlarge;
    @ModelField(id=5118, group="settings")
    public Color background;
    @ModelField(id=5119, group="settings")
    public float fps;
    @ModelField(id=5120, group="settings")
    public boolean lastFrame;
    @ModelField(id=5121, group="settings")
    public int cropX;
    @ModelField(id=5122, group="settings")
    public int cropY;
    @ModelField(id=5123, group="settings")
    public int cropWidth;
    @ModelField(id=5124, group="settings")
    public int cropHeight;
    @ModelField(id=5125, group="settings")
    public int rangeStart = -1;
    @ModelField(id=5126, group="settings")
    public int rangeEnd = -1;
    @ModelField(id=5127, group="settings")
    public boolean pad;
    @ModelField(id=5128, group="settings")
    public int msaa;
    public transient boolean excludeRepeatFrameBytes;

    public ExportImage(String name) {
        super(name);
    }

    public final boolean isCurrentExport() {
        return this.exportType != null && this.exportType.equals("current");
    }

    public final boolean hasMultipleOutputs() {
        return this.skeletonType == ExportScopeType.separate || this.animationType == ExportScopeType.all || this.skinType == ExportScopeType.all;
    }

    public boolean isSingleFile() {
        return false;
    }

    public boolean isLayeredOutput() {
        return false;
    }

    public boolean isFilePerFrame() {
        return true;
    }

    public int getAnimationRepeat() {
        return 1;
    }

    public float getAnimationPause() {
        return 0.0f;
    }

    public boolean hasAudio() {
        return false;
    }

    public abstract float getRenderProgressWeight();

    public abstract ImageSequenceEncoder createEncoder();
}

