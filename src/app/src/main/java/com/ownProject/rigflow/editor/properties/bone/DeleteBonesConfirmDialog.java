package com.ownProject.rigflow.editor.properties.bone;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.project.ProjectActions;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.ConfirmDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

public final class DeleteBonesConfirmDialog extends ConfirmDialog {
    private ProjectActions projectActions;

    public DeleteBonesConfirmDialog(ProjectActions actions, String message) {
        super(message);
        this.projectActions = actions;
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        if (this.projectActions.uiSelection.isEmpty()) {
            return;
        }
        UndoManager.beginGroup();
        UnstableOrderedSet<SkeletonModel> skeletons = new UnstableOrderedSet<>();
        Array<ItemTreeNode> selectedNodes = this.projectActions.uiSelection.toArray();
        for (ItemTreeNode itemTreeNode : selectedNodes) {
            BoneModel bone = (BoneModel)itemTreeNode.getValue();
            bone.delete();
            skeletons.add(bone.skeleton);
        }
        UndoManager.commitGroup();
        for (SkeletonModel skeleton : skeletons) {
            this.projectActions.treePanel.rebuildSkeletonTree(skeleton, true, true);
        }
        if (EditorGlobals.editor.animateMode) {
            EditorGlobals.editor.applyAnimations(false, 0.0f, true);
        }
        this.projectActions.uiSelection.clear();
        EditorGlobals.actions.clearSelection();
    }
}

