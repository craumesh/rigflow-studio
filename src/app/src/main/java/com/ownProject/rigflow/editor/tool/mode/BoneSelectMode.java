package com.ownProject.rigflow.editor.tool.mode;

import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.tool.SelectionHitPriority;

public abstract class BoneSelectMode extends InteractiveEditMode {
    protected boolean selectViaAttachments = true;

    @Override
    public void updateHoverTarget(Vector2 point, float tolerance) {
        this.selectionBox.hoveredTarget = this.pickBone(point, tolerance, SelectionHitPriority.boneOnly);
        if (this.selectionBox.hoveredTarget == null && this.selectViaAttachments) {
            AttachmentModel attachment = this.pickAttachment(point, tolerance, EditorGlobals.prefs.showRegions, EditorGlobals.prefs.showRegions, EditorGlobals.prefs.showOthers, EditorGlobals.prefs.showOthers, EditorGlobals.prefs.showOthers, EditorGlobals.prefs.showOthers, SelectionHitPriority.pathOrOther, SelectionHitPriority.boneOrOther);
            if (attachment != null && attachment.slot.bone.visible) {
                this.selectionBox.hoveredTarget = attachment.slot.bone;
            }
        }
        if (this.selectionBox.hoveredTarget != null) {
            if (!this.isValidTarget(this.selectionBox.hoveredTarget)) {
                this.selectionBox.hoveredTarget = null;
            }
        }
        EditorGlobals.ui.topBar.updateStatusLabel();
    }
}

