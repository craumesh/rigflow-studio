package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Tree;
import com.badlogic.gdx.scenes.scene2d.ui.Tree.Node;
import com.badlogic.gdx.scenes.scene2d.ui.Tree.TreeStyle;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.Selection;
import com.badlogic.gdx.scenes.scene2d.utils.UIUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.CharArray;
import com.badlogic.gdx.utils.OrderedSet;
import com.badlogic.gdx.utils.Queue;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.EditorSlot;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.model.TreeFolderNodeModel;
import com.ownProject.rigflow.editor.model.UndoableModel;
import com.ownProject.rigflow.editor.runtime.Slot;
import com.ownProject.rigflow.editor.tool.mode.InteractiveEditMode;

public final class SelectionHistory extends Tree {
    public final Selection<ItemTreeNode> treeSelection;
    private ItemTreeNode hoveredNode;
    private final Array<CharArray> labelPath = new Array<>();
    public final Queue<Array<ItemTreeNode>> history = new Queue<>();
    public final Array<Array<ItemTreeNode>> forwardHistory = new Array<>();

    public SelectionHistory() {
        super(EditorGlobals.skin, "tree");
        this.treeSelection = this.getSelection();
        this.setPadding(6.0f, 4.0f);
        this.setIconSpacing(5.0f, 5.0f);
        this.setIndentSpacing(EditorGlobals.advancedPrefs.treeIndent);
        this.setYSpacing(0.0f);
        this.treeSelection.setProgrammaticChangeEvents(false);
        this.addCaptureListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                EditorGlobals.editor.viewportFocused = false;
                EditorGlobals.editor.dopesheetFocused = false;
                EditorGlobals.editor.treeFocused = true;
                if (EditorGlobals.editor.selectionMgr instanceof InteractiveEditMode && button == Input.Buttons.LEFT) {
                    InteractiveEditMode interactiveEditMode = (InteractiveEditMode)EditorGlobals.editor.selectionMgr;
                    ItemTreeNode itemTreeNode = (ItemTreeNode)getNodeAt(y);
                    if (itemTreeNode == null) {
                        return false;
                    }
                    if (itemTreeNode.hasChildren()) {
                        if (x < ((ItemTreeNodeLabel)itemTreeNode.getActor()).getX() - 18.0f) {
                            return false;
                        }
                    }
                    Object value = itemTreeNode.getValue();
                    if (interactiveEditMode.isValidTarget(value)) {
                        interactiveEditMode.selectTarget(value);
                    }
                    inputEvent.stop();
                    return true;
                }
                return false;
            }
        });
        this.addListener(new TreeSelectionChangeListener(this));
        this.addListener(new ClickListener(1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                ItemTreeNode node = (ItemTreeNode)getNodeAt(y);
                if (node != null) {
                    if (node.isExpanded()) {
                        node.collapseAll();
                    } else {
                        node.expandAll();
                    }
                }
            }
        });
        this.addListener(new ClickListener(0) {
            private Object lastClickedObject;

            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                ItemTreeNode node = (ItemTreeNode)getNodeAt(y);
                if (node == null || node.hasChildren() && x < ((ItemTreeNodeLabel)node.getActor()).getX() - 5.0f - node.getIcon().getMinWidth()) {
                    this.lastClickedObject = null;
                    return;
                }
                if (this.getTapCount() != 2 || EditorGlobals.isCtrlDown() || EditorGlobals.isShiftDown() || !EditorGlobals.advancedPrefs.doubleClick) {
                    this.lastClickedObject = node.getValue();
                    return;
                }
                treeSelection.set(node);
                EditorGlobals.tree.syncSelectionState();
                if (this.lastClickedObject == node.getValue()) {
                    EditorGlobals.ui.startRename(EditorGlobals.findParentSkeleton(node), node.getValue());
                }
                this.lastClickedObject = null;
            }
        });
        EditorGlobals.selectionHistory = this;
    }

    public ItemTreeNode findMatchingNode(ItemTreeNode sourceNode) {
        UndoableModel model = (UndoableModel)sourceNode.getValue();
        ItemTreeNode match = (ItemTreeNode)sourceNode.getParent();
        while (match != null) {
            ItemTreeNodeLabel actor = (ItemTreeNodeLabel)match.getActor();
            this.labelPath.add(actor.getText());
            match = (ItemTreeNode)match.getParent();
        }
        match = null;
        Array<ItemTreeNode> children = this.getRootNodes();
        for (int j = this.labelPath.size - 1; j >= 0; --j) {
            Object label = this.labelPath.get(j); // compared with equals(Object), not the CharArray overload
            Object[] childItems = children.items;
            int childCount = children.size;
            for (int k = 0; k < childCount; ++k) {
                ItemTreeNode child = (ItemTreeNode)childItems[k];
                ItemTreeNodeLabel actor = (ItemTreeNodeLabel)child.getActor();
                if (actor.getText().equals(label)) {
                    match = child;
                    children = match.getChildren();
                    break;
                }
            }
        }
        this.labelPath.clear();
        if (match != null) {
            ItemTreeNode found = match.findNode(model);
            if (found != null) {
                return found;
            }
        }
        ItemTreeNode modelNode = model.getItemTreeNode(true);
        if (modelNode != null) {
            return modelNode;
        }
        SkeletonModel skeleton = EditorGlobals.findParentSkeleton(sourceNode);
        if (skeleton != null) {
            ItemTreeNode skeletonNode = this.findNode(skeleton);
            if (skeletonNode != null) {
                return skeletonNode.findNode(model);
            }
        }
        return (ItemTreeNode)super.findNode(model);
    }

    public ItemTreeNode findNode(Object item) {
        if (!(item instanceof UndoableModel)) {
            return null;
        }
        ItemTreeNode node = ((UndoableModel)item).getItemTreeNode(true);
        if (node != null) {
            return node;
        }
        return (ItemTreeNode)super.findNode(item);
    }

    public static void expandNodes(Array<ItemTreeNode> nodes, int depth) {
        int childDepth = depth + 1;
        int count = nodes.size;
        for (int j = 0; j < count; ++j) {
            ItemTreeNode node = nodes.get(j);
            if (node.getValue() instanceof SkinModel) {
                ItemTreeNode parent = (ItemTreeNode)node.getParent();
                Object parentValue = parent.getValue();
                if (childDepth > 1 && parentValue instanceof TreeFolderModel || parentValue instanceof TreeFolderNodeModel) continue;
            }
            node.setExpanded(true);
            Array<ItemTreeNode> children = node.getChildren();
            if (children.size <= 0) continue;
            SelectionHistory.expandNodes(children, childDepth);
        }
    }

    @Override
    public float getPrefHeight() {
        return super.getPrefHeight() + (EditorGlobals.editor.project != null ? (EditorGlobals.editor.project.skeletons.size - 1) * 8.0f : 0.0f);
    }

    private float getCursorLocalX() {
        return this.screenToLocalCoordinates(EditorGlobals.tempVec2A.set(Gdx.input.getX(), 0.0f)).x;
    }

    public void updateNodeWidgets() {
        this.getCursorLocalX();
        Array<ItemTreeNode> rootNodes = this.getRootNodes();
        for (ItemTreeNode rootNode : rootNodes) {
            rootNode.updateWidgets();
        }
    }

    public void restoreSelection(Array<ItemTreeNode> nodes) {
        this.treeSelection.clear();
        for (ItemTreeNode node : nodes) {
            ItemTreeNode itemTreeNode = this.findNode(node.getValue());
            if (itemTreeNode == null) continue;
            this.treeSelection.add(itemTreeNode);
            itemTreeNode.expandTo();
        }
        EditorGlobals.tree.syncSelectionState();
        EditorGlobals.tree.scrollToSelection(false);
        EditorGlobals.tree.refreshTree();
    }

    @Override
    public void drawChildren(Batch batch, float parentAlpha) {
        OrderedSet<ItemTreeNode> orderedSet = this.treeSelection.items();
        Array<ItemTreeNode> array = orderedSet.orderedItems();
        if (array.notEmpty()) {
            Array<ItemTreeNode> lastSelection = this.history.size == 0 ? EditorGlobals.emptyArray : this.history.last();
            int lastSize = lastSelection.size;
            int changeType;
            if (lastSize > array.size || lastSize == 0) {
                changeType = 2;
            } else {
                changeType = lastSize == array.size ? 0 : 1;
                for (int j = 0; j < lastSize; ++j) {
                    ItemTreeNode previousNode = lastSelection.get(j);
                    ItemTreeNode currentNode = array.get(j);
                    if (previousNode.getValue() != currentNode.getValue()) {
                        changeType = 2;
                        break;
                    }
                }
            }
            switch (changeType) {
                case 0:
                    break;
                case 1:
                    this.history.removeLast();
                case 2:
                    this.history.addLast(new Array<>(array));
                    if (this.history.size > 40) {
                        this.history.removeFirst();
                    }
                    this.forwardHistory.clear();
            }
        }
        this.hoveredNode = (ItemTreeNode)this.getNodeAt(this.screenToLocalCoordinates(EditorGlobals.tempVec2A.set(0.0f, Gdx.input.getY())).y);
        Drawable whiteDrawable = EditorGlobals.skin.getDrawable("white");
        int skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (int index = 0; index < skeletonCount; ++index) {
            SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(index);
            ItemTreeNode skeletonNode = skeletonModel.drawOrderNode.getItemTreeNode(true);
            if (skeletonNode == null) {
                skeletonNode = skeletonModel.slotsNode.getItemTreeNode(true);
            }
            if (skeletonNode == null || !skeletonNode.isExpanded()) continue;
            Array<Slot> drawOrder = skeletonModel.runtimeSkeleton.drawOrder;
            boolean inClipping = false;
            ItemTreeNode clipStartNode = null;
            ItemTreeNode lastNode = null;
            ClippingAttachmentModel clipping = null;
            SlotModel clipEndSlot = null;
            int slotCount = drawOrder.size;
            for (int j = 0; j < slotCount; ++j) {
                SlotModel slot = ((EditorSlot)drawOrder.get(j)).slotModel;
                ItemTreeNode slotNode = slot.drawOrderPart.getItemTreeNode(true);
                if (slotNode == null) {
                    slotNode = slot.getItemTreeNode(true);
                }
                if (inClipping && clipStartNode == null) {
                    clipStartNode = slotNode;
                }
                AttachmentModel currentAttachment = slot.getCurrentAttachment();
                if (currentAttachment instanceof ClippingAttachmentModel && !inClipping) {
                    inClipping = true;
                    clipStartNode = slotNode;
                    clipping = (ClippingAttachmentModel)currentAttachment;
                    clipEndSlot = ((ClippingAttachmentModel)currentAttachment).endSlot;
                } else if (inClipping && clipEndSlot == slot) {
                    ItemTreeNode endNode = slotNode != null ? slotNode : lastNode;
                    if (clipStartNode != null && endNode != null) {
                        Actor actor = clipStartNode.getActor();
                        Actor endNodeActor = endNode.getActor();
                        Color color = EditorGlobals.tempColor(clipping.color);
                        color.a = 0.125f;
                        batch.setColor(color);
                        whiteDrawable.draw(batch, 0.0f, actor.getY() - 2.0f, this.getWidth(), endNodeActor.getY() - actor.getY() + endNodeActor.getHeight() + 4.0f);
                    }
                    inClipping = false;
                }
                if (slotNode == null) continue;
                lastNode = slotNode;
            }
            if (!inClipping || clipStartNode == null) continue;
            Actor startActor = clipStartNode.getActor();
            Actor endActor = lastNode.getActor();
            Color color = EditorGlobals.tempColor(clipping.color);
            color.a = 0.125f;
            batch.setColor(color);
            whiteDrawable.draw(batch, 0.0f, startActor.getY() - 2.0f, this.getWidth(), endActor.getY() - startActor.getY() + endActor.getHeight() + 4.0f);
        }
        batch.setColor(Color.WHITE);
        super.drawChildren(batch, parentAlpha);
    }

    @Override
    public Drawable getExpandIcon(Node node, float iconWidth) {
        ItemTreeNode itemNode = (ItemTreeNode)node;
        boolean isOver = false;
        if (!(itemNode != this.hoveredNode || EditorGlobals.tree.treeHierarchyHelper.isDragging || UIUtils.ctrl() || UIUtils.shift())) {
            float cursorX = this.getCursorLocalX();
            if (cursorX >= 0.0f && cursorX < iconWidth) {
                isOver = true;
            }
        }
        TreeStyle style = this.getStyle();
        Drawable drawable;
        if (isOver) {
            drawable = itemNode.isExpanded() ? style.minusOver : style.plusOver;
        } else {
            drawable = itemNode.isExpanded() ? style.minus : style.plus;
        }
        return drawable;
    }
}

