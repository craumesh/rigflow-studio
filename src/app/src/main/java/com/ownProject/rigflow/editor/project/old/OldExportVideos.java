package com.ownProject.rigflow.editor.project.old;

import com.badlogic.gdx.graphics.Color;
import com.ownProject.rigflow.editor.export.ExportAvi;
import com.ownProject.rigflow.editor.export.ExportMov;
import com.ownProject.rigflow.editor.export.ExportOutputType;
import com.ownProject.rigflow.editor.export.ExportScopeType;
import com.ownProject.rigflow.editor.export.ExportVideo;
import com.ownProject.rigflow.editor.model.ModelField;

public class OldExportVideos {
    public String project;
    public String output;
    @ModelField(id=5001, group="settings")
    public String videoType;
    @ModelField(id=5002, group="settings")
    public String codec;
    @ModelField(id=5003, group="settings")
    public boolean images = true;
    @ModelField(id=5004, group="settings")
    public boolean bones;
    @ModelField(id=5005, group="settings")
    public Color background = new Color(1.0f, 1.0f, 1.0f, 1.0f);
    @ModelField(id=5006, group="settings")
    public int quality = 65;
    @ModelField(id=5007, group="settings")
    public int fps = 15;
    @ModelField(id=5008, group="settings")
    public boolean others;

    public ExportVideo toExportVideo() {
        ExportVideo exportVideo = this.videoType.equals("AVI") ? new ExportAvi() : new ExportMov();
        exportVideo.output = this.output;
        exportVideo.project = this.project;
        exportVideo.exportType = "animation";
        exportVideo.outputType = ExportOutputType.singleFile;
        exportVideo.skeletonType = ExportScopeType.all;
        exportVideo.animationType = ExportScopeType.current;
        exportVideo.skinType = ExportScopeType.current;
        if (this.codec.equals("MJPEG")) {
            this.codec = "JPEG";
        }
        exportVideo.encoding = this.codec;
        exportVideo.renderImages = this.images;
        exportVideo.renderBones = this.bones;
        exportVideo.renderOthers = this.others;
        exportVideo.background = new Color(this.background);
        exportVideo.quality = this.quality;
        exportVideo.fps = this.fps;
        return exportVideo;
    }
}

