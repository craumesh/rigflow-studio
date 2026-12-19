package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportJson;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;

public final class JsonExportPanel extends PackedExportPanel {
    private SelectBox<String> formatSelectBox;
    private EditorCheckBox prettyPrintCheckBox;

    public JsonExportPanel(ExportDialog exportDialog, EditorCheckBox editorCheckBox) {
        super(exportDialog, editorCheckBox);
        this.formatSelectBox = new EditorSelectBox(true);
        this.formatSelectBox.setItems("JSON", "JavaScript", "Minimal");
        this.prettyPrintCheckBox = new EditorCheckBox(EditorGlobals.localize("Pretty print"));
        new EditorTooltip(this.prettyPrintCheckBox, EditorGlobals.localizeTooltip("Formats the JSON to be more human readable"));
        this.rebuildLayout();
    }

    @Override
    protected void rebuildLayout() {
        this.clearChildren();
        this.addTitle(EditorGlobals.localize("Export JSON"));
        this.add(EditorGlobals.localize("Output folder:"));
        this.add(this.outputPathField).growX().row();
        this.add(EditorGlobals.localize("Extension:"));
        this.add(this.jsonField).width(EditorGlobals.scaleCeil(80.0f)).row();
        this.add(EditorGlobals.localize("Format:"));
        Table row = EditorGlobals.rowTable(5, this.formatSelectBox);
        row.add(this.prettyPrintCheckBox).padLeft(-2.0f);
        this.add(row).row();
        this.add(EditorGlobals.localize("Output:"));
        this.add(EditorGlobals.rowTable(10, this.nonessentialDataCheckBox, this.animationCleanUpCheckBox)).row();
        this.add();
        this.add(EditorGlobals.rowTable(10, this.warningsCheckBox)).row();
        this.add(EditorGlobals.localize("Texture atlas:"));
        row = EditorGlobals.rowTable(5, this.packCheckBox);
        if (this.packCheckBox.isChecked()) {
            row.add(this.packSourceSelectBox).width(this.packSourcePrefWidth);
            this.hasSingleSkeleton = EditorGlobals.editor.project.getExportSkeletons().size == 1;
            if (!this.hasSingleSkeleton) {
                row.add(EditorGlobals.localize("to")).padLeft(-7.0f);
                row.add(this.packModeSelectBox);
            }
        }
        this.add(row).row();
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
        ExportJson settings = new ExportJson();
        settings.output = this.outputPathField.getPath();
        settings.extension = this.jsonField.getText();
        settings.format = this.formatSelectBox.getSelection().first();
        settings.prettyPrint = this.prettyPrintCheckBox.isChecked();
        settings.nonessential = this.nonessentialDataCheckBox.isChecked();
        settings.cleanUp = this.animationCleanUpCheckBox.isChecked();
        settings.warnings = this.warningsCheckBox.isChecked();
        settings.packSource = this.packSourceSelectBox.getSelection().first().equals(EditorGlobals.localize("Image folders")) ? "imagefolders" : "attachments";
        settings.packTarget = this.hasSingleSkeleton || this.packModeSelectBox.getSelection().first().equals(EditorGlobals.localize("Atlas per skeleton")) ? "perskeleton" : "single";
        if (this.packCheckBox.isChecked()) {
            settings.packAtlas = new RigflowPackerSettings(EditorGlobals.prefs.texturePacker);
        }
        return settings;
    }

    @Override
    public void applyExportSettings(ExportSettings exportSettings) {
        ExportJson jsonSettings = (ExportJson)exportSettings;
        JsonExportPanel panel = this;
        panel.outputPathField.setPath(jsonSettings.output);
        panel.jsonField.setText(jsonSettings.extension);
        panel.formatSelectBox.setSelected(jsonSettings.format);
        panel.prettyPrintCheckBox.setChecked(jsonSettings.prettyPrint);
        panel.nonessentialDataCheckBox.setChecked(jsonSettings.nonessential);
        panel.animationCleanUpCheckBox.setChecked(jsonSettings.cleanUp);
        panel.warningsCheckBox.setChecked(jsonSettings.warnings);
        panel.packSourceSelectBox.setSelected(jsonSettings.packSource != null && jsonSettings.packSource.equals("imagefolders") ? EditorGlobals.localize("Image folders") : EditorGlobals.localize("Attachments"));
        panel.packModeSelectBox.setSelected(jsonSettings.packTarget == null || !jsonSettings.packTarget.equals("perskeleton") ? EditorGlobals.localize("Single atlas") : EditorGlobals.localize("Atlas per skeleton"));
        if (jsonSettings.packAtlas != null) {
            EditorGlobals.prefs.texturePacker = jsonSettings.packAtlas;
            panel.packCheckBox.setChecked(true);
        } else {
            panel.packCheckBox.setChecked(false);
        }
    }
}

