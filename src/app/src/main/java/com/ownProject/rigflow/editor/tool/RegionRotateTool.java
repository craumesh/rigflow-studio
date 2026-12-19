package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class RegionRotateTool extends RegionRotationSelectionBox {
    private float startRotation;

    public RegionRotateTool() {
        super(TransformToolType.ROTATE);
    }

    @Override
    public void render() {
        Vector2 origin = ((RegionAttachmentModel)this.activeTarget).getWorldPosition(EditorGlobals.tempVec2A);
        float axisAngleX = ((RegionAttachmentModel)this.activeTarget).getAxisAngleX(AxisSpace.local);
        EditorGlobals.viewport.toolHandleRenderer.drawRotateHandle(origin.x, origin.y, axisAngleX, null);
    }

    @Override
    public boolean onDragStart() {
        this.startRotation = ((RegionAttachmentModel)this.activeTarget).rotation;
        UndoManager.beginGroup();
        return true;
    }

    @Override
    public void onDrag(Vector2 worldPos) {
        RegionAttachmentModel targetRegionAttachmentModel = (RegionAttachmentModel)this.activeTarget;
        Vector2 origin = targetRegionAttachmentModel.getWorldPosition(EditorGlobals.tempVec2A);
        float flipSign = targetRegionAttachmentModel.slot.bone.getReflectionSign();
        float rotationDelta = AttachmentRotateSupport.computeDragDelta(
            this.startRotation,
            targetRegionAttachmentModel.rotation,
            origin.x,
            origin.y,
            this.dragStart.x,
            this.dragStart.y,
            worldPos.x,
            worldPos.y,
            flipSign,
            EditorGlobals.isShiftDown()
        );
        for (RegionAttachmentModel regionAttachmentModel : (Iterable<RegionAttachmentModel>)this.dragItems) {
            UndoManager.record(regionAttachmentModel);
            regionAttachmentModel.rotation = EditorGlobals.normalizeAngle(regionAttachmentModel.rotation + rotationDelta);
            regionAttachmentModel.updateAttachment();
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
            RegionAttachmentModel regionAttachmentModel = (RegionAttachmentModel)selectedItems[index];
            UndoManager.record(regionAttachmentModel);
            regionAttachmentModel.rotation = EditorGlobals.normalizeAngle(regionAttachmentModel.rotation + angle);
            regionAttachmentModel.updateAttachment();
        }
        return true;
    }
}

