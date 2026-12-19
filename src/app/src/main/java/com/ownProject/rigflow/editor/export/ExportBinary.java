package com.ownProject.rigflow.editor.export;

import com.ownProject.rigflow.editor.format.RfbFormat;
import com.ownProject.rigflow.editor.model.ModelField;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;

public class ExportBinary extends ExportSettings {
    @ModelField(id=5101, group="settings")
    public String extension = RfbFormat.EXTENSION;
    @ModelField(id=5102, group="settings")
    public boolean nonessential;
    @ModelField(id=5103, group="settings")
    public boolean cleanUp;
    @ModelField(id=5104, group="settings")
    public RigflowPackerSettings packAtlas;
    @ModelField(id=5105, group="settings")
    public String packSource;
    @ModelField(id=5106, group="settings")
    public String packTarget;
    @ModelField(id=5107, group="settings")
    public boolean warnings = true;

    public ExportBinary() {
        super("Binary");
    }

    @Override
    public final void normalizeSettings() {
        if (this.packAtlas != null) {
            this.packAtlas.normalizeLoaded();
        }
    }
}

