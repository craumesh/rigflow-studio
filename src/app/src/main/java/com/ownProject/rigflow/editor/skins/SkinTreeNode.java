package com.ownProject.rigflow.editor.skins;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.tree.SelectableModelTreeNode;

public final class SkinTreeNode extends SelectableModelTreeNode {
    final Label label;
    final SkinPinButton pinButton;
    final SkinPanel skinPanel;

    public SkinTreeNode(SkinPanel panel, SkinModel skinModel) {
        super(skinModel);
        this.skinPanel = panel;
        this.label = (Label)this.getActor();
        this.label.setEllipsis(true);
        this.pinButton = new SkinPinButton(this, skinModel);
        RowGroup rowGroup = new RowGroup(this);
        rowGroup.addActor(this.pinButton);
        rowGroup.addActor(this.label);
        this.setActor(rowGroup);
        rowGroup.setHeight(EditorGlobals.lineHeight);
        this.label.setHeight(EditorGlobals.lineHeight);
        this.pinButton.setSize(EditorGlobals.iconButtonWidth, EditorGlobals.lineHeight);
    }

    static final class RowGroup extends Group {
        private SkinTreeNode treeNode;

        RowGroup(SkinTreeNode node) {
            this.treeNode = node;
        }

        @Override
        public void draw(Batch batch, float parentAlpha) {
            float buttonX = this.getParent().getWidth() - this.getX() - this.treeNode.pinButton.getWidth();
            this.treeNode.pinButton.setX(buttonX);
            this.treeNode.label.setWidth(buttonX);
            super.draw(batch, parentAlpha);
        }
    }
}
