package org.rigflow.editor.properties.attachment;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.ui.dialog.EditorDialog;
import org.rigflow.editor.undo.UndoManager;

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

