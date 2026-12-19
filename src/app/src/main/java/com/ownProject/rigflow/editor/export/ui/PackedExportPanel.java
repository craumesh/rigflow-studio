package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.packer.ui.PackSettingsButtonListener;
import com.ownProject.rigflow.editor.packer.ui.PackSourceSelectBox;
import com.ownProject.rigflow.editor.ui.filebrowser.FilePathField;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;

public abstract class PackedExportPanel extends ExportPanelBase {
    TextField jsonField;
    EditorCheckBox packCheckBox;
    EditorCheckBox nonessentialDataCheckBox;
    EditorCheckBox animationCleanUpCheckBox;
    EditorCheckBox warningsCheckBox;
    ImageTextButton packSettingsButton;
    public EditorSelectBox packSourceSelectBox;
    EditorSelectBox packModeSelectBox;
    float packSourcePrefWidth;
    public boolean hasSingleSkeleton;
    FilePathField outputPathField = new FilePathField(true, null);

    public PackedExportPanel(ExportDialog exportDialog, EditorCheckBox editorCheckBox) {
        super(exportDialog, editorCheckBox);
        this.jsonField = new EditorTextField(".json");
        this.nonessentialDataCheckBox = new EditorCheckBox(EditorGlobals.localize("Nonessential data"));
        this.nonessentialDataCheckBox.setChecked(true);
        this.animationCleanUpCheckBox = new EditorCheckBox(EditorGlobals.localize("Animation clean up"));
        this.animationCleanUpCheckBox.setChecked(true);
        this.warningsCheckBox = new EditorCheckBox(EditorGlobals.localize("Warnings"));
        this.warningsCheckBox.setChecked(true);
        this.packCheckBox = new EditorCheckBox(EditorGlobals.localize("Pack"));
        this.packSourceSelectBox = new PackSourceSelectBox(this, true);
        this.packSourceSelectBox.setItems(EditorGlobals.localize("Attachments"), EditorGlobals.localize("Image folders"));
        this.packSourcePrefWidth = this.packSourceSelectBox.getPrefWidth();
        this.packModeSelectBox = new EditorSelectBox(true);
        this.packModeSelectBox.setItems(EditorGlobals.localize("Atlas per skeleton"), EditorGlobals.localize("Single atlas"));
        this.packSettingsButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Pack Settings"), "packSettings");
        new EditorTooltip(this.nonessentialDataCheckBox, EditorGlobals.localizeTooltip("Exports data not needed at runtime but required to use Import Data"));
        new EditorTooltip(this.animationCleanUpCheckBox, EditorGlobals.localizeTooltip("Unnecessary keys are not exported"));
        new EditorTooltip(this.warningsCheckBox, EditorGlobals.localizeTooltip("Shows any warning messages after export"));
        new EditorTooltip(this.packSourceSelectBox, EditorGlobals.localizeTooltip("Pack either only the images used by attachments or each skeleton's image folder"));
        this.packSettingsButton.addListener(new PackSettingsButtonListener(this));
        this.packCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                rebuildLayout();
            }
        });
    }

    protected abstract void rebuildLayout();

    @Override
    public final boolean validateSettings() {
        FilePathField pathField;
        if (this.outputPathField.hasParent()) {
            pathField = this.outputPathField;
            if (pathField.textField.getText().isEmpty()) {
                EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Information required"), EditorGlobals.localize("Please enter an output folder."), this.exportDialog);
                return false;
            }
        }
        if (this.packCheckBox.isChecked()) {
            pathField = this.outputPathField;
            if (!this.confirmOutputFolder(pathField.textField.getText())) {
                return false;
            }
        }
        return true;
    }
}

