package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class ItemTreeKeyButton extends Actor {
    private final TreePanel treePanel;
    public boolean isRowHovered;
    public boolean isRowSelected;
    public boolean isKeyDisabled;
    ClickListener clickListener;
    public int keyState = AnimationKeyStateManager.STATE_UNCHANGED;

    public ItemTreeKeyButton(TreePanel panel, ItemTreeNode node) {
        this.treePanel = panel;
        this.setX(22.0f);
        this.setSize(23.0f, EditorGlobals.lineHeight);
        this.clickListener = new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (isKeyDisabled) {
                    return;
                }
                if (keyState == AnimationKeyStateManager.STATE_NONE) {
                    return;
                }
                Array<ItemTreeNode> nodes = !panel.uiSelection.contains(node) ? Array.with(node) : panel.uiSelection.toArray();
                UndoManager.beginGroup();
                AnimationKeyStateManager.keyChangedNodes(nodes);
                EditorGlobals.ui.updateToolbar();
            }
        };
        this.addListener(this.clickListener);
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        if (this.isRowSelected) {
            EditorGlobals.selectionHistory.getStyle().selection.draw(batch, this.getX() + 1.0f, this.getY(), 21.0f, this.getHeight());
        } else if (this.isRowHovered) {
            EditorGlobals.selectionHistory.getStyle().over.draw(batch, this.getX() + 1.0f, this.getY(), 21.0f, this.getHeight());
        }
        if (!this.isKeyDisabled && EditorGlobals.editor.animateMode && this.keyState != AnimationKeyStateManager.STATE_NONE) {
            boolean isHovered = !this.clickListener.isVisualPressed() && this.clickListener.isOver();
            Drawable keyDrawable;
            if (this.keyState == AnimationKeyStateManager.STATE_UNCHANGED) {
                keyDrawable = isHovered ? this.treePanel.greenKeyHoverDrawable : this.treePanel.greenKeyDrawable;
            } else if (this.keyState == AnimationKeyStateManager.STATE_MODIFIED) {
                keyDrawable = isHovered ? this.treePanel.orangeKeyHoverDrawable : this.treePanel.orangeKeyDrawable;
            } else {
                keyDrawable = isHovered ? this.treePanel.redKeyHoverDrawable : this.treePanel.redKeyDrawable;
            }
            keyDrawable.draw(batch, this.getX() - 2.0f, this.getY() + Math.round(this.getHeight() / 2.0f - 8.0f), 25.0f, 16.0f);
        }
    }
}

