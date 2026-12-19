package com.ownProject.rigflow.editor.export;

import com.ownProject.rigflow.editor.model.ModelField;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;

public class ExportJson extends ExportSettings {
    @ModelField(id=5101, group="settings")
    public String extension = ".json";
    @ModelField(id=5102, group="settings")
    public String format = "JSON";
    @ModelField(id=5103, group="settings")
    public boolean prettyPrint;
    @ModelField(id=5104, group="settings")
    public boolean nonessential = true;
    @ModelField(id=5105, group="settings")
    public boolean cleanUp;
    @ModelField(id=5106, group="settings")
    public RigflowPackerSettings packAtlas;
    @ModelField(id=5107, group="settings")
    public String packSource;
    @ModelField(id=5108, group="settings")
    public String packTarget;
    @ModelField(id=5109, group="settings")
    public boolean warnings = true;

    public ExportJson() {
        super("JSON");
    }

    @Override
    public final void normalizeSettings() {
        if (this.packAtlas != null) {
            this.packAtlas.normalizeLoaded();
        }
    }
}

