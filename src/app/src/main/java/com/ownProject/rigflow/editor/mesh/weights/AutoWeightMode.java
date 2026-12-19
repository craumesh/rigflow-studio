package com.ownProject.rigflow.editor.mesh.weights;

import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tool.SelectionHitPriority;
import com.ownProject.rigflow.editor.tool.mode.InteractiveEditMode;

public abstract class AutoWeightMode extends InteractiveEditMode {
    @Override
    public final void updateHoverTarget(Vector2 point, float tolerance) {
        this.selectionBox.hoveredTarget = this.pickAttachment(point, tolerance, false, true, true, true, false, true, SelectionHitPriority.pathOnly, SelectionHitPriority.boneOnly);
        if (this.selectionBox.hoveredTarget != null) {
            if (!this.isValidTarget(this.selectionBox.hoveredTarget)) {
                this.selectionBox.hoveredTarget = null;
            }
        }
        EditorGlobals.ui.topBar.updateStatusLabel();
    }
}

