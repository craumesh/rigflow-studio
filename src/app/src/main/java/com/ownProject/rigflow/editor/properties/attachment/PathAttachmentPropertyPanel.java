package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.weights.PathEditMode;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.path.PathClosedToggleListener;
import com.ownProject.rigflow.editor.path.PathConstantSpeedListener;
import com.ownProject.rigflow.editor.path.PathFreezeTransformListener;
import com.ownProject.rigflow.editor.path.PathReverseListener;
import com.ownProject.rigflow.editor.properties.PropertyGroupBox;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.color.ColorPreviewButton;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;

public final class PathAttachmentPropertyPanel extends AttachmentPropertyPanel {
    public ImageTextButton editPathButton;
    private ImageTextButton freezeButton;
    private ImageTextButton reverseButton;
    private ColorPreviewButton pathColorButton;
    private PropertyGroupBox propertyGroupBox = new PropertyGroupBox();
    public EditorCheckBox closedCheckBox;
    public EditorCheckBox constantSpeedCheckBox;
    private Label lengthLabel;

    public PathAttachmentPropertyPanel() {
        this.editPathButton = new ImageTextButton(EditorGlobals.localize("Edit Path"), EditorGlobals.skin, "editPath");
        this.freezeButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Freeze"), "freeze");
        this.reverseButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Reverse"), "reverse");
        this.pathColorButton = new ColorPreviewButton(EditorGlobals.localize("Set path color"), "default");
        this.closedCheckBox = new EditorCheckBox(EditorGlobals.localize("Closed"));
        Cell<Label> closedCell = (Cell)this.closedCheckBox.getLabelCell().fillX().minWidth(0.0f);
        closedCell.getActor().setEllipsis(true);
        this.constantSpeedCheckBox = new EditorCheckBox(EditorGlobals.localize("Constant speed"));
        Cell<Label> constantSpeedCell = (Cell)this.constantSpeedCheckBox.getLabelCell().fillX().minWidth(0.0f);
        constantSpeedCell.getActor().setEllipsis(true);
        this.lengthLabel = new Label("", EditorGlobals.skin) {
            @Override
            public void draw(Batch batch, float parentAlpha) {
                float length = ((PathAttachmentModel)attachmentModel).getTotalLength();
                this.setText(EditorGlobals.roundToString(length, 2));
                super.draw(batch, parentAlpha);
            }
        };
        this.propertyGroupBox.addRow(false, new PropertyGroupHeader("icon-pathLength", EditorGlobals.localize("Length")), this.lengthLabel);
        this.propertyGroupBox.addRow(false, new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options")), this.selectCheckBox, this.exportCheckBox, this.nameCheckBox);
        this.propertyGroupBox.addRow(false, (Actor)null, new OverlayStack(this.closedCheckBox), new OverlayStack(this.constantSpeedCheckBox));
        this.propertyGroupBox.addRow(true, new PropertyGroupHeader("icon-color", EditorGlobals.localize("Color")), this.pathColorButton);
        this.contentTable.add(this.propertyGroupBox).expandX().fillX().padLeft(-2.0f).row();
        this.contentTable.add(EditorGlobals.rowTable(4, new OverlayStack(this.editPathButton), new OverlayStack(this.freezeButton), new OverlayStack(this.reverseButton))).row();
        this.contentTable.add(this.slotButtonsTable).row();
        new EditorTooltip(this.editPathButton, EditorGlobals.localizeTooltip("Modify the path vertices"));
        new EditorTooltip(this.freezeButton, EditorGlobals.localizeTooltip("Sets the path's current rotation as 0 and scale as 1"));
        new EditorTooltip(this.reverseButton, EditorGlobals.localizeTooltip("Reverses the path's direction"));
        new EditorTooltip(this.constantSpeedCheckBox, EditorGlobals.localizeTooltip("When unchecked, computing path positions is more efficient but less accurate and movement along the path may not have a constant speed"));
        this.freezeButton.addListener(new PathFreezeTransformListener(this));
        this.reverseButton.addListener(new PathReverseListener(this));
        this.editPathButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (editPathButton.isChecked()) {
                    EditorGlobals.editor.setMode(new PathEditMode((PathAttachmentModel)attachmentModel));
                } else {
                    EditorGlobals.editor.cancelMode();
                }
            }
        });
        this.closedCheckBox.addListener(new PathClosedToggleListener(this));
        this.constantSpeedCheckBox.addListener(new PathConstantSpeedListener(this));
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selection) {
        ItemTreeNode treeNode = selection.first();
        this.setPathAttachment((PathAttachmentModel)treeNode.getValue());
    }

    public void setPathAttachment(PathAttachmentModel path) {
        this.attachmentModel = path;
        this.lengthLabel.setText(EditorGlobals.localize("Path") + ": " + path.name);
        this.setParentButton.setDisabled(EditorGlobals.editor.animateMode);
        this.duplicateButton.setDisabled(EditorGlobals.editor.animateMode);
        this.pathColorButton.setColor(path.color);
        this.pathColorButton.setDisabled(EditorGlobals.editor.animateMode);
        this.closedCheckBox.setDisabled(EditorGlobals.editor.animateMode);
        this.closedCheckBox.setChecked(path.closed);
        this.constantSpeedCheckBox.setDisabled(EditorGlobals.editor.animateMode);
        this.constantSpeedCheckBox.setChecked(path.constantSpeed);
        this.freezeButton.setDisabled(EditorGlobals.editor.animateMode);
        this.reverseButton.setDisabled(EditorGlobals.editor.animateMode);
        this.exportCheckBox.setChecked(path.exportEnabled);
        this.selectCheckBox.setChecked(path.selectable);
        this.nameCheckBox.setChecked(path.deformEnabled);
    }
}

