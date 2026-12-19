package org.rigflow.editor.action.animation;

import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.AnimationKeyStateManager;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.properties.TreePropertyContainer;
import org.rigflow.editor.properties.slot.MultiSlotEditPanel;
import org.rigflow.editor.properties.slot.SlotEditPanel;
import org.rigflow.editor.undo.UndoManager;

public final class KeyAttachmentAction extends EditorAction {

    public KeyAttachmentAction(int keycode) {
        super(keycode);
    }

    @Override
    public boolean execute() {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return true;
        }
        TreePropertyContainer treePropertyContainer = EditorGlobals.tree.treePropertyContainer;
        if (treePropertyContainer instanceof SlotEditPanel) {
            AnimationKeyStateManager.keySlotAttachments(Array.with(((SlotEditPanel)treePropertyContainer).slotModel));
            return true;
        }
        if (treePropertyContainer instanceof MultiSlotEditPanel) {
            AnimationKeyStateManager.keySlotAttachments(((MultiSlotEditPanel)treePropertyContainer).slots);
            return true;
        }
        if (EditorGlobals.actions.isSelectionOfType(AttachmentModel.class)) {
            UndoManager.beginGroup();
            Object[] objectArray = EditorGlobals.actions.selected.orderedItems().items;
            int selectedCount = EditorGlobals.actions.selected.size;
            for (int j = 0; j < selectedCount; ++j) {
                AttachmentModel attachment = (AttachmentModel)objectArray[j];
                AnimationKeyStateManager.keySlotAttachments(Array.with(attachment.slot));
            }
            return true;
        }
        return false;
    }
}

