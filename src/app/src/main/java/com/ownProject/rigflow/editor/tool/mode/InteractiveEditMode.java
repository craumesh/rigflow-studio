package com.ownProject.rigflow.editor.tool.mode;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectSet;
import com.ownProject.rigflow.editor.action.DeferredAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.images.ImageFileItem;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.EditorModelBase;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.tool.SelectionManager;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.ItemTreeNodeLabel;
import com.ownProject.rigflow.editor.tree.SelectionHistory;
import com.ownProject.rigflow.editor.undo.UndoManager;

public abstract class InteractiveEditMode extends SelectionManager implements CancelableMode {
    private SelectionManager previousMode;
    private boolean isFinished;
    public boolean shouldRestoreSelection = true;
    private int undoRecordId;
    private final Array<ItemTreeNode> selectedNodes;
    private DeferredAction cancelOnUndoAction = new DeferredAction(false) {
        @Override
        public void execute() {
            cancel();
        }
    };

    public InteractiveEditMode() {
        EditorGlobals.editor.cancelMode();
        this.previousMode = EditorGlobals.editor.selectionMgr;
        ((ObjectSet)this.selected).addAll(EditorGlobals.editor.selectionMgr.selected);
        this.selectionBox = this.poseSelectionBox;
        this.selectionBox.cursor = EditorGlobals.editor.pickCursor;
        this.poseSelectionBox.isBoxSelectEnabled = false;
        this.selectedNodes = EditorGlobals.tree.uiSelection.items().iterator().toArray();
    }

    @Override
    public void activate() {
        super.activate();
        UndoManager.beginGroup();
        this.undoRecordId = UndoManager.getLatestRecordId();
        UndoManager.record(this.cancelOnUndoAction);
        SelectionHistory selectionHistory = EditorGlobals.selectionHistory;
        this.dimInvalidNodes(selectionHistory.getRootNodes());
    }

    public final void dimInvalidNodes(Array<ItemTreeNode> nodes) {
        for (ItemTreeNode itemTreeNode : nodes) {
            Object value = itemTreeNode.getValue();
            if (!this.isValidTarget(value)) {
                ((ItemTreeNodeLabel)itemTreeNode.getActor()).getColor().a = 0.5f;
            }
            this.dimInvalidNodes(itemTreeNode.getChildren());
        }
    }

    @Override
    public boolean tap(float x, float y, int count, int button) {
        if (EditorGlobals.isRightButton(button)) {
            EditorGlobals.editor.cancelMode();
            return true;
        }
        if (this.selectionBox.hoveredTarget != null) {
            this.selectTarget(this.selectionBox.hoveredTarget);
            return true;
        }
        return false;
    }

    @Override
    public final void cancel() {
        if (this.isFinished) {
            return;
        }
        this.onCancel();
        this.finish();
    }

    public final void selectTarget(Object target) {
        if (this.isFinished) {
            return;
        }
        if (this.applyTarget(target)) {
            this.finish();
        }
    }

    private void finish() {
        if (this.isFinished) {
            return;
        }
        UndoManager.combineSince(this.undoRecordId);
        UndoManager.unrecord(this.cancelOnUndoAction);
        UndoManager.setUnlimitedHistory(true);
        this.isFinished = true;
        this.onFinish();
        EditorGlobals.editor.setMode(this.previousMode);
        EditorGlobals.tree.treeHierarchyHelper.restoreNodeColors();
        if (this.shouldRestoreSelection) {
            EditorGlobals.tree.saveAndSyncSelection();
            for (ItemTreeNode selectedNode : this.selectedNodes) {
                EditorGlobals.tree.addSelectedItem(selectedNode.getValue());
            }
            if (EditorGlobals.selectionHistory.getSelectedNode() != null) {
                EditorGlobals.tree.syncSelectionState();
                EditorGlobals.tree.refreshTree();
            } else {
                EditorGlobals.tree.selectOnly(null);
            }
        }
    }

    public abstract boolean applyTarget(Object target);

    public void onCancel() {
    }

    public abstract void onFinish();

    public boolean isValidTarget(Object candidate) {
        return true;
    }

    @Override
    public final boolean keyDown(int keycode) {
        if (keycode == Keys.ESCAPE) {
            this.cancel();
            return true;
        }
        return false;
    }

    @Override
    public final void clearSelection() {
        super.clearSelection();
        this.cancel();
    }

