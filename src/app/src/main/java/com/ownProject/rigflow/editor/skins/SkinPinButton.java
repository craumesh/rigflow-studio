package com.ownProject.rigflow.editor.skins;

import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Scaling;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class SkinPinButton extends ImageButton {
    final SkinTreeNode treeNode;

    public SkinPinButton(SkinTreeNode node, SkinModel skinModel) {
        super(node.skinPanel.imageButtonStyle);
        this.treeNode = node;
        this.setUserObject(skinModel);
        this.setChecked(skinModel.skeleton.pinnedSkins.contains(skinModel, true));
        this.getImage().setScaling(Scaling.none);
        this.addListener(new ClickListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                inputEvent.stop();
                return super.touchDown(inputEvent, x, y, pointer, button);
            }

            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                UndoManager.beginAndRecord(skinModel.skeleton.pinnedSkins);
                skinModel.skeleton.pinnedSkins.removeValue(skinModel, true);
                if (isChecked()) {
                    skinModel.skeleton.pinnedSkins.insert(0, skinModel);
                }
                EditorGlobals.ui.refreshAfterSkinChange(skinModel);
                EditorGlobals.ui.markSkinTreesDirty(skinModel.skeleton);
                SkinPinButton.this.treeNode.skinPanel.skinTree.invalidateHierarchy();
                SkinPinButton.this.treeNode.skinPanel.pinnedSkinTree.invalidateHierarchy();
                SkinPinButton.this.treeNode.skinPanel.skinModel = (SkinModel)SkinPinButton.this.treeNode.getValue();
            }
        });
    }

    @Override
    public boolean isOver() {
        if (!this.isChecked() && this.treeNode != null) {
            if (this.treeNode.skinPanel.skinTree.getOverNode() == this.treeNode) {
                return true;
            }
            if (this.getImage() != null && this.getImage().hasActions()) {
                return true;
            }
        }
        return super.isOver();
    }
}

