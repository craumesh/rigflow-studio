package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class PointRotateTool extends SelectionBox {
    private float startRotation;

    public PointRotateTool() {
        super(TransformToolType.ROTATE, PointAttachmentModel.class);
    }

    @Override
    public void render() {
        Vector2 position = ((PointAttachmentModel)this.activeTarget).getWorldPosition(EditorGlobals.tempVec2A);
        float angle = ((PointAttachmentModel)this.activeTarget).getAxisAngleX(AxisSpace.local);
        EditorGlobals.viewport.toolHandleRenderer.drawRotateHandle(position.x, position.y, angle, null);
    }

    @Override
    public boolean onDragStart() {
        this.startRotation = ((PointAttachmentModel)this.activeTarget).rotation;
        UndoManager.beginGroup();
        return true;
    }

    @Override
    public void onDrag(Vector2 dragPoint) {
        PointAttachmentModel targetPointAttachmentModel = (PointAttachmentModel)this.activeTarget;
        Vector2 center = targetPointAttachmentModel.getWorldPosition(EditorGlobals.tempVec2A);
        float reflectionSign = targetPointAttachmentModel.slot.bone.getReflectionSign();
        float deltaRotation = AttachmentRotateSupport.computeDragDelta(
            this.startRotation,
            targetPointAttachmentModel.rotation,
            center.x,
            center.y,
            this.dragStart.x,
            this.dragStart.y,
            dragPoint.x,
            dragPoint.y,
            reflectionSign,
            EditorGlobals.isShiftDown()
        );
        for (PointAttachmentModel pointAttachmentModel : (Iterable<PointAttachmentModel>)this.dragItems) {
            UndoManager.record(pointAttachmentModel);
            pointAttachmentModel.rotation = EditorGlobals.normalizeAngle(pointAttachmentModel.rotation + deltaRotation);
            pointAttachmentModel.updateAttachment();
        }
    }

    @Override
    public boolean nudge(float x, float y, boolean shouldUpdateToolbar) {
        if (this.activeTarget == null) {
            return false;
        }
        float angle = AttachmentRotateSupport.nudgeDelta(x, y);
        Object[] selectedItems = EditorGlobals.actions.selected.orderedItems().items;
        int selectedCount = EditorGlobals.actions.selected.size;
        for (int index = 0; index < selectedCount; ++index) {
            PointAttachmentModel pointAttachmentModel = (PointAttachmentModel)selectedItems[index];
            UndoManager.record(pointAttachmentModel);
            pointAttachmentModel.rotation = EditorGlobals.normalizeAngle(pointAttachmentModel.rotation + angle);
            pointAttachmentModel.updateAttachment();
        }
        return true;
    }
}

