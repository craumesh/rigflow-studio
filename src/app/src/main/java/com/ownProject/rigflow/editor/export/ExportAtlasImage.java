package com.ownProject.rigflow.editor.export;

import com.ownProject.rigflow.editor.model.ModelField;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;

public abstract class ExportAtlasImage extends ExportImage {
    @ModelField(id=5201, group="settings")
    public RigflowPackerSettings packAtlas;

    public ExportAtlasImage(String name) {
        super(name);
    }

    @Override
    public final void normalizeSettings() {
        if (this.packAtlas != null) {
            this.packAtlas.normalizeLoaded();
        }
    }
}

