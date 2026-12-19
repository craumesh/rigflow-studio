package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.DuplicateLinkedMeshListener;
import com.ownProject.rigflow.editor.mesh.MeshEditMode;
import com.ownProject.rigflow.editor.mesh.MeshToRegionToggleListener;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.properties.UnpaddedImageButton;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;

public final class RegionAttachmentPropertyPanel extends MeshAttachmentPropertyPanel {
    public ImageTextButton editMeshButton;
    public CheckBox meshCheckBox = new EditorCheckBox(EditorGlobals.localize("Mesh"));
    private ImageButton duplicateLinkedButton;

    public RegionAttachmentPropertyPanel() {
        Cell<Label> cell = (Cell)this.meshCheckBox.getLabelCell().fillX().minWidth(0.0f);
        cell.getActor().setEllipsis(true);
        this.duplicateLinkedButton = new UnpaddedImageButton("duplicate-linked");
        this.headerButtonsTable.clearChildren();
        this.headerButtonsTable.add(this.duplicateLinkedButton);
        this.headerButtonsTable.add(this.duplicateButton);
        this.headerButtonsTable.add(this.renameButton);
        this.headerButtonsTable.add(this.deleteButton);
        Actor[] actors = new Actor[]{this.imagePathField};
        Actor actor = new PropertyGroupHeader("icon-imagePath", EditorGlobals.localize("Image path"));
        this.attachmentPropertyBox.addRow(false, actor, actors);
        actors = new Actor[]{this.selectCheckBox, this.exportCheckBox, this.nameCheckBox};
        actor = new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options"));
        this.attachmentPropertyBox.addRow(false, actor, actors);
        actors = new Actor[]{new OverlayStack(this.meshCheckBox), new OverlayStack(this.wireframeCheckBox)};
        actor = null;
        this.attachmentPropertyBox.addRow(false, actor, actors);
        actors = new Actor[]{this.colorPreviewButton};
        actor = new PropertyGroupHeader("icon-color", EditorGlobals.localize("Color"));
        this.attachmentPropertyBox.addRow(true, actor, actors);
        this.editMeshButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Edit Mesh"), "editMesh");
        this.contentTable.clearChildren();
        this.contentTable.add(this.attachmentPropertyBox).expandX().fillX().padLeft(-2.0f);
        this.contentTable.row();
        this.contentTable.add(EditorGlobals.rowTable(4, new OverlayStack(this.editMeshButton), new OverlayStack(this.freezeButton), new OverlayStack(this.resetButton))).row();
        this.contentTable.add(this.slotButtonsTable).row();
        new EditorTooltip(this.editMeshButton, EditorGlobals.localizeTooltip("Modify the mesh vertices, edges and texture coordinates"), "Mesh - Edit Mesh");
        new EditorTooltip(this.duplicateLinkedButton, EditorGlobals.localizeTooltip("Creates a linked mesh that uses the same vertices and deform"));
        this.duplicateLinkedButton.addListener(new DuplicateLinkedMeshListener(this));
        this.meshCheckBox.addListener(new MeshToRegionToggleListener(this));
        this.editMeshButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (editMeshButton.isChecked()) {
                    EditorGlobals.editor.setMode(new MeshEditMode((MeshAttachmentModel)attachmentModel));
                } else {
                    EditorGlobals.editor.cancelMode();
                }
            }
        });
    }

    @Override
    public void loadMesh(MeshAttachmentModel meshAttachmentModel) {
        super.loadMesh(meshAttachmentModel);
        this.label.setText(EditorGlobals.localize("Mesh") + ": " + meshAttachmentModel.name);
        this.meshCheckBox.setChecked(true);
        this.meshCheckBox.setDisabled(EditorGlobals.editor.animateMode);
        this.editMeshButton.setDisabled(EditorGlobals.editor.animateMode);
        this.duplicateLinkedButton.setDisabled(EditorGlobals.editor.animateMode);
    }
}

