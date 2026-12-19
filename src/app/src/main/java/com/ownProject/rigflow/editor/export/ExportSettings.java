package com.ownProject.rigflow.editor.export;

import com.ownProject.rigflow.editor.model.ModelField;
import com.ownProject.rigflow.editor.project.old.OldExportBinary;
import com.ownProject.rigflow.editor.project.old.OldExportImages;
import com.ownProject.rigflow.editor.project.old.OldExportJson;
import com.ownProject.rigflow.editor.project.old.OldExportVideos;

public abstract class ExportSettings {
    public String name;
    public String project;
    @ModelField(id=5001, group="settings")
    public String output;
    public boolean open;

    public ExportSettings(String typeName) {
        this.name = typeName;
    }

    public void normalizeSettings() {
    }

    public String toString() {
        return this.name;
    }

    public static ExportSettings fromObject(Object source) {
        if (source instanceof ExportSettings) {
            return (ExportSettings)source;
        }
        if (source instanceof OldExportJson) {
            ExportSettings converted = ((OldExportJson)source).toExportJson();
            if (converted != null) {
                return converted;
            }
        }
        if (source instanceof OldExportBinary) {
            ExportSettings converted = ((OldExportBinary)source).toExportBinary();
            if (converted != null) {
                return converted;
            }
        }
        if (source instanceof OldExportImages) {
            ExportSettings converted = ((OldExportImages)source).toExportImage();
            if (converted != null) {
                return converted;
            }
        }
        if (source instanceof OldExportVideos) {
            ExportSettings converted = ((OldExportVideos)source).toExportVideo();
            if (converted != null) {
                return converted;
            }
        }
        throw new RuntimeException("Unknown object type: " + source.getClass());
    }
}

