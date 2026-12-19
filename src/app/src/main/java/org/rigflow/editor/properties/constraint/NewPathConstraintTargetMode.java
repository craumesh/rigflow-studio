package org.rigflow.editor.properties.constraint;

import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.AttachmentModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.DrawOrderEntryModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.tool.mode.SelectPathTargetMode;
import org.rigflow.editor.ui.dialog.NewSlotDialog;
import org.rigflow.editor.undo.UndoManager;

public final class NewPathConstraintTargetMode extends SelectPathTargetMode {
    public final SkeletonModel skeletonModel;
    public final Array<BoneModel> bones;

    public NewPathConstraintTargetMode(Array<BoneModel> selectedBones) {
        this.bones = selectedBones;
        this.skeletonModel = selectedBones.first().skeleton;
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
        if (slotModel.skeleton != this.skeletonModel) {
            return false;
        }
        int count = this.bones.size;
        for (int j = 0; j < count; ++j) {
            if (!this.bones.get(j).isAncestorOf(slotModel.bone)) continue;
            return false;
        }
        return true;
    }

    @Override
    public boolean applyTarget(Object target) {
        SlotModel slot = target instanceof AttachmentModel ? ((AttachmentModel)target).slot : (target instanceof DrawOrderEntryModel ? ((DrawOrderEntryModel)target).slotModel : (SlotModel)target);
        UndoManager.beginGroup();
        new NewSlotDialog(this, EditorGlobals.localize("New Path Constraint"), EditorGlobals.localize("Enter a name to create a new path constraint:"), null, slot).show(EditorGlobals.stage);
        return true;
    }

    @Override
    public void onFinish() {
        EditorGlobals.tree.propertyPanels.constraintsPropertyContainer.cancelNewConstraint();
    }

    @Override
    public String getTitle() {
        return EditorGlobals.localize("New Path Constraint") + ": " + EditorGlobals.localize("Choose Target");
    }
}

