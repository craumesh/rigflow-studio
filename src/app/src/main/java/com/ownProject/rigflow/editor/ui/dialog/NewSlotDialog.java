package com.ownProject.rigflow.editor.ui.dialog;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.properties.constraint.NewPathConstraintTargetMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class NewSlotDialog extends NameInputDialog {
    private SlotModel slotModel;
    private NewPathConstraintTargetMode newPathConstraintMode;

    public NewSlotDialog(NewPathConstraintTargetMode pathConstraintHelper, String title, String message, NamedItem namedItem, SlotModel slot) {
        super(title, message, namedItem);
        this.newPathConstraintMode = pathConstraintHelper;
        this.slotModel = slot;
        this.shouldBeginUndo = false;
        this.textField.setText(this.slotModel.name);
        this.textField.selectAll();
    }

    @Override
    public void onResult(Object result) {
        EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.cancelNewConstraint();
        if (!((Boolean)result)) {
            return;
        }
        String name = this.textField.getText().trim();
        if (!this.validateNameNotEmpty(this, name)) {
            return;
        }
        if (!NewSlotDialog.validateUniqueNameIn(this, name, null, this.newPathConstraintMode.skeletonModel.pathConstraints, EditorGlobals.localize("A path constraint with this name already exists.\nPlease enter a unique path constraint name."))) {
            return;
        }
        super.onResult(result);
    }

    @Override
    public void applyName(String name) {
        UndoManager.record(this.newPathConstraintMode.skeletonModel.pathConstraints);
        PathConstraintModel pathModel = new PathConstraintModel();
        pathModel.skeleton = this.newPathConstraintMode.skeletonModel;
        pathModel.name = name;
        pathModel.bones = this.newPathConstraintMode.bones;
        pathModel.targetSlot = this.slotModel;
        this.newPathConstraintMode.skeletonModel.pathConstraints.add(pathModel);
        this.newPathConstraintMode.skeletonModel.insertConstraint(pathModel);
        this.newPathConstraintMode.skeletonModel.updateWorldTransform();
        SkeletonModel skel = this.newPathConstraintMode.skeletonModel;
        EditorGlobals.tree.rebuildSkeletonTree(skel, true, true);
        ItemTreeNode node = EditorGlobals.selectionHistory.findNode(pathModel);
        if (node != null) {
            node.expandTo();
            ItemTreeNode value = node;
            EditorGlobals.tree.selectNode(value, true);
        }
        EditorGlobals.ui.updateToolbar();
    }
}

