package com.ownProject.rigflow.editor.ui.dialog;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.OrderedSet.OrderedSetIterator;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.DeletableModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

public final class ConfirmDeleteItemsDialog extends ConfirmDialog {
    private final Array<DeletableModel> deletables;

    public ConfirmDeleteItemsDialog(Array<DeletableModel> itemsToDelete) {
        super(EditorGlobals.localize("Confirm Delete"));
        this.deletables = itemsToDelete;
        this.text(EditorGlobals.localize("Are you sure you want to delete these items?"));
    }

    @Override
    public void onResult(Object result) {
        try {
            if (!((Boolean)result)) {
                return;
            }
            UnstableOrderedSet<SkeletonModel> affectedSkeletons = new UnstableOrderedSet<>();
            boolean deletedSkeleton = false;
            UndoManager.beginGroup();
            for (DeletableModel item : this.deletables) {
                item.delete();
                if (item instanceof SkeletonModel) {
                    deletedSkeleton = true;
                }
                if (deletedSkeleton) continue;
                affectedSkeletons.add(item.getActiveSkeleton());
            }
            UndoManager.commitGroup();
            EditorGlobals.tree.uiSelection.clear();
            EditorGlobals.actions.clearSelection();
            if (deletedSkeleton) {
                EditorGlobals.tree.rebuildAllTrees();
            } else {
                OrderedSetIterator<SkeletonModel> orderedSetIterator = affectedSkeletons.iterator();
                while (orderedSetIterator.hasNext()) {
                    SkeletonModel skeleton = orderedSetIterator.next();
                    EditorGlobals.tree.rebuildSkeletonTree(skeleton);
                }
            }
            if (EditorGlobals.editor.animateMode) {
                EditorGlobals.editor.applyAnimations(true);
            }
            EditorGlobals.editor.updateAllSkeletons();
            EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
            EditorGlobals.ui.updateToolbar();
        }
        catch (RuntimeException e) {
            throw new RuntimeException("Error deleting: " + this.deletables, e);
        }
    }
}

