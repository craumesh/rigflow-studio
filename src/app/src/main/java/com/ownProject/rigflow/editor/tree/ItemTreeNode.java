package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.ui.Tree;
import com.badlogic.gdx.scenes.scene2d.ui.Tree.Node;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.OrderableModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.UndoableModel;
import com.ownProject.rigflow.editor.properties.constraint.ConstraintTypeFilterButton;
import com.ownProject.rigflow.editor.tool.mode.InteractiveEditMode;
import java.util.regex.Pattern;

public class ItemTreeNode extends Node {
    public final TreePanel treePanel;
    public final ItemTreeNodeEditWidget visibilityWidget;
    public final ItemTreeKeyButton keyButton;
    Array<ConstraintTypeFilterButton> filterButtons;
    public boolean isHighlighted;
    public boolean isSearchMatch;
    public boolean hasReorderableChildren;
    private Array<ItemTreeNode> unfilteredChildren = new Array<>(0);

    public ItemTreeNode(TreePanel panel, String iconName, UndoableModel undoableModel, Boolean visible, boolean keyable, String name) {
        this(panel, EditorGlobals.skin.getDrawable(iconName), undoableModel, visible, keyable, name);
    }

    public ItemTreeNode(TreePanel panel, Drawable icon, UndoableModel undoableModel, Boolean visible, boolean keyable, String name) {
        super(new ItemTreeNodeLabel(name, undoableModel, panel));
        if (undoableModel == null) {
            throw new IllegalArgumentException("object cannot be null.");
        }
        this.treePanel = panel;
        this.isHighlighted = panel.hoverHighlightedModels.contains(undoableModel) || panel.selectionHighlightedModels.contains(undoableModel);
        ((ItemTreeNodeLabel)this.getActor()).itemTreeNode = this;
        undoableModel.setItemTreeNode(this);
        boolean isDimmed = false;
        if (undoableModel instanceof ConstraintModel) {
            isDimmed = !((ConstraintModel)undoableModel).active;
        } else if (undoableModel instanceof BoneModel) {
            isDimmed = !((BoneModel)undoableModel).active;
        }
        if (!isDimmed) {
            isDimmed = visible != null && !visible && !(undoableModel instanceof SkeletonModel) && !(undoableModel instanceof AnimationModel) && !(undoableModel instanceof SkinModel);
        }
        if (isDimmed) {
            ((ItemTreeNodeLabel)this.getActor()).getColor().set(TreePanel.dimmedTextColor);
        }
        this.setValue(undoableModel);
        this.visibilityWidget = new ItemTreeNodeEditWidget(panel, this, visible != null && visible);
        this.visibilityWidget.isToggleDisabled = visible == null;
        this.keyButton = new ItemTreeKeyButton(panel, this);
        this.keyButton.isKeyDisabled = !keyable;
        this.keyButton.keyState = AnimationKeyStateManager.STATE_NONE;
        this.setIcon(icon);
        this.setExpanded(undoableModel instanceof OrderableModel && ((OrderableModel)undoableModel).isExpanded());
    }

    @Override
    public final int addToTree(Tree tree, int actorIndex) {
        int added = super.addToTree(tree, actorIndex);
        if (!this.visibilityWidget.hasParent()) {
            this.treePanel.overlayTable.addActor(this.visibilityWidget);
            this.treePanel.overlayTable.addActor(this.keyButton);
        }
        if (this.filterButtons != null) {
            for (ConstraintTypeFilterButton filterButton : this.filterButtons) {
                tree.addActor(filterButton);
            }
        }
        ((ItemTreeNodeLabel)this.getActor()).getColor().a = 1.0f;
        if (EditorGlobals.editor.selectionMgr instanceof InteractiveEditMode) {
            InteractiveEditMode interactiveEditMode = (InteractiveEditMode)EditorGlobals.editor.selectionMgr;
            Array<ItemTreeNode> siblings;
            if (this.getParent() == null) {
                siblings = tree.getRootNodes();
            } else {
                ItemTreeNode parent = (ItemTreeNode)this.getParent();
                siblings = parent.getChildren();
            }
            interactiveEditMode.dimInvalidNodes(siblings);
        }
        return added;
    }

    @Override
    public final void removeFromTree(Tree tree, int actorIndex) {
        super.removeFromTree(tree, actorIndex);
        if (this.visibilityWidget.hasParent()) {
            int zIndex = this.visibilityWidget.getZIndex();
            this.treePanel.overlayTable.removeActorAt(zIndex, true);
            this.treePanel.overlayTable.removeActorAt(zIndex, true);
        }
        if (this.filterButtons != null) {
            for (ConstraintTypeFilterButton filterButton : this.filterButtons) {
                filterButton.remove();
            }
        }
    }

