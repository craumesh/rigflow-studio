package com.ownProject.rigflow.editor.project;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.ui.dialog.NameInputDialog;
import java.util.concurrent.atomic.AtomicReference;

final class NewSkinPlaceholderNameDialog extends NameInputDialog {
    private SlotModel slot;
    private AttachmentModel attachmentModel;
    private AtomicReference<SkinPlaceholderModel> placeholderResult;
    private BoneModel boneModel;
    private Runnable onCreated;
    private ProjectActions projectActions;

    NewSkinPlaceholderNameDialog(ProjectActions actions, String title, String prompt, NamedItem namedItem, SlotModel slotModel, AttachmentModel attachment, AtomicReference<SkinPlaceholderModel> placeholderResult, BoneModel bone, Runnable callback) {
        super(title, prompt, namedItem);
        this.projectActions = actions;
        this.slot = slotModel;
        this.attachmentModel = attachment;
        this.placeholderResult = placeholderResult;
        this.boneModel = bone;
        this.onCreated = callback;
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
        if (this.slot != null) {
            Array<AttachmentModel> slotAttachments = new Array<>();
            for (AttachmentModel attachment : this.slot.skeleton.attachments) {
                if (attachment.slot != this.slot || attachment.skinPlaceholder != null) continue;
                slotAttachments.add(attachment);
            }
            if (!NewSkinPlaceholderNameDialog.validateUniqueNameIn(this, name, this.attachmentModel, slotAttachments, EditorGlobals.localize("An attachment with this name already exists.\nPlease enter a unique attachment name."))) {
                return;
            }
        }
        super.onResult(result);
    }

    @Override
    public void applyName(String inputName) {
        if (this.slot == null) {
            SkinPlaceholderModel placeholder = new SkinPlaceholderModel();
            this.placeholderResult.set(placeholder);
            placeholder.name = inputName;
            this.projectActions.createSlotModel(this, this.boneModel, inputName, placeholder, false);
        } else {
            SkinPlaceholderModel placeholder = this.projectActions.createSkinPlaceholder(inputName, this.slot);
            this.placeholderResult.set(placeholder);
            if (this.onCreated != null) {
                this.onCreated.run();
            }
            this.projectActions.treePanel.rebuildSkeletonTree(this.slot.skeleton);
            this.projectActions.treePanel.selectItem(placeholder, true);
            EditorGlobals.editor.selectionMgr.onSelectionChanged();
            EditorGlobals.ui.updateToolbar();
        }
    }
}

