package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.ui.widget.IconSelectBox;

public final class SkeletonSkinsPropertyPanel extends TreePropertyContainer {
    public SkeletonModel skeletonModel;
    public IconSelectBox skinSelectBox;

    public SkeletonSkinsPropertyPanel() {
        this.label.setText(EditorGlobals.localize("Skins"));
        Array<String> icons = Array.with("icon-new", "icon-skin", "icon-folder");
        this.skinSelectBox = new IconSelectBox(Array.with(EditorGlobals.localize("New..."), EditorGlobals.localize("Skin"), EditorGlobals.localize("Folder")), icons, "icons");
        this.contentTable.add(this.skinSelectBox);
        this.skinSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                String selectedOption = skinSelectBox.getSelected();
                if (selectedOption == null) {
                    return;
                }
                if (selectedOption.equals(EditorGlobals.localize("Skin"))) {
                    EditorGlobals.projectActions.showNewSkinDialog(skeletonModel, skeletonModel.skinsRoot);
                } else if (selectedOption.equals(EditorGlobals.localize("Folder"))) {
                    EditorGlobals.projectActions.showNewFolderDialog(skeletonModel, skeletonModel.skinsRoot);
                }
                skinSelectBox.setSelectedIndex(0);
            }
        });
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selectedNodes) {
        ItemTreeNode node = selectedNodes.first();
        ItemTreeNode parent = (ItemTreeNode)node.getParent();
        SkeletonModel skeletonModel = (SkeletonModel)parent.getValue();
        this.skeletonModel = skeletonModel;
    }
}

