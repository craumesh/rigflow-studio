package com.ownProject.rigflow.editor.project.old;

import com.ownProject.rigflow.editor.export.ExportBinary;
import com.ownProject.rigflow.editor.format.RfbFormat;
import com.ownProject.rigflow.editor.model.ModelField;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;

public class OldExportBinary {
    public String project;
    public String output;
    @ModelField(id=5001, group="settings")
    public String extension = RfbFormat.EXTENSION;
    @ModelField(id=5002, group="settings")
    public boolean nonessential;
    @ModelField(id=5003, group="settings")
    public boolean createAtlas;
    public RigflowPackerSettings texturePacker;

    public ExportBinary toExportBinary() {
        ExportBinary exportBinary = new ExportBinary();
        exportBinary.output = this.output;
        exportBinary.project = this.project;
        exportBinary.extension = this.extension;
        exportBinary.nonessential = this.nonessential;
        exportBinary.packAtlas = this.createAtlas ? this.texturePacker : null;
        return exportBinary;
    }
}

