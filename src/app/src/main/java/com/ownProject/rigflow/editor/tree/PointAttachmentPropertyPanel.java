package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.properties.attachment.AttachmentPropertyPanel;

public final class PointAttachmentPropertyPanel extends AttachmentPropertyPanel {
    public PointAttachmentPropertyPanel() {
        this.attachmentPropertyBox.addRow(false, new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options")), this.selectCheckBox, this.exportCheckBox, this.nameCheckBox);
        this.attachmentPropertyBox.addRow(true, new PropertyGroupHeader("icon-color", EditorGlobals.localize("Color")), this.colorPreviewButton);
        this.contentTable.add(this.attachmentPropertyBox).expandX().fillX().padLeft(-2.0f);
        this.contentTable.row();
        this.contentTable.add(this.slotButtonsTable);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selectedNodes) {
        this.setPointAttachment((PointAttachmentModel)selectedNodes.first().getValue());
    }

    public void setPointAttachment(PointAttachmentModel pointAttachment) {
        this.attachmentModel = pointAttachment;
        this.label.setText(EditorGlobals.localize("Point") + ": " + pointAttachment.name);
        boolean isAnimateMode = EditorGlobals.editor.animateMode;
        this.setParentButton.setDisabled(isAnimateMode);
        this.selectCheckBox.setChecked(pointAttachment.selectable);
        this.exportCheckBox.setChecked(pointAttachment.exportEnabled);
        this.nameCheckBox.setChecked(pointAttachment.deformEnabled);
        this.colorPreviewButton.setColor(pointAttachment.color);
        isAnimateMode = EditorGlobals.editor.animateMode;
        this.colorPreviewButton.setDisabled(isAnimateMode);
        isAnimateMode = EditorGlobals.editor.animateMode;
        this.duplicateButton.setDisabled(isAnimateMode);
    }
}

