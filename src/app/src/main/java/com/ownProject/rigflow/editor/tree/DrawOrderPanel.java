package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class DrawOrderPanel extends TreePropertyContainer {
    private ImageTextButton resetButton;
    SkeletonModel skeletonModel;

    public DrawOrderPanel() {
        this.label.setText(EditorGlobals.localize("Draw Order#startcaps"));
        this.resetButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Reset"), "reset");
        this.contentTable.add(this.resetButton);
        new EditorTooltip(this.resetButton, EditorGlobals.localizeTooltip("Reset draw order to setup pose"));
        this.resetButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginAndRecord(skeletonModel.drawOrder);
                skeletonModel.drawOrder.clear();
                skeletonModel.drawOrder.addAll(skeletonModel.slots);
                SkeletonModel skeleton = skeletonModel;
                EditorGlobals.tree.rebuildSkeletonTree(skeleton, true, true);
                AnimationKeyStateManager.scheduleAutoKey(true);
                UndoManager.commitGroup();
            }
        });
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selectedNodes) {
        ItemTreeNode node = selectedNodes.first();
        ItemTreeNode parent = (ItemTreeNode)node.getParent();
        this.skeletonModel = (SkeletonModel)parent.getValue();
        boolean disabled = !EditorGlobals.editor.animateMode;
        this.resetButton.setDisabled(disabled);
    }
}

