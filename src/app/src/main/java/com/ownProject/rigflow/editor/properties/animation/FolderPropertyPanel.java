package com.ownProject.rigflow.editor.properties.animation;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.model.TreeFolderNodeModel;
import com.ownProject.rigflow.editor.properties.PropertyPanelBase;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.widget.IconSelectBox;

public final class FolderPropertyPanel extends PropertyPanelBase {
    TreeFolderModel treeFolderModel;
    public IconSelectBox iconSelectBox;

    public FolderPropertyPanel() {
        this.duplicateButton.setDisabled(true);
        this.iconSelectBox = new IconSelectBox(new Array<>(), new Array<>(), "icons");
        this.contentTable.add(this.iconSelectBox);
        this.iconSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                String selected = iconSelectBox.getSelected();
                if (selected == null) {
                    return;
                }
                if (selected.equals(EditorGlobals.localize("Animation"))) {
                    EditorGlobals.projectActions.showNewAnimationDialog(treeFolderModel.skeleton, treeFolderModel);
                } else if (selected.equals(EditorGlobals.localize("Skin"))) {
                    EditorGlobals.projectActions.showNewSkinDialog(treeFolderModel.skeleton, treeFolderModel);
                } else if (selected.equals(EditorGlobals.localize("Event"))) {
                    EditorGlobals.projectActions.showNewEventDialog(treeFolderModel.skeleton, treeFolderModel);
                } else if (selected.equals(EditorGlobals.localize("Folder"))) {
                    EditorGlobals.projectActions.showNewFolderDialog(treeFolderModel.skeleton, treeFolderModel);
                }
                iconSelectBox.setSelectedIndex(0);
            }
        });
    }

    @Override
    public void onDelete() {
        EditorGlobals.projectActions.confirmDeleteFolders();
    }

    @Override
    public void onRename() {
        EditorGlobals.projectActions.showRenameFolderDialog(this.treeFolderModel);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selection) {
        ItemTreeNode treeNode = selection.first();
        this.treeFolderModel = (TreeFolderModel)treeNode.getValue();
        this.label.setText(EditorGlobals.localize("Folder") + ": " + this.treeFolderModel.name);
        String iconNames = null;
        String itemLabels = null;
        TreeFolderNodeModel folderNodeModel = this.treeFolderModel.getRoot().treeNodeModel;
        if (folderNodeModel == this.treeFolderModel.skeleton.animationsNode) {
            iconNames = "icon-animation";
            itemLabels = EditorGlobals.localize("Animation");
        } else if (folderNodeModel == this.treeFolderModel.skeleton.skinsNode) {
            iconNames = "icon-skin";
            itemLabels = EditorGlobals.localize("Skin");
        } else if (folderNodeModel == this.treeFolderModel.skeleton.eventsNode) {
            iconNames = "icon-event";
            itemLabels = EditorGlobals.localize("Event");
        }
        Array<String> menuIcons = Array.with("icon-new", iconNames, "icon-folder");
        Array<String> menuItems = Array.with(EditorGlobals.localize("New..."), itemLabels, EditorGlobals.localize("Folder"));
        this.iconSelectBox.setItemsWithIconNames(menuItems, menuIcons);
    }
}

