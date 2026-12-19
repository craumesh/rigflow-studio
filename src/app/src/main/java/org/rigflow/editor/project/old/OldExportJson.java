package org.rigflow.editor.project.old;

import org.rigflow.editor.export.ExportJson;
import org.rigflow.editor.model.ModelField;
import org.rigflow.editor.packer.RigflowPackerSettings;

public class OldExportJson {
    public String project;
    public String output;
    @ModelField(id=9001, group="legacy")
    @Deprecated
    public String ignored;
    @ModelField(id=5001, group="settings")
    public String extension = ".json";
    @ModelField(id=5002, group="settings")
    public String format = "JSON";
    @ModelField(id=5003, group="settings")
    public boolean nonessential = true;
    @ModelField(id=5004, group="settings")
    public boolean prettyPrint;
    @ModelField(id=5005, group="settings")
    public boolean createAtlas;
    public RigflowPackerSettings texturePacker;

    public ExportJson toExportJson() {
        ExportJson exportJson = new ExportJson();
        exportJson.output = this.output;
        exportJson.project = this.project;
        exportJson.extension = this.extension;
        exportJson.format = this.format;
        exportJson.nonessential = this.nonessential;
        exportJson.prettyPrint = this.prettyPrint;
        exportJson.packAtlas = this.createAtlas ? this.texturePacker : null;
        return exportJson;
    }
}