    public static void chooseBoneParent(BoneModel bone, ImageTextButton setParentButton) {
        if (bone.parent == null) {
            setParentButton.setChecked(false);
            return;
        }
        Table table = EditorGlobals.ui.showToast(EditorGlobals.localize("Choose a new parent bone."));
        EditorGlobals.editor.setMode(new BoneSelectMode() {
            @Override
            public boolean isValidTarget(Object target) {
                if (!(target instanceof BoneModel)) {
                    return false;
                }
                BoneModel boneModel = (BoneModel)target;
                if (boneModel == bone) {
                    return false;
                }
                return boneModel != bone.parent;
            }

            @Override
            public boolean applyTarget(Object target) {
                UndoManager.beginGroup();
                BoneModel boneModel = (BoneModel)target;
                EditorGlobals.tree.treeHierarchyHelper.dropItem(null, bone, boneModel, false);
                EditorGlobals.tree.treeHierarchyHelper.finishDrop();
                return true;
            }

            @Override
            public void onFinish() {
                if (table != null) {
                    EditorGlobals.finishActions(table);
                }
                setParentButton.setChecked(false);
            }

            @Override
            public String getTitle() {
                return EditorGlobals.localize("Bone") + ": " + EditorGlobals.localize("Set Parent");
            }
        });
    }

    public static void chooseBonesParent(Array<BoneModel> bones, ImageTextButton setParentButton) {
        bones = new Array<>(bones);
        for (BoneModel bone : bones) {
            if (bone.parent != null) continue;
            setParentButton.setChecked(false);
            return;
        }
        Table table = EditorGlobals.ui.showToast(EditorGlobals.localize("Choose a new parent bone."));
        EditorGlobals.editor.setMode(new SetBonesParentMode(bones, table, setParentButton));
    }

    public static void chooseImagesParent(Array<ItemTreeNode> imageNodes, ImageTextButton setParentButton) {
        imageNodes = new Array<>(imageNodes);
        Table table = EditorGlobals.ui.showToast(EditorGlobals.localize("Choose a bone, slot, or skin placeholder."));
        Array<AttachmentModel> attachments = new Array<>();
        for (ItemTreeNode item : imageNodes) {
            attachments.add(((ImageFileItem)item.getValue()).createRootAttachmentModel());
        }
        SkeletonModel skeletonModel;
        if (imageNodes.isEmpty()) {
            skeletonModel = null;
        } else {
            ItemTreeNode firstNode = imageNodes.first();
            ImageFileItem value = (ImageFileItem)firstNode.getValue();
            skeletonModel = value.folderNode.skeletonModel;
        }
        SkeletonModel skeleton = skeletonModel;
        Array<ItemTreeNode> movedItems = new Array<>();
        EditorGlobals.editor.setMode(new SetImagesParentMode(skeleton, imageNodes, attachments, movedItems, table, setParentButton));
    }

    public static void chooseAttachmentsParent(Array<? extends AttachmentModel> attachments, ImageTextButton setParentButton, boolean requireSameSkeleton) {
        Array<EditorModelBase> movedAttachments = new Array<>(attachments);
        Table table = EditorGlobals.ui.showToast(EditorGlobals.localize("Choose a bone, slot, or skin placeholder."));
        Array<ItemTreeNode> attachmentNodes = new Array<>();
        for (Object attachment : movedAttachments) {
            attachmentNodes.add(EditorGlobals.selectionHistory.findNode((AttachmentModel)attachment));
        }
        Array<ItemTreeNode> movedItems = new Array<>();
        EditorGlobals.editor.setMode(new SetAttachmentsParentMode(requireSameSkeleton, movedAttachments, attachmentNodes, movedItems, table, setParentButton));
    }

    public static void chooseSlotParent(SlotModel slotModel, ImageTextButton setParentButton) {
        Table table = EditorGlobals.ui.showToast(EditorGlobals.localize("Choose a new bone for the slot."));
        EditorGlobals.editor.setMode(new BoneSelectMode() {
            @Override
            public boolean isValidTarget(Object target) {
                if (!(target instanceof BoneModel)) {
                    return false;
                }
                return slotModel.bone != target;
            }

            @Override
            public boolean applyTarget(Object target) {
                UndoManager.beginGroup();
                BoneModel boneModel = (BoneModel)target;
                ItemTreeNode previousNode = EditorGlobals.selectionHistory.findNode(slotModel);
                EditorGlobals.tree.treeHierarchyHelper.dropItem(null, slotModel, boneModel, false);
                EditorGlobals.tree.treeHierarchyHelper.finishDrop();
                EditorGlobals.ui.updateToolbar();
                ItemTreeNode itemTreeNode = EditorGlobals.selectionHistory.findNode(slotModel);
                if (itemTreeNode != null) {
                    itemTreeNode.expandTo();
                    if (previousNode != null) {
                        itemTreeNode.setExpanded(previousNode.isExpanded());
                    }
                }
                return true;
            }

            @Override
            public void onFinish() {
                if (table != null) {
                    EditorGlobals.finishActions(table);
                }
                setParentButton.setChecked(false);
            }

            @Override
            public String getTitle() {
                return EditorGlobals.localize("Slot") + ": " + EditorGlobals.localize("Set Parent");
            }
        });
    }

    public static void chooseSlotsParent(Array<SlotModel> slots, ImageTextButton setParentButton) {
        slots = new Array<>(slots);
        Table table = EditorGlobals.ui.showToast(EditorGlobals.localize("Choose a new bone for the slots."));
        EditorGlobals.editor.setMode(new SetSlotsParentMode(slots, table, setParentButton));
    }
}