package com.ownProject.rigflow.editor.ui.dialog;

import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.RenamableItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.properties.attachment.RenameAttachmentDialogState;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;

public final class RenameAttachmentDialog extends NameInputDialog {
    private CheckBox clearPathFileCheckBox;
    private AttachmentModel attachmentModel;

    public RenameAttachmentDialog(String title, String message, NamedItem namedItem, AttachmentModel attachment) {
        super(title, message, namedItem);
        this.attachmentModel = attachment;
        this.clearPathFileCheckBox = new EditorCheckBox(EditorGlobals.localize("Clear path#file"));
        if (this.attachmentModel instanceof RenamableItem && !this.attachmentModel.name.equals(((RenamableItem)this.attachmentModel).getResolvedImagePath())) {
            this.getContentTable().row();
            this.getContentTable().add(this.clearPathFileCheckBox).row();
            this.clearPathFileCheckBox.setChecked(RenameAttachmentDialogState.clearPathChecked);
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
        if (name.equals("__drag")) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Name reserved"), "The attachment name \"__drag\" is reserved.\nPlease enter a different name.", this);
            return;
        }
        if (this.attachmentModel.skinPlaceholder == null && !RenameAttachmentDialog.validateUniqueName(this, name, this.attachmentModel, EditorGlobals.localize("An attachment with this name already exists.\nPlease enter a unique attachment name."))) {
            return;
        }
        super.onResult(result);
    }

    @Override
    public void applyName(String newName) {
        if (this.attachmentModel instanceof RenamableItem && !this.attachmentModel.name.equals(((RenamableItem)this.attachmentModel).getResolvedImagePath())) {
            RenameAttachmentDialogState.clearPathChecked = this.clearPathFileCheckBox.isChecked();
            if (RenameAttachmentDialogState.clearPathChecked) {
                ((RenamableItem)this.attachmentModel).setImagePath("");
            }
        }
        this.attachmentModel.name = newName;
        this.attachmentModel.updateAttachment();
        SkeletonModel skeletonModel = this.attachmentModel.getActiveSkeleton();
        EditorGlobals.tree.rebuildSkeletonTree(skeletonModel, true, true);
        EditorGlobals.ui.updateToolbar();
    }
}

