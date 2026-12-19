package org.rigflow.editor.action.edit;

import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.HierarchyModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.TreeFolderModel;
import org.rigflow.editor.tree.ItemTreeNode;

public final class NewFolderAction extends EditorAction {

    public NewFolderAction(int context) {
        super(context);
    }

    @Override
    public boolean execute() {
        if (EditorGlobals.tree.uiSelection.isEmpty()) {
            return false;
        }
        Array<SkeletonModel> selection = EditorGlobals.tree.getSelectedSkeletons();
        if (selection.size != 1) {
            return false;
        }
        SkeletonModel skeletonModel = selection.first();
        ItemTreeNode node = EditorGlobals.tree.uiSelection.first();
        Object selectedObject = node.getValue();
        if (selectedObject == skeletonModel.animationsNode) {
            EditorGlobals.projectActions.showNewFolderDialog(skeletonModel, skeletonModel.animationsRoot);
        } else if (selectedObject == skeletonModel.skinsNode) {
            EditorGlobals.projectActions.showNewFolderDialog(skeletonModel, skeletonModel.skinsRoot);
        } else if (selectedObject == skeletonModel.eventsNode) {
            EditorGlobals.projectActions.showNewFolderDialog(skeletonModel, skeletonModel.eventsRoot);
        } else if (selectedObject instanceof TreeFolderModel) {
            EditorGlobals.projectActions.showNewFolderDialog(skeletonModel, (TreeFolderModel)selectedObject);
        } else if (selectedObject instanceof HierarchyModel) {
            HierarchyModel hierarchyModel = (HierarchyModel)selectedObject;
            HierarchyModel[] selectedModels = new HierarchyModel[EditorGlobals.tree.uiSelection.items().size];
            int index = 0;
            for (ItemTreeNode selectedNode : EditorGlobals.tree.uiSelection.toArray()) {
                selectedModels[index++] = (HierarchyModel)selectedNode.getValue();
            }
            EditorGlobals.projectActions.showNewFolderDialog(skeletonModel, hierarchyModel.getFolder(), selectedModels);
        } else {
            return false;
        }
        return true;
    }
}

