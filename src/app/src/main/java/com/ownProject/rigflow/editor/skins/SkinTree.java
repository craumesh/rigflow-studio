package com.ownProject.rigflow.editor.skins;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.HierarchyModel;
import com.ownProject.rigflow.editor.model.SelectableModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.tree.ItemTree;
import com.ownProject.rigflow.editor.tree.SelectableModelTreeNode;

public class SkinTree extends ItemTree {
    public SkinPanel ownerPanel;

    public SkinTree(SkinPanel skinPanel) {
        super(EditorGlobals.skin.getDrawable("icon-skin"));
        this.ownerPanel = skinPanel;
    }

    @Override
    protected final SelectableModelTreeNode createNode(SelectableModel model) {
        if (model instanceof TreeFolderModel) {
            return new SelectableModelTreeNode(model);
        }
        return new SkinTreeNode(this.ownerPanel, (SkinModel)model);
    }

    @Override
    protected final void onDoubleClick(SelectableModel selectableModel, int button) {
        if (EditorGlobals.isLeftButton(button)) {
            EditorGlobals.ui.startRename(selectableModel.getActiveSkeleton(), selectableModel);
        }
    }

    @Override
    protected final void onModelSelected(HierarchyModel hierarchyModel) {
        SkinModel skinModel = (SkinModel)hierarchyModel;
        if (skinModel == null) {
            SkeletonModel skeletonModel = this.ownerPanel.skeletonSelectBox.getSelection().first();
            SkinModel activeSkin = skeletonModel != null ? skeletonModel.skin : null;
            if (activeSkin != null) {
                SkinModel previousSkin = activeSkin.skeleton.skin;
                if (previousSkin != null) {
                    if (EditorGlobals.editor.skinBackHistory.size > 50) {
                        EditorGlobals.editor.skinBackHistory.removeIndex(0);
                    }
                    EditorGlobals.editor.skinBackHistory.add(previousSkin);
                }
                EditorGlobals.editor.skinForwardHistory.clear();
                skeletonModel.setSkinActive(activeSkin, false, true);
                EditorGlobals.ui.refreshAfterSkinChange(activeSkin);
            }
        } else {
            if (skinModel != skinModel.skeleton.skin) {
                SkinModel skeletonSkin = skinModel.skeleton.skin;
                if (skeletonSkin != null) {
                    if (EditorGlobals.editor.skinBackHistory.size > 50) {
                        EditorGlobals.editor.skinBackHistory.removeIndex(0);
                    }
                    EditorGlobals.editor.skinBackHistory.add(skeletonSkin);
                }
                EditorGlobals.editor.skinForwardHistory.clear();
                skinModel.skeleton.setSkinActive(skinModel, true, true);
                EditorGlobals.ui.refreshAfterSkinChange(skinModel);
            }
            EditorGlobals.tree.selectItem(skinModel, false);
        }
    }
}

