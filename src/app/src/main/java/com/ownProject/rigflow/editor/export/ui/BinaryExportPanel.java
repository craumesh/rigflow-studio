package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportBinary;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;

public final class BinaryExportPanel extends PackedExportPanel {
    public BinaryExportPanel(ExportDialog exportDialog, EditorCheckBox editorCheckBox) {
        super(exportDialog, editorCheckBox);
        this.rebuildLayout();
    }

    @Override
    protected void rebuildLayout() {
        this.clearChildren();
        this.addTitle(EditorGlobals.localize("Export Binary"));
        this.add(EditorGlobals.localize("Output folder:"));
        this.add(this.outputPathField).growX().row();
        this.add(EditorGlobals.localize("Extension:"));
        this.add(this.jsonField).width(EditorGlobals.scaleCeil(80.0f)).row();
        this.add(EditorGlobals.localize("Output:"));
        this.add(EditorGlobals.rowTable(10, this.nonessentialDataCheckBox, this.animationCleanUpCheckBox)).row();
        this.add();
        this.add(EditorGlobals.rowTable(10, this.warningsCheckBox)).row();
        this.add(EditorGlobals.localize("Texture atlas:"));
        Table table = EditorGlobals.rowTable(5, this.packCheckBox);
        if (this.packCheckBox.isChecked()) {
            table.add(this.packSourceSelectBox).width(this.packSourcePrefWidth);
            this.hasSingleSkeleton = EditorGlobals.editor.project.getExportSkeletons().size == 1;
            if (!this.hasSingleSkeleton) {
                table.add(EditorGlobals.localize("to")).padLeft(-7.0f);
                table.add(this.packModeSelectBox);
            }
        }
        this.add(table).row();
        if (this.packCheckBox.isChecked()) {
            this.add();
            this.add(this.packSettingsButton);
        }
        this.exportDialog.resizeToFit();
    }

    @Override
    public void onPanelShown(ExportPanelBase exportPanelBase) {
        super.onPanelShown(exportPanelBase);
        this.rebuildLayout();
    }

    @Override
    public ExportSettings buildExportSettings() {
        ExportBinary binarySettings = new ExportBinary();
        binarySettings.output = this.outputPathField.getPath();
        binarySettings.extension = this.jsonField.getText();
        binarySettings.nonessential = this.nonessentialDataCheckBox.isChecked();
        binarySettings.cleanUp = this.animationCleanUpCheckBox.isChecked();
        binarySettings.warnings = this.warningsCheckBox.isChecked();
        binarySettings.packSource = this.packSourceSelectBox.getSelection().first().equals(EditorGlobals.localize("Image folders")) || this.packSourceSelectBox.getSelection().first().equals(EditorGlobals.localize("Image folder")) ? "imagefolders" : "attachments";
        binarySettings.packTarget = this.hasSingleSkeleton || this.packModeSelectBox.getSelection().first().equals(EditorGlobals.localize("Atlas per skeleton")) ? "perskeleton" : "single";
        if (this.packCheckBox.isChecked()) {
            binarySettings.packAtlas = new RigflowPackerSettings(EditorGlobals.prefs.texturePacker);
        }
        return binarySettings;
    }

    @Override
    public void applyExportSettings(ExportSettings exportSettings) {
        ExportBinary exportBinary = (ExportBinary)exportSettings;
        BinaryExportPanel panel = this;
        panel.outputPathField.setPath(exportBinary.output);
        panel.jsonField.setText(exportBinary.extension);
        panel.nonessentialDataCheckBox.setChecked(exportBinary.nonessential);
        panel.animationCleanUpCheckBox.setChecked(exportBinary.cleanUp);
        panel.warningsCheckBox.setChecked(exportBinary.warnings);
        panel.packSourceSelectBox.setSelected(exportBinary.packSource != null && exportBinary.packSource.equals("imagefolders") ? EditorGlobals.localize("Image folders") : EditorGlobals.localize("Attachments"));
        panel.packModeSelectBox.setSelected(exportBinary.packTarget == null || !exportBinary.packTarget.equals("perskeleton") ? EditorGlobals.localize("Single atlas") : EditorGlobals.localize("Atlas per skeleton"));
        if (exportBinary.packAtlas != null) {
            EditorGlobals.prefs.texturePacker = exportBinary.packAtlas;
            panel.packCheckBox.setChecked(true);
        } else {
            panel.packCheckBox.setChecked(false);
        }
    }
}

