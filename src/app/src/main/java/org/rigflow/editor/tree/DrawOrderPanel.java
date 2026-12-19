package org.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.AnimationKeyStateManager;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.properties.TreePropertyContainer;
import org.rigflow.editor.ui.tooltip.EditorTooltip;
import org.rigflow.editor.undo.UndoManager;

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

