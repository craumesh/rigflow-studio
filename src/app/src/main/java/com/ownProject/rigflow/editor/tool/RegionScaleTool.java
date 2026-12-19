package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class RegionScaleTool extends RegionRotationSelectionBox {
    private boolean isXOnly;
    private boolean isYOnly;
    private FloatArray startScalesX = new FloatArray();
    private FloatArray startScalesY = new FloatArray();

    public RegionScaleTool() {
        super(TransformToolType.SCALE);
    }

    @Override
    public void render() {
        float scaleX = 1.0f;
        RegionAttachmentModel regionAttachmentModel = (RegionAttachmentModel)this.activeTarget;
        if (this.isDragging) {
            scaleX = 1.0f + (Math.abs(regionAttachmentModel.scaleX) - Math.abs(this.startScalesX.first())) / this.startScalesX.first() * Math.signum(this.startScalesX.first());
        }
        float scaleY = 1.0f;
        if (this.isDragging) {
            scaleY = 1.0f + (Math.abs(regionAttachmentModel.scaleY) - Math.abs(this.startScalesY.first())) / this.startScalesY.first() * Math.signum(this.startScalesY.first());
        }
        float axisAngleX = regionAttachmentModel.getAxisAngleX(AxisSpace.local);
        float axisAngleY = regionAttachmentModel.getAxisAngleY(AxisSpace.local);
        Vector2 origin = regionAttachmentModel.getWorldPosition(EditorGlobals.tempVec2A);
        EditorGlobals.viewport.toolHandleRenderer.drawScaleHandles(origin.x, origin.y, scaleX, scaleY, axisAngleX, axisAngleY, this.isXOnly, this.isYOnly, null);
    }

    @Override
    public boolean onDragStart() {
        UndoManager.beginGroup();
        this.startScalesX.size = 0;
        this.startScalesY.size = 0;
        for (RegionAttachmentModel regionAttachmentModel : (Iterable<RegionAttachmentModel>)this.dragItems) {
            this.startScalesX.add(regionAttachmentModel.scaleX);
            this.startScalesY.add(regionAttachmentModel.scaleY);
        }
        return true;
    }

    @Override
    public void onDragEnd() {
        int index = 0;
        for (RegionAttachmentModel regionAttachmentModel : (Iterable<RegionAttachmentModel>)this.dragItems) {
            float sign = this.startScalesX.get(index);
            float startScaleY = this.startScalesY.get(index++);
            UndoManager.record(regionAttachmentModel);
            sign = Math.signum(sign);
            if (Math.abs(regionAttachmentModel.scaleX) <= 0.01f) {
                regionAttachmentModel.scaleX = 0.01f * (sign == 0.0f ? 1.0f : sign);
            }
            sign = Math.signum(startScaleY);
            if (!(Math.abs(regionAttachmentModel.scaleY) <= 0.01f)) continue;
            regionAttachmentModel.scaleY = 0.01f * (sign == 0.0f ? 1.0f : sign);
        }
    }

    @Override
    public void onDrag(Vector2 worldPos) {
        RegionAttachmentModel targetRegionAttachmentModel = (RegionAttachmentModel)this.activeTarget;
        Vector2 localPos = Editor.worldToLocal(targetRegionAttachmentModel.slot.bone, EditorGlobals.setTempVec2A(worldPos));
        Vector2 localStart = Editor.worldToLocal(targetRegionAttachmentModel.slot.bone, EditorGlobals.setTempVec2B(this.dragStart));
        EditorGlobals.rotateVector(localPos, -targetRegionAttachmentModel.rotation);
        EditorGlobals.rotateVector(localStart, -targetRegionAttachmentModel.rotation);
        float deltaX = (localPos.x - localStart.x) * 0.01f;
        float deltaY = (localPos.y - localStart.y) * 0.01f;
        int index = 0;
        for (RegionAttachmentModel regionAttachmentModel : (Iterable<RegionAttachmentModel>)this.dragItems) {
            float startScaleX = this.startScalesX.get(index);
            float startScaleY = this.startScalesY.get(index++);
            float scaleX = deltaX;
            float scaleY = deltaY;
            if (this.isYOnly) {
                scaleX = 0.0f;
            } else if (this.isXOnly) {
                scaleY = 0.0f;
            } else {
                Vector2 delta = EditorGlobals.tempVec2(scaleX, scaleY);
                scaleY = delta.len();
                scaleX = delta.angleDeg();
                if (scaleX > 90.0f && scaleX <= 180.0f) {
                    scaleY += -2.0f * scaleY * ((scaleX - 90.0f) / 90.0f);
                } else if (scaleX > 180.0f && scaleX <= 270.0f) {
                    scaleY = -scaleY;
                } else if (scaleX > 270.0f && scaleX <= 360.0f) {
                    scaleY += -2.0f * scaleY * (1.0f - (scaleX - 270.0f) / 90.0f);
                }
                scaleX = scaleY;
            }
            if (startScaleX < 0.0f) {
                scaleX = -scaleX;
            }
            if (startScaleY < 0.0f) {
                scaleY = -scaleY;
            }
            UndoManager.record(regionAttachmentModel);
            if (scaleX != 0.0f) {
                regionAttachmentModel.scaleX = (scaleX + 1.0f) * startScaleX;
            }
            if (scaleY != 0.0f) {
                regionAttachmentModel.scaleY = (scaleY + 1.0f) * startScaleY;
            }
            regionAttachmentModel.updateAttachment();
        }
    }

    @Override
    public void onMouseMoved(Vector2 worldPos, boolean isOffscreen) {
        RegionAttachmentModel region = (RegionAttachmentModel)this.activeTarget;
        float axisAngleX = region.getAxisAngleX(AxisSpace.local);
        float axisAngleY = region.getAxisAngleY(AxisSpace.local);
        float pixelScale = EditorGlobals.viewport.camera.zoom * EditorGlobals.editor.uiScale;
        Vector2 origin = region.getWorldPosition(EditorGlobals.tempVec2B);
        AxisHandleHelper.Axis hit = AxisHandleHelper.hitTest(worldPos.x, worldPos.y, origin.x, origin.y, axisAngleX, axisAngleY, pixelScale);
        this.isXOnly = hit == AxisHandleHelper.Axis.X;
        this.isYOnly = hit == AxisHandleHelper.Axis.Y;
    }

    @Override
    public boolean isOverHandle() {
        if (this.activeTarget == null) {
            this.isXOnly = false;
            this.isYOnly = false;
        }
        return this.isXOnly || this.isYOnly;
    }

    @Override
    public boolean nudge(float x, float y, boolean shouldUpdateToolbar) {
        if (this.activeTarget == null) {
            return false;
        }
        this.isXOnly = y == 0.0f;
        this.isYOnly = x == 0.0f;
        Vector2 offset = EditorGlobals.rotateVector(EditorGlobals.tempVec2(-x * 10.0f, -y * 10.0f), -((RegionAttachmentModel)this.activeTarget).rotation);
        ((RegionAttachmentModel)this.activeTarget).getWorldPosition(this.dragStart);
        this.captureDragItems();
        this.onDragStart();
        this.onDrag(new Vector2().set(this.dragStart).add(offset));
        this.onDragEnd();
        this.isXOnly = false;
        this.isYOnly = false;
        EditorGlobals.ui.updateToolbar();
        return true;
    }
}

