package org.rigflow.editor.action.animation;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.AnimationKeyStateManager;
import org.rigflow.editor.model.VertexAttachmentModel;
import org.rigflow.editor.runtime.animation.RotateTimeline;
import org.rigflow.editor.runtime.animation.ScaleTimeline;
import org.rigflow.editor.runtime.animation.ShearTimeline;
import org.rigflow.editor.runtime.animation.TranslateTimeline;
import org.rigflow.editor.undo.UndoManager;

public final class KeyActiveAction extends EditorAction {

    public KeyActiveAction(int keycode) {
        super(keycode);
    }

    @Override
    public boolean execute() {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return true;
        }
        if (EditorGlobals.actions.isSelectionOfType(VertexAttachmentModel.class)) {
            UndoManager.beginGroup();
            Object[] selectedItems = EditorGlobals.actions.selected.orderedItems().items;
            int selectedCount = EditorGlobals.actions.selected.size;
            for (int j = 0; j < selectedCount; ++j) {
                AnimationKeyStateManager.keyDeform((VertexAttachmentModel)selectedItems[j]);
            }
            return true;
        }
        if (EditorGlobals.actions.selectionBox == EditorGlobals.actions.poseTool || EditorGlobals.actions.selectionBox == EditorGlobals.actions.rotateTool) {
            UndoManager.beginGroup();
            AnimationKeyStateManager.keySelectedBones(RotateTimeline.class);
            EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
            EditorGlobals.ui.updateToolbar();
            return true;
        }
        if (EditorGlobals.actions.selectionBox == EditorGlobals.actions.scaleTool) {
            UndoManager.beginGroup();
            AnimationKeyStateManager.keySelectedBones(ScaleTimeline.class);
            EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
            EditorGlobals.ui.updateToolbar();
            return true;
        }
        if (EditorGlobals.actions.selectionBox == EditorGlobals.actions.shearTool) {
            UndoManager.beginGroup();
            AnimationKeyStateManager.keySelectedBones(ShearTimeline.class);
            EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
            EditorGlobals.ui.updateToolbar();
            return true;
        }
        if (EditorGlobals.actions.selectionBox == EditorGlobals.actions.translateTool) {
            UndoManager.beginGroup();
            AnimationKeyStateManager.keySelectedBones(TranslateTimeline.class);
            EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
            EditorGlobals.ui.updateToolbar();
            return true;
        }
        return true;
    }
}

