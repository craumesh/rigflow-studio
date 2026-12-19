package com.ownProject.rigflow.editor.properties.animation;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.properties.PropertyGroupBox;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.properties.PropertyPanelBase;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.RenameNamedItemDialog;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class SkeletonPropertyPanel extends PropertyPanelBase {
    public SkeletonModel skeletonModel;
    private PropertyGroupBox propertyGroupBox = new PropertyGroupBox();
    EditorCheckBox exportCheckBox = new EditorCheckBox(EditorGlobals.localize("Export"));

    public SkeletonPropertyPanel() {
        Actor[] actors = new Actor[]{this.exportCheckBox};
        PropertyGroupHeader propertyGroupHeader = new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options"));
        this.propertyGroupBox.addRow(true, propertyGroupHeader, actors);
        this.contentTable.add(this.propertyGroupBox).expandX().fillX().padLeft(-2.0f);
        new EditorTooltip(this.exportCheckBox, EditorGlobals.localizeTooltip("When unchecked, the skeleton won't be exported"));
        this.exportCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.cancelMode();
                UndoManager.beginAndRecord(skeletonModel);
                skeletonModel.exportEnabled = exportCheckBox.isChecked();
                EditorGlobals.tree.refreshTree();
                UndoManager.commitGroup();
            }
        });
    }

    @Override
    public void onDuplicate() {
        UndoManager.beginGroup();
        SkeletonModel skeleton = (SkeletonModel)this.skeletonModel.duplicate(false);
        EditorGlobals.tree.rebuildAllTrees(true);
        EditorGlobals.tree.selectItem(skeleton, true);
        EditorGlobals.tree.refreshTree();
        EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        EditorGlobals.ui.updateToolbar();
    }

    @Override
    public void onDelete() {
        EditorGlobals.projectActions.confirmDeleteSkeletons();
    }

    @Override
    public void onRename() {
        RenameNamedItemDialog.forSkeleton(this.skeletonModel).show(EditorGlobals.stage);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selectedNodes) {
        ItemTreeNode treeNode = selectedNodes.first();
        this.setSkeletonModel((SkeletonModel)treeNode.getValue());
    }

    public void setSkeletonModel(SkeletonModel skeletonModel) {
        this.skeletonModel = skeletonModel;
        this.exportCheckBox.setChecked(skeletonModel.exportEnabled);
        this.label.setText(EditorGlobals.localize("Skeleton") + ": " + skeletonModel.name);
        this.duplicateButton.setDisabled(EditorGlobals.editor.animateMode);
    }
}

