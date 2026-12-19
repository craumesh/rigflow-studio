package com.ownProject.rigflow.editor.export.ui;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportMov;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.export.encoder.MovVideoEncoder;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;

public final class ExportMovPanel extends ExportVideoPanel {
    public ExportMovPanel(ExportDialog exportDialog, EditorCheckBox editorCheckBox) {
        super(exportDialog, editorCheckBox, EditorGlobals.localize("Export QuickTime MOV"), ".mov");
        this.encodingSelectBox.setItems(MovVideoEncoder.encodingNames);
        this.rebuildOptions();
        this.resetToDefaults();
    }

    @Override
    protected void resetToDefaults() {
        super.resetToDefaults();
        this.encodingSelectBox.setSelected("PNG");
    }

    @Override
    protected boolean supportsTransparency(String encoding) {
        return encoding.equals("RAW") || encoding.equals("PNG");
    }

    @Override
    public ExportSettings buildExportSettings() {
        ExportMov exportMov = new ExportMov();
        this.fillExportImage(exportMov);
        return exportMov;
    }
}

