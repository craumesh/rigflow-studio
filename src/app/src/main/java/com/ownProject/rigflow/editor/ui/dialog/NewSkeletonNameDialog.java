package com.ownProject.rigflow.editor.ui.dialog;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;

public final class NewSkeletonNameDialog extends NameInputDialog {

    public NewSkeletonNameDialog(String title, String message, NamedItem namedItem) {
        super(title, message, namedItem);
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
        if (!NewSkeletonNameDialog.validateUniqueNameIn(this, name, null, EditorGlobals.editor.project.skeletons, EditorGlobals.localize("A skeleton with this name already exists.\nPlease enter a unique skeleton name."))) {
            return;
        }
        super.onResult(result);
    }

    @Override
    public void applyName(String name) {
        SkeletonModel skeletonModel = EditorGlobals.editor.project.addSkeleton(name);
        AnimationModel animation = new AnimationModel();
        animation.skeleton = skeletonModel;
        animation.name = "animation";
        skeletonModel.animations.add(animation);
        skeletonModel.animationsRoot.addItem(animation, false);
        animation.setSelected(true);
        EditorGlobals.tree.rebuildAllTrees();
        ItemTreeNode itemTreeNode = EditorGlobals.selectionHistory.findNode(skeletonModel);
        if (itemTreeNode != null) {
            itemTreeNode.setExpanded(true);
        }
        EditorGlobals.ui.updateToolbar();
    }
}

