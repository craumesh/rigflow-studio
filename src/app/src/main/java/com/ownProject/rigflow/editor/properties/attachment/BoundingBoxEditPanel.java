package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.PolygonEditToolbar;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.path.PolygonEditMode;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.color.ColorPreviewButton;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class BoundingBoxEditPanel extends AttachmentPropertyPanel {
    public ImageTextButton editBoundingBoxButton = new ImageTextButton(EditorGlobals.localize("Edit Bounding Box"), EditorGlobals.skin, "editBounds");
    private ImageTextButton freezeButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Freeze"), "freeze");

    public BoundingBoxEditPanel() {
        this.colorPreviewButton = new ColorPreviewButton(EditorGlobals.localize("Set bounding box color"), "default");
        Actor[] actors = new Actor[]{this.selectCheckBox, this.exportCheckBox, this.nameCheckBox};
        PropertyGroupHeader propertyGroupHeader = new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options"));
        this.attachmentPropertyBox.addRow(false, propertyGroupHeader, actors);
        actors = new Actor[]{this.colorPreviewButton};
        propertyGroupHeader = new PropertyGroupHeader("icon-color", EditorGlobals.localize("Color"));
        this.attachmentPropertyBox.addRow(true, propertyGroupHeader, actors);
        this.contentTable.add(this.attachmentPropertyBox).expandX().fillX().padLeft(-2.0f).row();
        this.contentTable.add(EditorGlobals.rowTable(4, this.editBoundingBoxButton, this.freezeButton)).row();
        this.contentTable.add(this.slotButtonsTable).row();
        new EditorTooltip(this.editBoundingBoxButton, EditorGlobals.localizeTooltip("Modify the bounding box vertices"));
        new EditorTooltip(this.freezeButton, EditorGlobals.localizeTooltip("Sets the bounding box's current rotation as 0 and scale as 1"));
        this.freezeButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.cancelMode();
                if (!isCurrentPropertyPanel()) {
                    return;
                }
                BoundingBoxAttachmentModel boundingBox = (BoundingBoxAttachmentModel)attachmentModel;
                UndoManager.beginAndRecord(boundingBox);
                boundingBox.rotation = 0.0f;
                boundingBox.scaleX = 1.0f;
                boundingBox.setupScaleY = 1.0f;
                EditorGlobals.ui.updateToolbar();
            }
        });
        this.editBoundingBoxButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (editBoundingBoxButton.isChecked()) {
                    PolygonEditToolbar polygonEditToolbar = new PolygonEditToolbar((BoundingBoxAttachmentModel)attachmentModel, EditorGlobals.tree.propertyPanels.boundingBoxEditPanel.editBoundingBoxButton);
                    EditorGlobals.editor.setMode(new PolygonEditMode(polygonEditToolbar, (BoundingBoxAttachmentModel)attachmentModel));
                } else {
                    EditorGlobals.editor.cancelMode();
                }
            }
        });
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selection) {
        ItemTreeNode treeNode = selection.first();
        this.setAttachmentModel((BoundingBoxAttachmentModel)treeNode.getValue());
    }

    public void setAttachmentModel(BoundingBoxAttachmentModel boundingBox) {
        this.attachmentModel = boundingBox;
        this.label.setText(EditorGlobals.localize("Bounding Box") + ": " + boundingBox.name);
        this.setParentButton.setDisabled(EditorGlobals.editor.animateMode);
        this.duplicateButton.setDisabled(EditorGlobals.editor.animateMode);
        this.colorPreviewButton.setColor(boundingBox.color);
        this.selectCheckBox.setChecked(boundingBox.selectable);
        this.exportCheckBox.setChecked(boundingBox.exportEnabled);
        this.nameCheckBox.setChecked(boundingBox.deformEnabled);
    }
}

