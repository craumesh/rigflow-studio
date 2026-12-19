package com.ownProject.rigflow.editor.export.ui;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportAvi;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.export.encoder.AviVideoEncoder;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;

public final class ExportAviPanel extends ExportVideoPanel {
    public ExportAviPanel(ExportDialog exportDialog, EditorCheckBox editorCheckBox) {
        super(exportDialog, editorCheckBox, EditorGlobals.localize("Export AVI"), ".avi");
        this.encodingSelectBox.setItems(AviVideoEncoder.encodingNames);
        this.rebuildOptions();
        this.resetToDefaults();
    }

    @Override
    protected void resetToDefaults() {
        super.resetToDefaults();
        this.encodingSelectBox.setSelected("PNG");
    }

    @Override
    public ExportSettings buildExportSettings() {
        ExportAvi settings = new ExportAvi();
        this.fillExportImage(settings);
        return settings;
    }
}

