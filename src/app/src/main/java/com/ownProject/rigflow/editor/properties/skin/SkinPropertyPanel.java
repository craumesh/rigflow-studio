package com.ownProject.rigflow.editor.properties.skin;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkinMembershipService;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.properties.PropertyGroupBox;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.properties.PropertyPanelBase;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.IconSelectBox;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class SkinPropertyPanel extends PropertyPanelBase {
    SkinModel skinModel;
    private PropertyGroupBox propertyGroupBox = new PropertyGroupBox();
    EditorCheckBox exportCheckBox = new EditorCheckBox(EditorGlobals.localize("Export"));
    IconSelectBox folderSelectBox;
    ImageTextButton addToSkinButton;

    public SkinPropertyPanel() {
        Array<String> iconNames = (Array)Array.with("icon-new", "icon-folder");
        this.folderSelectBox = new IconSelectBox(Array.with(EditorGlobals.localize("New..."), EditorGlobals.localize("Folder")), iconNames, "icons");
        this.addToSkinButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Add to Skin"), "skinAdd", "toggle");
        Table buttonTable = new Table();
        buttonTable.add(this.folderSelectBox);
        buttonTable.add(new OverlayStack(this.addToSkinButton)).padLeft(-3.0f);
        this.propertyGroupBox.addRow(true, new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options")), this.exportCheckBox);
        this.contentTable.add(this.propertyGroupBox).expandX().fillX().padLeft(-2.0f).row();
        this.contentTable.add(buttonTable);
        new EditorTooltip(this.exportCheckBox, EditorGlobals.localizeTooltip("When unchecked, the skin won't be exported"));
        this.folderSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                String selected = folderSelectBox.getSelected();
                if (selected == null) {
                    return;
                }
                if (selected.equals(EditorGlobals.localize("Folder"))) {
                    EditorGlobals.projectActions.showNewFolderDialog(skinModel.skeleton, skinModel.folder, skinModel);
                }
                folderSelectBox.setSelectedIndex(0);
            }
        });
        this.exportCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.cancelMode();
                UndoManager.beginAndRecord(skinModel);
                skinModel.exportEnabled = exportCheckBox.isChecked();
                EditorGlobals.tree.refreshTree();
                UndoManager.commitGroup();
            }
        });
        this.addToSkinButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!addToSkinButton.isChecked()) {
                    addToSkinButton.setChecked(false);
                    EditorGlobals.editor.cancelMode();
                    return;
                }
                SkinMembershipService.beginAddToSkins(Array.with(skinModel), addToSkinButton);
            }
        });
    }

    @Override
    public void onDuplicate() {
        new DuplicateSkinDialog(this.skinModel).show(EditorGlobals.stage);
    }

    @Override
    public void onDelete() {
        EditorGlobals.projectActions.confirmDeleteSkins();
    }

    @Override
    public void onRename() {
        EditorGlobals.projectActions.showRenameSkinDialog(this.skinModel);
    }

    @Override
    public void onFocus() {
        SkinModel skin = this.skinModel;
        EditorGlobals.tree.selectItem(skin, true);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selection) {
        ItemTreeNode itemTreeNode = selection.first();
        this.showSkin((SkinModel)itemTreeNode.getValue(), ((ItemTreeNode)itemTreeNode.getParent()).getValue() instanceof SkinPlaceholderModel);
    }

    public void showSkin(SkinModel skin, boolean fromPlaceholder) {
        this.skinModel = skin;
        this.exportCheckBox.setChecked(skin.exportEnabled);
        this.label.setText(EditorGlobals.localize("Skin") + ": " + skin.name);
        this.duplicateButton.setDisabled(EditorGlobals.editor.animateMode);
        this.addToSkinButton.setDisabled(EditorGlobals.editor.animateMode);
        this.setFocusButtonVisible(fromPlaceholder, false);
    }
}

