package com.ownProject.rigflow.editor.action.animation;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.undo.UndoManager;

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

