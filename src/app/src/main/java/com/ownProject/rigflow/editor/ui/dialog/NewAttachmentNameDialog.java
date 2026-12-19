package com.ownProject.rigflow.editor.ui.dialog;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;

public abstract class NewAttachmentNameDialog extends NameInputDialog {
    protected BoneModel boneModel;
    protected SlotModel targetSlot;
    protected final SkinPlaceholderModel skinPlaceholderModel;
    private final Array<AttachmentModel> existingAttachments = new Array<>();

    public NewAttachmentNameDialog(String title, String message, BoneModel bone, SlotModel slotModel, SkinPlaceholderModel placeholder) {
        super(title, message, null);
        this.boneModel = bone;
        this.targetSlot = slotModel;
        this.skinPlaceholderModel = placeholder;
        if (placeholder != null) {
            this.textField.setText(placeholder.name);
        } else if (slotModel != null) {
            for (AttachmentModel attachment : slotModel.skeleton.attachments) {
                if (attachment.slot != slotModel || attachment.skinPlaceholder != null) continue;
                this.existingAttachments.add(attachment);
            }
            this.textField.setText(EditorGlobals.uniqueName(slotModel.name, this.existingAttachments, slotModel));
        } else {
            this.textField.setText(bone.name);
        }
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        String name = this.textField.getText().trim();
        if (!this.validateNameNotEmpty(this, name)) {
            return;
        }
        if (this.targetSlot != null && this.skinPlaceholderModel == null && !NewAttachmentNameDialog.validateUniqueNameIn(this, name, null, this.existingAttachments, EditorGlobals.localize("An attachment with this name already exists.\nPlease enter a unique attachment name."))) {
            return;
        }
        super.onResult(result);
    }
}