    public final ItemTreeNode findNode(UndoableModel undoableModel) {
        ItemTreeNode existingNode = undoableModel.getItemTreeNode(false);
        if (existingNode != null && existingNode.isDescendantOf(this)) {
            return existingNode;
        }
        return (ItemTreeNode)super.findNode(undoableModel);
    }

    @Override
    public final float getHeight() {
        UndoableModel model = (UndoableModel)this.getValue();
        float extraSpacing = model instanceof SkeletonModel && model != ((SkeletonModel)model).project.skeletons.peek() ? 8.0f : 0.0f;
        return super.getHeight() + extraSpacing;
    }

    public void beginFilter(boolean updateSelection) {
        this.saveChildren(updateSelection);
    }

    public final void saveChildren(boolean updateSelection) {
        Array<ItemTreeNode> children = this.getChildren();
        this.unfilteredChildren.clear();
        this.unfilteredChildren.addAll(children);
        Object[] childItems = children.items;
        int childCount = children.size;
        for (int j = 0; j < childCount; ++j) {
            ((ItemTreeNode)childItems[j]).beginFilter(updateSelection);
        }
    }

    public final boolean applyFilter(Pattern pattern, boolean updateSelection, Array<ItemTreeNode> matches) {
        if (this.unfilteredChildren.notEmpty()) {
            Array<ItemTreeNode> children = this.getChildren();
            children.clear();
            children.addAll(this.unfilteredChildren);
            Object[] childItems = children.items;
            for (int j = children.size - 1; j >= 0; --j) {
                ((ItemTreeNode)childItems[j]).applyFilter(pattern, updateSelection, matches);
            }
        }
        if (pattern == null) {
            return true;
        }
        ItemTreeNodeLabel label = (ItemTreeNodeLabel)this.getActor();
        if (!pattern.matcher(label.getText()).find()) {
            if (updateSelection) {
                if (this.hasChildren()) {
                    return true;
                }
                this.remove();
                EditorGlobals.selectionHistory.getSelection().remove(this);
            }
            return false;
        }
        if (updateSelection) {
            this.expandTo();
        }
        matches.add(this);
        this.isSearchMatch = true;
        return true;
    }

    public void unlinkModels() {
        ((UndoableModel)this.getValue()).setItemTreeNode(null);
        Object[] childItems = this.getChildren().items;
        int childCount = this.getChildren().size;
        for (int j = 0; j < childCount; ++j) {
            ((ItemTreeNode)childItems[j]).unlinkModels();
        }
    }

    public final void addFilterButton(ConstraintTypeFilterButton filterButton) {
        if (this.filterButtons == null) {
            this.filterButtons = new Array<>();
        }
        filterButton.ownerModel = (UndoableModel)this.getValue();
        this.filterButtons.add(filterButton);
    }

    public void updateWidgets() {
        if (!(this.treePanel.treeHierarchyHelper.isDragging || this.treePanel.searchField.getText().isEmpty() || this.isSearchMatch)) {
            if (((ItemTreeNodeLabel)this.getActor()).getColor().a == 1.0f) {
                ((ItemTreeNodeLabel)this.getActor()).getColor().a = 0.51f;
            }
        }
        this.visibilityWidget.isRowSelected = this.keyButton.isRowSelected = this.treePanel.uiSelection.contains(this);
        this.keyButton.isRowHovered = EditorGlobals.selectionHistory.getOverNode() == this;
        this.visibilityWidget.isRowHovered = this.keyButton.isRowHovered;
        float scrollOffsetY = -((int)(this.treePanel.treeScrollPane.getMaxY() - this.treePanel.treeScrollPane.getVisualScrollY()));
        this.visibilityWidget.setY((int)(((ItemTreeNodeLabel)this.getActor()).getY() - EditorGlobals.selectionHistory.getYSpacing() / 2.0f + scrollOffsetY + this.treePanel.treeCell.getPadBottom()));
        this.keyButton.setY(this.visibilityWidget.getY());
        ((ItemTreeNodeLabel)this.getActor()).layoutFilterButtons();
        if (this.isExpanded()) {
            Object[] childItems = this.getChildren().items;
            int childCount = this.getChildren().size;
            for (int j = 0; j < childCount; ++j) {
                ((ItemTreeNode)childItems[j]).updateWidgets();
            }
        }
    }

    @Override
    public final void setExpanded(boolean expanded) {
        super.setExpanded(expanded);
        UndoableModel orderableModel = (UndoableModel)this.getValue();
        if (orderableModel instanceof OrderableModel) {
            ((OrderableModel)orderableModel).setExpanded(expanded);
        }
    }

    @Override
    public final void expandAll() {
        this.setExpanded(true);
        Array<ItemTreeNode> children = this.getChildren();
        if (children.size > 0) {
            SelectionHistory.expandNodes(children, 0);
        }
    }
}

