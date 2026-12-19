package com.ownProject.rigflow.editor.action;

import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.tool.AxisSpace;
import com.ownProject.rigflow.editor.tool.RegionRotationSelectionBox;
import com.ownProject.rigflow.editor.tool.TransformToolType;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class RegionTranslateTool extends RegionRotationSelectionBox {
    private boolean isXAxisActive;
    private boolean isYAxisActive;

    public RegionTranslateTool() {
        super(TransformToolType.TRANSLATE);
    }

    @Override
    public void render() {
        RegionAttachmentModel target = (RegionAttachmentModel)this.activeTarget;
        float axisAngleX = target.getAxisAngleX(EditorGlobals.prefs.axisType);
        float axisAngleY = target.getAxisAngleY(EditorGlobals.prefs.axisType);
        Vector2 position = target.getWorldPosition(EditorGlobals.tempVec2A);
        EditorGlobals.viewport.toolHandleRenderer.drawTranslateHandles(position.x, position.y, axisAngleX, axisAngleY, this.isXAxisActive, this.isYAxisActive);
    }

    @Override
    public boolean onDragStart() {
        UndoManager.beginGroup();
        return true;
    }

    @Override
    public void onDrag(Vector2 point) {
        RegionAttachmentModel target = (RegionAttachmentModel)this.activeTarget;
        Vector2 delta = null;
        Vector2 currentPoint;
        Vector2 startPoint;
        if (EditorGlobals.prefs.axisType == AxisSpace.local) {
            currentPoint = target.toLocal(EditorGlobals.setTempVec2A(point));
            startPoint = target.toLocal(EditorGlobals.setTempVec2B(this.dragStart));
            target.boneToLocal(currentPoint);
            target.boneToLocal(startPoint);
            if (this.isYAxisActive) {
                currentPoint.x = 0.0f;
                startPoint.x = 0.0f;
            }
            if (this.isXAxisActive) {
                currentPoint.y = 0.0f;
                startPoint.y = 0.0f;
            }
            target.localToBone(currentPoint);
            target.localToBone(startPoint);
            delta = currentPoint.sub(startPoint);
        } else if (EditorGlobals.prefs.axisType == AxisSpace.world) {
            if (this.isYAxisActive) {
                point.x = 0.0f;
                this.dragStart.x = 0.0f;
            }
            if (this.isXAxisActive) {
                point.y = 0.0f;
                this.dragStart.y = 0.0f;
            }
            currentPoint = target.toLocal(EditorGlobals.setTempVec2A(point));
            startPoint = target.toLocal(EditorGlobals.setTempVec2B(this.dragStart));
            delta = currentPoint.sub(startPoint);
        } else if (EditorGlobals.prefs.axisType == AxisSpace.parent) {
            currentPoint = Editor.worldToLocal(target.slot.bone, EditorGlobals.setTempVec2A(point));
            startPoint = Editor.worldToLocal(target.slot.bone, EditorGlobals.setTempVec2B(this.dragStart));
            if (this.isYAxisActive) {
                currentPoint.x = 0.0f;
                startPoint.x = 0.0f;
            }
            if (this.isXAxisActive) {
                currentPoint.y = 0.0f;
                startPoint.y = 0.0f;
            }
            Editor.localToWorld(target.slot.bone, currentPoint);
            Editor.localToWorld(target.slot.bone, startPoint);
            target.toLocal(currentPoint);
            target.toLocal(startPoint);
            delta = currentPoint.sub(startPoint);
        }
        if (EditorGlobals.prefs.axisType == AxisSpace.world) {
            target.toWorld(delta).sub(target.toWorld(EditorGlobals.setTempVec2C(0.0f, 0.0f)));
        }
        for (Object item : this.dragItems) {
            UndoManager.record(item);
            Vector2 offset;
            if (EditorGlobals.prefs.axisType == AxisSpace.world) {
                AttachmentModel attachment = (AttachmentModel)item;
                offset = attachment.toLocal(attachment.toWorld(EditorGlobals.setTempVec2C(0.0f, 0.0f)).add(delta));
            } else if (EditorGlobals.prefs.axisType == AxisSpace.local) {
                RegionAttachmentModel localRegion = (RegionAttachmentModel)item;
                offset = localRegion.localToBone(target.boneToLocal(EditorGlobals.setTempVec2C(delta).add(target.x, target.y))).sub(localRegion.x, localRegion.y);
            } else {
                offset = delta;
            }
            RegionAttachmentModel region = (RegionAttachmentModel)item;
            region.x += offset.x;
            region.y += offset.y;
            region.updateAttachment();
        }
        this.dragStart.set(point);
    }

    @Override
    public void onMouseMoved(Vector2 point, boolean isPointerOutside) {
        RegionAttachmentModel target = (RegionAttachmentModel)this.activeTarget;
        float axisAngleX = target.getAxisAngleX(EditorGlobals.prefs.axisType);
        float axisAngleY = target.getAxisAngleY(EditorGlobals.prefs.axisType);
        float scale = EditorGlobals.viewport.camera.zoom * EditorGlobals.editor.uiScale;
        float handleLength = 27.0f * scale;
        float hitRadiusSq = 15.0f * scale * (15.0f * scale);
        Vector2 origin = target.getWorldPosition(EditorGlobals.tempVec2B);
        Vector2 handleEnd = EditorGlobals.rotateVector(EditorGlobals.tempVec2(handleLength, 0.0f), axisAngleX);
        float xHandleDx = point.x - origin.x - handleEnd.x;
        float xHandleDy = point.y - origin.y - handleEnd.y;
        float xHandleDistSq = xHandleDx * xHandleDx + xHandleDy * xHandleDy;
        EditorGlobals.rotateVector(handleEnd.set(handleLength, 0.0f), axisAngleY);
        float yHandleDx = point.x - origin.x - handleEnd.x;
        float yHandleDy = point.y - origin.y - handleEnd.y;
        float yHandleDistSq = yHandleDx * yHandleDx + yHandleDy * yHandleDy;
        this.isXAxisActive = xHandleDistSq <= hitRadiusSq && xHandleDistSq < yHandleDistSq;
        this.isYAxisActive = yHandleDistSq <= hitRadiusSq && yHandleDistSq < xHandleDistSq;
    }

    @Override
    public boolean nudge(float x, float y, boolean isNudge) {
        if (this.activeTarget == null) {
            return false;
        }
        this.isXAxisActive = false;
        this.isYAxisActive = false;
        Vector2 offset = EditorGlobals.tempVec2(x, y);
        RegionAttachmentModel target = (RegionAttachmentModel)this.activeTarget;
        if (x != 0.0f) {
            EditorGlobals.rotateVector(offset, target.getAxisAngleX(EditorGlobals.prefs.axisType));
        } else {
            EditorGlobals.rotateVector(offset, target.getAxisAngleY(EditorGlobals.prefs.axisType) - 90.0f);
        }
        target.getWorldPosition(this.dragStart);
        this.captureDragItems();
        UndoManager.beginGroup();
        this.onDrag(new Vector2().set(this.dragStart).add(offset));
        EditorGlobals.ui.updateToolbar();
        return true;
    }

    @Override
    public boolean isOverHandle() {
        if (this.activeTarget == null) {
            this.isXAxisActive = false;
            this.isYAxisActive = false;
        }
        return this.isXAxisActive || this.isYAxisActive;
    }
}

