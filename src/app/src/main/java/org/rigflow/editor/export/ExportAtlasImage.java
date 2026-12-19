package org.rigflow.editor.export;

import org.rigflow.editor.model.ModelField;
import org.rigflow.editor.packer.RigflowPackerSettings;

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

