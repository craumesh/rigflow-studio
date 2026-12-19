package org.rigflow.editor.properties.bone;

import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.project.ProjectActions;
import org.rigflow.editor.tree.ItemTreeNode;
import org.rigflow.editor.ui.dialog.ConfirmDialog;
import org.rigflow.editor.undo.UndoManager;
import org.rigflow.editor.utils.UnstableOrderedSet;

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

