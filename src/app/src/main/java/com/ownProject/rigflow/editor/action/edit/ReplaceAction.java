package com.ownProject.rigflow.editor.action.edit;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.tree.TreePanel;
import com.ownProject.rigflow.editor.ui.find.FindAndReplaceDialog;

public final class ReplaceAction extends EditorAction {

    @Override
    public boolean execute() {
        Array<Object> selectedItems = new Array<>();
        if (EditorGlobals.tree.uiSelection.isEmpty()) {
            TreePanel treePanel = EditorGlobals.tree;
            treePanel.collectNodeValues(treePanel.selectionHistory.getRootNodes(), selectedItems);
        } else {
            EditorGlobals.tree.getSelectedItems(selectedItems);
        }
        FindAndReplaceDialog findAndReplaceDialog = EditorGlobals.ui.findAndReplaceDialog;
        findAndReplaceDialog.treeSelectionItems = selectedItems;
        findAndReplaceDialog.projectItems.clear();
        findAndReplaceDialog.currentSkinItems.clear();
        int skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(j);
            findAndReplaceDialog.projectItems.add(skeletonModel);
            findAndReplaceDialog.projectItems.addAll(skeletonModel.bones);
            findAndReplaceDialog.projectItems.addAll(skeletonModel.attachments);
            findAndReplaceDialog.projectItems.addAll(skeletonModel.animations);
            findAndReplaceDialog.projectItems.addAll(skeletonModel.skins);
            findAndReplaceDialog.projectItems.addAll(skeletonModel.events);
            findAndReplaceDialog.projectItems.addAll(skeletonModel.slots);
            findAndReplaceDialog.projectItems.addAll(skeletonModel.ikConstraints);
            findAndReplaceDialog.projectItems.addAll(skeletonModel.transformConstraints);
            findAndReplaceDialog.projectItems.addAll(skeletonModel.pathConstraints);
            int attachmentCount = skeletonModel.attachments.size;
            for (int k = 0; k < attachmentCount; ++k) {
                AttachmentModel attachment = skeletonModel.attachments.get(k);
                if (!attachment.isSkinPlaceholder()) continue;
                SkinPlaceholderModel skinPlaceholderModel = (SkinPlaceholderModel)attachment;
                AttachmentModel skinAttachment = skinPlaceholderModel.getSkinAttachment();
                if (skinAttachment == null) continue;
                findAndReplaceDialog.currentSkinItems.add(skinAttachment);
            }
        }
        findAndReplaceDialog.updateScope();
        EditorGlobals.ui.findAndReplaceDialog.show(EditorGlobals.stage);
        return true;
    }
}

