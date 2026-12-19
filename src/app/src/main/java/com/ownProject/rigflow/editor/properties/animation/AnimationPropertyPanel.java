package com.ownProject.rigflow.editor.properties.animation;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.EditorModelBase;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.properties.PropertyGroupBox;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.properties.PropertyPanelBase;
import com.ownProject.rigflow.editor.tool.RedundantKeyCleaner;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.TreePanel;
import com.ownProject.rigflow.editor.ui.dialog.RenameNamedItemDialog;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.IconSelectBox;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class AnimationPropertyPanel extends PropertyPanelBase {
    AnimationModel animationModel;
    private PropertyGroupBox propertyGroupBox = new PropertyGroupBox();
    EditorCheckBox exportCheckBox = new EditorCheckBox(EditorGlobals.localize("Export"));
    private ImageTextButton cleanUpButton;
    IconSelectBox newSelectBox;

    public AnimationPropertyPanel() {
        Actor[] actors = new Actor[]{this.exportCheckBox};
        PropertyGroupHeader propertyGroupHeader = new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options"));
        this.propertyGroupBox.addRow(true, propertyGroupHeader, actors);
        this.cleanUpButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Clean Up"), "cleanUp");
        Array<String> icons = (Array)Array.with("icon-new", "icon-folder");
        this.newSelectBox = new IconSelectBox(Array.with(EditorGlobals.localize("New..."), EditorGlobals.localize("Folder")), icons, "icons");
        Table buttonTable = new Table();
        buttonTable.add(this.newSelectBox).padRight(-3.0f);
        buttonTable.add(this.cleanUpButton);
        this.contentTable.add(this.propertyGroupBox).expandX().fillX().padLeft(-2.0f).row();
        this.contentTable.add(buttonTable);
        this.newSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                String selected = newSelectBox.getSelected();
                if (selected == null) {
                    return;
                }
                if (selected.equals(EditorGlobals.localize("Folder"))) {
                    EditorGlobals.projectActions.showNewFolderDialog(animationModel.skeleton, animationModel.folder, animationModel);
                }
                newSelectBox.setSelectedIndex(0);
            }
        });
        this.cleanUpButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginGroup();
                RedundantKeyCleaner keyCleaner = new RedundantKeyCleaner();
                keyCleaner.cleanUp(animationModel);
                keyCleaner.refreshAndReport();
            }
        });
        this.exportCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.cancelMode();
                UndoManager.beginAndRecord(animationModel);
                animationModel.exportEnabled = exportCheckBox.isChecked();
                EditorGlobals.tree.refreshTree();
                UndoManager.commitGroup();
            }
        });
        new EditorTooltip(this.exportCheckBox, EditorGlobals.localizeTooltip("When unchecked, the skeleton won't be exported"));
        new EditorTooltip(this.cleanUpButton, EditorGlobals.localizeTooltip("Deletes unnecessary keys"));
    }

    @Override
    public void onDuplicate() {
        UndoManager.beginGroup();
        AnimationModel copy = (AnimationModel)this.animationModel.duplicate(false);
        EditorModelBase model = copy.skeleton;
        TreePanel tree = EditorGlobals.tree;
        tree.rebuildSkeletonTree((SkeletonModel)model, true, true);
        model = copy;
        tree = EditorGlobals.tree;
        tree.selectItem(model, true);
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.ui.updateToolbar();
    }

    @Override
    public void onDelete() {
        EditorGlobals.projectActions.confirmDeleteAnimations();
    }

    @Override
    public void onRename() {
        RenameNamedItemDialog.forAnimation(EditorGlobals.projectActions, this.animationModel).show(EditorGlobals.stage);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> nodes) {
        ItemTreeNode node = nodes.first();
        this.setAnimationModel((AnimationModel)node.getValue());
    }

    public void setAnimationModel(AnimationModel animation) {
        this.animationModel = animation;
        this.label.setText(EditorGlobals.localize("Animation") + ": " + animation.name);
        this.exportCheckBox.setChecked(animation.exportEnabled);
    }
}

