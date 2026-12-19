package com.ownProject.rigflow.editor.properties.attachment;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;

final class DuplicateAttachmentDialog extends EditorDialog {
    private AttachmentPropertyPanel panel;

    DuplicateAttachmentDialog(AttachmentPropertyPanel panel, String title) {
        super(title);
        this.panel = panel;
    }

    @Override
    public void onResult(Object result) {
        UndoManager.beginGroup();
        AttachmentModel attachmentModel = (AttachmentModel)this.panel.attachmentModel.duplicate((Boolean)result);
        EditorGlobals.tree.rebuildSkeletonTree(attachmentModel.getActiveSkeleton());
        EditorGlobals.tree.selectItem(attachmentModel, true);
        EditorGlobals.tree.refreshTree();
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.ui.updateToolbar();
    }
}

