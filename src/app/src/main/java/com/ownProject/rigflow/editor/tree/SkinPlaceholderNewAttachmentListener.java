package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.properties.attachment.SkinPlaceholderNewAttachmentPanel;

public final class SkinPlaceholderNewAttachmentListener extends ChangeListener {
    private SkinPlaceholderNewAttachmentPanel attachmentPropertyPanel;

    public SkinPlaceholderNewAttachmentListener(SkinPlaceholderNewAttachmentPanel panel) {
        this.attachmentPropertyPanel = panel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        SkinPlaceholderModel placeholder = (SkinPlaceholderModel)this.attachmentPropertyPanel.attachmentModel;
        SlotModel slot = placeholder.slot;
        if (this.attachmentPropertyPanel.skinPlaceholderSelectBox.getSelectedIndex() == 0) {
            return;
        }
        if (this.attachmentPropertyPanel.skinPlaceholderSelectBox.getSelected().equals(EditorGlobals.localize("Bounding Box"))) {
            EditorGlobals.projectActions.showNewBoundingBoxDialog(slot.bone, slot, placeholder);
        } else if (this.attachmentPropertyPanel.skinPlaceholderSelectBox.getSelected().equals(EditorGlobals.localize("Clipping"))) {
            EditorGlobals.projectActions.showNewClippingDialog(slot.bone, slot, placeholder);
        } else if (this.attachmentPropertyPanel.skinPlaceholderSelectBox.getSelected().equals(EditorGlobals.localize("Point"))) {
            EditorGlobals.projectActions.showNewPointDialog(slot.bone, slot, placeholder);
        } else if (this.attachmentPropertyPanel.skinPlaceholderSelectBox.getSelected().equals(EditorGlobals.localize("Path"))) {
            EditorGlobals.projectActions.showNewPathDialog(slot.bone, slot, placeholder);
        } else if (this.attachmentPropertyPanel.skinPlaceholderSelectBox.getSelected().equals(EditorGlobals.localize("Skeleton Attachment"))) {
            EditorGlobals.projectActions.showNewSkeletonAttachmentDialog(slot.bone, slot, placeholder);
        }
        this.attachmentPropertyPanel.skinPlaceholderSelectBox.setSelectedIndex(0);
    }
}

