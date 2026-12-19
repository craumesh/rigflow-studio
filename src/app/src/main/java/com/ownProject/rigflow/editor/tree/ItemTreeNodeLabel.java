package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.UndoableModel;
import com.ownProject.rigflow.editor.properties.constraint.ConstraintTypeFilterButton;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;

public final class ItemTreeNodeLabel extends Label {
    private TreePanel treePanel;
    ItemTreeNode itemTreeNode;

    public ItemTreeNodeLabel(String labelText, UndoableModel undoableModel, TreePanel panel) {
        super("", EditorGlobals.skin);
        String displayText = labelText;
        this.treePanel = panel;
        if (undoableModel instanceof AttachmentModel && !(undoableModel instanceof SkinPlaceholderModel)) {
            SkeletonModel skeletonModel = null;
            if (EditorGlobals.prefs.treeHideSkeletonNames || EditorGlobals.prefs.treeHideSkinNames) {
                if (EditorGlobals.prefs.treeHideSkeletonNames) {
                    skeletonModel = EditorGlobals.getActiveSkeleton(undoableModel);
                    if (skeletonModel != null) {
                        displayText = displayText.replace(skeletonModel.name + "/", "[#c0c0c0]...[]");
                    }
                }
                if (EditorGlobals.prefs.treeHideSkinNames) {
                    if (skeletonModel == null && !EditorGlobals.prefs.treeHideSkeletonNames) {
                        skeletonModel = EditorGlobals.getActiveSkeleton(undoableModel);
                    }
                    if (skeletonModel != null && skeletonModel.skin != null) {
                        displayText = displayText.replace(skeletonModel.skin.name + "/", "[#c0c0c0]...[]");
                        if (EditorGlobals.prefs.treeHideSkeletonNames) {
                            displayText = displayText.replace("[#c0c0c0]...[][#c0c0c0]...[]", "[#c0c0c0]...[]");
                        }
                    }
                }
                int previousLength;
                do {
                    previousLength = displayText.length();
                    displayText = displayText.replace("[#c0c0c0]...[]/", "[#c0c0c0]...[]");
                    displayText = displayText.replace("/[#c0c0c0]...[]", "[#c0c0c0]...[]");
                } while (displayText.length() != previousLength);
            }
        }
        this.setText(displayText);
        BitmapFont font = this.getStyle().font;
        font.getData().markupEnabled = true;
        this.setSize(this.getPrefWidth(), this.getPrefHeight());
        super.validate();
        font = this.getStyle().font;
        font.getData().markupEnabled = false;
    }

    @Override
    public void sizeChanged() {
    }

    @Override
    public void pack() {
    }

    public float getBasePrefWidth() {
        return super.getPrefWidth();
    }

    @Override
    public float getPrefWidth() {
        float width = super.getPrefWidth();
        if (this.itemTreeNode != null && this.itemTreeNode.filterButtons != null) {
            width += 3.0f + (EditorGlobals.lineHeight - 11.0f) * this.itemTreeNode.filterButtons.size;
        }
        return width;
    }

    @Override
    public float getPrefHeight() {
        return EditorGlobals.lineHeight;
    }

    public void layoutFilterButtons() {
        float width = super.getPrefWidth();
        if (this.itemTreeNode.filterButtons != null) {
            float buttonX = this.getX();
            float buttonY = this.getY();
            if (EditorGlobals.fontSize == 17) {
                buttonY -= 1.0f;
            }
            int buttonCount = this.itemTreeNode.filterButtons.size;
            float buttonSpacing = EditorGlobals.lineHeight - 3.0f;
            width += 3.0f;
            float requiredWidth = width + buttonSpacing * buttonCount;
            EditorScrollPane scrollPane = this.treePanel.treeScrollPane;
            float availableWidth = scrollPane.getScrollWidth() + Math.round(scrollPane.getScrollX()) - this.getX();
            if (availableWidth < requiredWidth) {
                buttonSpacing -= Math.min(8.0f, (requiredWidth - width - (availableWidth - width)) / (buttonCount - 1));
                width = width + EditorGlobals.lineHeight + EditorGlobals.round(buttonSpacing * (buttonCount - 1));
                buttonX -= 3.0f;
            } else {
                width = availableWidth;
            }
            buttonX += width - EditorGlobals.lineHeight;
            for (ConstraintTypeFilterButton filterButton : this.itemTreeNode.filterButtons) {
                filterButton.setPosition(Math.round(buttonX), buttonY);
                buttonX -= buttonSpacing;
            }
        }
        this.setWidth(width);
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        float labelY = this.getY();
        boolean isShifted = EditorGlobals.fontSize != 11;
        if (isShifted) {
            this.setY(labelY + 1.0f);
        }
        batch.setColor(1.0f, 1.0f, 1.0f, 1.0f);
        if (this.itemTreeNode.isHighlighted) {
            this.treePanel.bgTreeHighlightDrawable.draw(batch, this.getX() - 3.0f, labelY + 2.0f, super.getPrefWidth() + 7.0f, EditorGlobals.lineHeight - 4.0f);
        } else if (this.itemTreeNode.isSearchMatch) {
            this.treePanel.bgTreeSearchHighlightDrawable.draw(batch, this.getX() - 3.0f, labelY + 2.0f, super.getPrefWidth() + 7.0f, EditorGlobals.lineHeight - 4.0f);
        }
        ItemTreeNode parentNode = (ItemTreeNode)this.itemTreeNode.getParent();
        if (this.itemTreeNode == EditorGlobals.selectionHistory.getOverNode() && parentNode != null && parentNode.hasReorderableChildren) {
            float handleX = this.getX() - 36.0f;
            if (this.itemTreeNode.hasChildren()) {
                handleX -= 11.0f;
            }
            float handleY = labelY + 3.0f;
            if (EditorGlobals.fontSize == 17) {
                handleY += 3.0f;
            } else if (EditorGlobals.fontSize == 15) {
                handleY += 2.0f;
            }
            batch.draw(EditorGlobals.ui.treeDragRegion, handleX, handleY);
        }
        super.draw(batch, parentAlpha);
        UndoableModel model = (UndoableModel)this.itemTreeNode.getValue();
        boolean isActiveItem = model instanceof AnimationModel && ((AnimationModel)model).selected || model instanceof SkinModel && ((SkinModel)model).skeleton.skin == model;
        if (isActiveItem) {
            batch.setColor(EditorGlobals.tempColorWithAlpha(this.getColor(), 0.6f));
            batch.draw(EditorGlobals.whiteRegion, this.getX() - 1.0f, labelY + 3.0f, this.getGlyphLayout().width + 2.0f, 1.0f);
        }
        if (isShifted) {
            this.setY(labelY);
        }
    }
}

