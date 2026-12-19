package org.rigflow.editor.properties.constraint;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.DrawOrderEntryModel;
import org.rigflow.editor.model.PathConstraintModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.tool.mode.SelectPathTargetMode;
import org.rigflow.editor.undo.UndoManager;

public final class ChangePathConstraintTargetMode extends SelectPathTargetMode {
    private final PathConstraintModel pathConstraintModel;

    public ChangePathConstraintTargetMode(PathConstraintModel pathConstraint) {
        this.pathConstraintModel = pathConstraint;
    }

    @Override
    public boolean isValidTarget(Object target) {
        SlotModel slotModel;
        if (target instanceof AttachmentModel) {
            slotModel = ((AttachmentModel)target).slot;
        } else if (target instanceof SlotModel) {
            slotModel = (SlotModel)target;
        } else if (target instanceof DrawOrderEntryModel) {
            slotModel = ((DrawOrderEntryModel)target).slotModel;
        } else {
            return false;
        }
        if (slotModel.skeleton != this.pathConstraintModel.skeleton) {
            return false;
        }
        int boneCount = this.pathConstraintModel.bones.size;
        for (int j = 0; j < boneCount; ++j) {
            if (!this.pathConstraintModel.bones.get(j).isAncestorOf(slotModel.bone)) continue;
            return false;
        }
        return true;
    }

    @Override
    public boolean applyTarget(Object target) {
        SlotModel slot = target instanceof AttachmentModel ? ((AttachmentModel)target).slot : (target instanceof DrawOrderEntryModel ? ((DrawOrderEntryModel)target).slotModel : (SlotModel)target);
        UndoManager.beginAndRecord(this.pathConstraintModel);
        this.pathConstraintModel.targetSlot = slot;
        EditorGlobals.tree.rebuildSkeletonTree(this.pathConstraintModel.skeleton);
        return true;
    }

    @Override
    public void onFinish() {
        EditorGlobals.tree.propertyPanels.pathConstraintEditPanel.editTargetButton.setChecked(false);
    }

    @Override
    public String getTitle() {
        return EditorGlobals.localize("Path Constraint") + ": " + EditorGlobals.localize("Choose Target");
    }
}

