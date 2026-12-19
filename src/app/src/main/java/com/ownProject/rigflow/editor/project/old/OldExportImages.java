package com.ownProject.rigflow.editor.project.old;

import com.badlogic.gdx.graphics.Color;
import com.ownProject.rigflow.editor.export.ExportGif;
import com.ownProject.rigflow.editor.export.ExportImage;
import com.ownProject.rigflow.editor.export.ExportJpeg;
import com.ownProject.rigflow.editor.export.ExportMultiOutput;
import com.ownProject.rigflow.editor.export.ExportOutputType;
import com.ownProject.rigflow.editor.export.ExportPng;
import com.ownProject.rigflow.editor.export.ExportScopeType;
import com.ownProject.rigflow.editor.model.ModelField;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;

public class OldExportImages {
    public String project;
    public String output;
    public String imageType;
    @ModelField(id=5001, group="settings")
    public String exportType = "Sequence";
    @ModelField(id=5002, group="settings")
    public String animation = "Current";
    @ModelField(id=5003, group="settings")
    public String skin = "Current";
    @ModelField(id=5004, group="settings")
    public boolean images = true;
    @ModelField(id=5005, group="settings")
    public boolean bones;
    @ModelField(id=5006, group="settings")
    public Color background = new Color(1.0f, 1.0f, 1.0f, 1.0f);
    @ModelField(id=5007, group="settings")
    public boolean transparency;
    @ModelField(id=5008, group="settings")
    public int quality;
    @ModelField(id=5009, group="settings")
    public int repeat;
    @ModelField(id=5010, group="settings")
    public int fps;
    @ModelField(id=5011, group="settings")
    public boolean createAtlas;
    @ModelField(id=5012, group="settings")
    public boolean others;
    public RigflowPackerSettings texturePacker;

    public ExportImage toExportImage() {
        if (this.imageType == null) {
            return null;
        }
        ExportImage exportImage = this.imageType.equals("GIF") ? new ExportGif() : (this.imageType.equals("JPEG") ? new ExportJpeg() : new ExportPng());
        exportImage.output = this.output;
        exportImage.project = this.project;
        exportImage.exportType = this.exportType.equals("Frame") ? "current" : "animation";
        if (this.skin.equals("All")) {
            exportImage.skeletonType = ExportScopeType.separate;
            exportImage.skinType = ExportScopeType.all;
            exportImage.skinNone = true;
        } else {
            exportImage.skeletonType = ExportScopeType.current;
            exportImage.skinType = ExportScopeType.current;
        }
        if (exportImage instanceof ExportMultiOutput) {
            ((ExportMultiOutput)exportImage).outputType = ExportOutputType.singleFile;
        }
        exportImage.renderImages = this.images;
        exportImage.renderBones = this.bones;
        exportImage.renderOthers = this.others;
        if (!this.transparency) {
            exportImage.background = new Color(this.background);
        }
        ExportImage typedExport;
        if (exportImage instanceof ExportJpeg) {
            ExportJpeg exportJpeg = (ExportJpeg)exportImage;
            exportJpeg.quality = this.quality;
        }
        if (exportImage instanceof ExportPng) {
            ExportPng exportPng = (ExportPng)exportImage;
            typedExport = exportPng;
            exportPng.compression = this.quality;
            ((ExportPng)typedExport).packAtlas = this.createAtlas ? this.texturePacker : null;
        }
        if (exportImage instanceof ExportGif) {
            ((ExportGif)exportImage).repeat = this.repeat;
        }
        exportImage.fps = this.fps;
        return exportImage;
    }
}

