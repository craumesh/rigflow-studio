package com.ownProject.rigflow.editor.properties.slot;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;

public final class SetSlotParentDialog extends EditorDialog {
    private BoneModel targetBone;
    private AttachmentModel attachmentModel;
    private EditorTextField textField;

    public SetSlotParentDialog(BoneModel boneModel, AttachmentModel attachment, boolean isMoveAttachment) {
        super("");
        this.targetBone = boneModel;
        this.attachmentModel = attachment;
        this.getTitleLabel().setText((attachment != null ? EditorGlobals.localize("Set Parent") : EditorGlobals.localize("New Slot#startcaps")));
        String slotName = attachment == null ? "" : attachment.name;
        if (attachment instanceof RegionAttachmentModel) {
            RegionAttachmentModel regionAttachmentModel = (RegionAttachmentModel)attachment;
            if (regionAttachmentModel.name.equals("__drag")) {
                slotName = regionAttachmentModel.getResolvedImagePath();
            }
        }
        this.textField = new EditorTextField(EditorGlobals.uniqueName(slotName, boneModel.skeleton.slots, null));
        this.textField.setFocusTraversal(false);
        this.getContentTable().padTop(2.0f).padBottom(10.0f);
        this.getContentTable().defaults().left();
        this.text(attachment == null || !isMoveAttachment ? EditorGlobals.localize("Enter a name to create a new slot:") : EditorGlobals.localize("Move the attachment to a new slot:"));
        this.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("OK"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
        this.getContentTable().row();
        this.getContentTable().add(this.textField).fillX();
    }

    public EditorDialog show(Stage stage) {
        super.show(stage);
        stage.setKeyboardFocus(this.textField);
        this.textField.selectAll();
        return this;
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        String text = this.textField.getText().trim();
        EditorGlobals.projectActions.createSlotModel(this, this.targetBone, text, this.attachmentModel, false);
    }
}

