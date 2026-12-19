package com.ownProject.rigflow.editor.tool.mode;

import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tool.SelectionHitPriority;

public abstract class SelectClippingEndSlotMode extends InteractiveEditMode {
    @Override
    public final void updateHoverTarget(Vector2 point, float tolerance) {
        this.selectionBox.hoveredTarget = this.pickAttachment(point, tolerance, true, true, true, true, true, true, SelectionHitPriority.pathOnly, SelectionHitPriority.boneOnly);
        if (this.selectionBox.hoveredTarget != null) {
            if (!this.isValidTarget(this.selectionBox.hoveredTarget)) {
                this.selectionBox.hoveredTarget = null;
            }
        }
        EditorGlobals.ui.topBar.updateStatusLabel();
    }
}

