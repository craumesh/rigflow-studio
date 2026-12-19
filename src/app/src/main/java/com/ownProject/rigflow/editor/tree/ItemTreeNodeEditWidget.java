package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Disableable;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class ItemTreeNodeEditWidget extends Actor implements Disableable {
    private final TreePanel treePanel;
    private final ItemTreeNode itemTreeNode;
    public boolean isItemVisible;
    public boolean isRowHovered;
    public boolean isRowSelected;
    public boolean isToggleDisabled;
    ClickListener clickListener;

    public ItemTreeNodeEditWidget(TreePanel treePanel, ItemTreeNode itemTreeNode, boolean visible) {
        this.treePanel = treePanel;
        this.itemTreeNode = itemTreeNode;
        this.isItemVisible = visible;
        this.setSize(23.0f, EditorGlobals.lineHeight);
        this.clickListener = new ClickListener(-1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (isToggleDisabled) {
                    return;
                }
                if (this.getPressedButton() == Input.Buttons.RIGHT) {
                    UndoManager.setBatching(true);
                }
                UndoManager.beginGroup();
                setItemVisible(!isItemVisible, true);
                if (this.getPressedButton() == Input.Buttons.RIGHT) {
                    this.applyVisibilityToChildren(itemTreeNode.getChildren());
                    treePanel.rebuildAllTrees(true);
                    EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
                    EditorGlobals.ui.dopesheet.updateFrameFields();
                    EditorGlobals.editor.cancelMode();
                    treePanel.refreshTree();
                    UndoManager.setBatching(false);
                }
            }

            private void applyVisibilityToChildren(Array<ItemTreeNode> children) {
                int childCount = children.size;
                for (int j = 0; j < childCount; ++j) {
                    ItemTreeNode childNode = children.get(j);
                    Object value = childNode.getValue();
                    if (value instanceof BoneModel || value instanceof SlotModel) {
                        childNode.visibilityWidget.setItemVisible(isItemVisible, false);
                        EditorGlobals.ui.toggleVisibility(childNode.getValue(), childNode, false);
                    }
                    this.applyVisibilityToChildren(childNode.getChildren());
                }
            }
        };
        this.addListener(this.clickListener);
    }

    public void setItemVisible(boolean visible, boolean applyToModel) {
        if (this.isItemVisible == visible) {
            return;
        }
        this.isItemVisible = visible;
        Object value = this.itemTreeNode.getValue();
        this.treePanel.activePropertyItem = value;
        if (!(value instanceof IkConstraintModel || value instanceof TransformConstraintModel || value instanceof PathConstraintModel)) {
            ((ItemTreeNodeLabel)this.itemTreeNode.getActor()).getColor().set(visible ? Color.WHITE : TreePanel.dimmedTextColor);
        }
        if (applyToModel) {
            UndoManager.beginGroup();
            if (this.treePanel.uiSelection.contains(this.itemTreeNode)) {
                EditorGlobals.ui.toggleSelectedVisibility();
            } else {
                EditorGlobals.ui.toggleVisibility(this.itemTreeNode.getValue(), this.itemTreeNode, true);
                EditorGlobals.editor.cancelMode();
                this.treePanel.refreshTree();
            }
        }
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        if (this.isRowSelected) {
            EditorGlobals.selectionHistory.getStyle().selection.draw(batch, this.getX() + 1.0f, this.getY(), 21.0f, this.getHeight());
        } else if (this.isRowHovered) {
            EditorGlobals.selectionHistory.getStyle().over.draw(batch, this.getX() + 1.0f, this.getY(), 21.0f, this.getHeight());
        }
        if (this.isToggleDisabled) return;
        Drawable drawable = EditorGlobals.ui.dotUpDrawable;
        if (this.isItemVisible || this.clickListener.isPressed()) {
            drawable = this.clickListener.isOver() ? EditorGlobals.ui.dotOverDrawable : EditorGlobals.ui.dotCheckedDrawable;
        }
        drawable.draw(batch, this.getX() - 2.0f, this.getY() + Math.round(this.getHeight() / 2.0f - 8.0f), 25.0f, 16.0f);
    }

    private boolean disabled;

    @Override
    public boolean isDisabled() {
        return this.disabled;
    }

    @Override
    public void setDisabled(boolean disabled) {
        this.disabled = disabled;
    }
}
