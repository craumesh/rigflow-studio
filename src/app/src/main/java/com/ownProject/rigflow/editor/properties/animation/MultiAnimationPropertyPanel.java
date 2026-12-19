package com.ownProject.rigflow.editor.properties.animation;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.dopesheet.DuplicateKeyedItemsDialog;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.HierarchyModel;
import com.ownProject.rigflow.editor.properties.PropertyGroupBox;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.properties.PropertyPanelBase;
import com.ownProject.rigflow.editor.tool.RedundantKeyCleaner;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.RenameItemsDialog;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.IconSelectBox;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class MultiAnimationPropertyPanel extends PropertyPanelBase {
    Array<AnimationModel> selectedAnimations = new Array<>();
    private ImageTextButton cleanUpButton;
    private PropertyGroupBox optionsGroupBox = new PropertyGroupBox();
    EditorCheckBox exportCheckBox = new EditorCheckBox(EditorGlobals.localize("Export"));
    IconSelectBox folderSelectBox;

    public MultiAnimationPropertyPanel() {
        this.cleanUpButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Clean Up"), "cleanUp");
        Array<String> icons = (Array)Array.with("icon-new", "icon-folder");
        this.folderSelectBox = new IconSelectBox(Array.with(EditorGlobals.localize("New..."), EditorGlobals.localize("Folder")), icons, "icons");
        Actor[] actors = new Actor[]{this.exportCheckBox};
        PropertyGroupHeader propertyGroupHeader = new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options"));
        this.optionsGroupBox.addRow(true, propertyGroupHeader, actors);
        Table buttonTable = new Table();
        buttonTable.add(this.folderSelectBox).padRight(-3.0f);
        buttonTable.add(this.cleanUpButton);
        this.contentTable.add(this.optionsGroupBox).expandX().fillX().padLeft(-2.0f).row();
        this.contentTable.add(buttonTable);
        this.folderSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                String selected = folderSelectBox.getSelected();
                if (selected == null) {
                    return;
                }
                if (selected.equals(EditorGlobals.localize("Folder"))) {
                    AnimationModel animation = selectedAnimations.first();
                    EditorGlobals.projectActions.showNewFolderDialog(animation.skeleton, animation.folder, selectedAnimations.toArray(HierarchyModel.class));
                }
                folderSelectBox.setSelectedIndex(0);
            }
        });
        this.cleanUpButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginGroup();
                RedundantKeyCleaner selectionSnapshot = new RedundantKeyCleaner();
                for (AnimationModel animation : selectedAnimations) {
                    selectionSnapshot.cleanUp(animation);
                }
                selectionSnapshot.refreshAndReport();
            }
        });
        this.exportCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.cancelMode();
                UndoManager.beginGroup();
                for (AnimationModel item : selectedAnimations) {
                    UndoManager.record(item);
                    item.exportEnabled = exportCheckBox.isChecked();
                }
                EditorGlobals.tree.refreshTree();
                UndoManager.commitGroup();
            }
        });
        new EditorTooltip(this.cleanUpButton, EditorGlobals.localizeTooltip("Deletes unnecessary keys"));
        new EditorTooltip(this.exportCheckBox, EditorGlobals.localizeTooltip("When unchecked, the skeleton won't be exported"));
    }

    @Override
    public void onDelete() {
        EditorGlobals.projectActions.confirmDeleteAnimations();
    }

    @Override
    public void onRename() {
        new RenameItemsDialog(this.selectedAnimations).show(EditorGlobals.stage);
    }

    @Override
    public void onDuplicate() {
        new DuplicateKeyedItemsDialog(this.selectedAnimations);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> nodes) {
        this.label.setText(nodes.size + " " + EditorGlobals.localize("Animations"));
        this.duplicateButton.setDisabled(EditorGlobals.editor.animateMode);
        this.selectedAnimations.clear();
        Boolean exportState = null;
        for (ItemTreeNode itemTreeNode : nodes) {
            AnimationModel animation = (AnimationModel)itemTreeNode.getValue();
            this.selectedAnimations.add(animation);
            if (exportState == null) {
                exportState = animation.exportEnabled;
            }
            if (exportState == animation.exportEnabled) continue;
            exportState = Boolean.FALSE;
        }
        this.exportCheckBox.setChecked(exportState);
    }
}

