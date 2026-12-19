package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class PointTranslateTool extends SelectionBox {
    private boolean isXAxisActive;
    private boolean isYAxisActive;

    public PointTranslateTool() {
        super(TransformToolType.TRANSLATE, PointAttachmentModel.class);
    }

    @Override
    public void render() {
        PointAttachmentModel pointAttachmentModel = (PointAttachmentModel)this.activeTarget;
        float angleX = pointAttachmentModel.getAxisAngleX(EditorGlobals.prefs.axisType);
        float angleY = pointAttachmentModel.getAxisAngleY(EditorGlobals.prefs.axisType);
        Vector2 position = pointAttachmentModel.getWorldPosition(EditorGlobals.tempVec2A);
        EditorGlobals.viewport.toolHandleRenderer.drawTranslateHandles(position.x, position.y, angleX, angleY, this.isXAxisActive, this.isYAxisActive);
    }

    @Override
    public boolean onDragStart() {
        UndoManager.beginGroup();
        return true;
    }

    @Override
    public void onDrag(Vector2 point) {
        Vector2 delta = null;
        Vector2 currentPoint;
        Vector2 lastPoint;
        PointAttachmentModel pointAttachmentModel = (PointAttachmentModel)this.activeTarget;
        if (EditorGlobals.prefs.axisType == AxisSpace.local) {
            currentPoint = pointAttachmentModel.toLocal(EditorGlobals.setTempVec2A(point));
            lastPoint = pointAttachmentModel.toLocal(EditorGlobals.setTempVec2B(this.dragStart));
            pointAttachmentModel.parentToLocal(currentPoint);
            pointAttachmentModel.parentToLocal(lastPoint);
            if (this.isYAxisActive) {
                currentPoint.x = 0.0f;
                lastPoint.x = 0.0f;
            }
            if (this.isXAxisActive) {
                currentPoint.y = 0.0f;
                lastPoint.y = 0.0f;
            }
            pointAttachmentModel.localToParent(currentPoint);
            pointAttachmentModel.localToParent(lastPoint);
            delta = currentPoint.sub(lastPoint);
        } else if (EditorGlobals.prefs.axisType == AxisSpace.world) {
            if (this.isYAxisActive) {
                point.x = 0.0f;
                this.dragStart.x = 0.0f;
            }
            if (this.isXAxisActive) {
                point.y = 0.0f;
                this.dragStart.y = 0.0f;
            }
            currentPoint = pointAttachmentModel.toLocal(EditorGlobals.setTempVec2A(point));
            lastPoint = pointAttachmentModel.toLocal(EditorGlobals.setTempVec2B(this.dragStart));
            delta = currentPoint.sub(lastPoint);
        } else if (EditorGlobals.prefs.axisType == AxisSpace.parent) {
            currentPoint = Editor.worldToLocal(pointAttachmentModel.slot.bone, EditorGlobals.setTempVec2A(point));
            lastPoint = Editor.worldToLocal(pointAttachmentModel.slot.bone, EditorGlobals.setTempVec2B(this.dragStart));
            if (this.isYAxisActive) {
                currentPoint.x = 0.0f;
                lastPoint.x = 0.0f;
            }
            if (this.isXAxisActive) {
                currentPoint.y = 0.0f;
                lastPoint.y = 0.0f;
            }
            Editor.localToWorld(pointAttachmentModel.slot.bone, currentPoint);
            Editor.localToWorld(pointAttachmentModel.slot.bone, lastPoint);
            pointAttachmentModel.toLocal(currentPoint);
            pointAttachmentModel.toLocal(lastPoint);
            delta = currentPoint.sub(lastPoint);
        }
        if (EditorGlobals.prefs.axisType == AxisSpace.world) {
            pointAttachmentModel.toWorld(delta).sub(pointAttachmentModel.toWorld(EditorGlobals.setTempVec2C(0.0f, 0.0f)));
        }
        for (PointAttachmentModel draggedPoint : (Iterable<PointAttachmentModel>)this.dragItems) {
            UndoManager.record(draggedPoint);
            Vector2 offset;
            if (EditorGlobals.prefs.axisType == AxisSpace.world) {
                offset = draggedPoint.toLocal(draggedPoint.toWorld(EditorGlobals.setTempVec2C(0.0f, 0.0f)).add(delta));
            } else if (EditorGlobals.prefs.axisType == AxisSpace.local) {
                offset = draggedPoint.localToParent(pointAttachmentModel.parentToLocal(EditorGlobals.setTempVec2C(delta).add(pointAttachmentModel.x, pointAttachmentModel.y))).sub(draggedPoint.x, draggedPoint.y);
            } else {
                offset = delta;
            }
            draggedPoint.x += offset.x;
            draggedPoint.y += offset.y;
            draggedPoint.updateAttachment();
        }
        this.dragStart.set(point);
    }

    @Override
    public void onMouseMoved(Vector2 point, boolean isOffscreen) {
        PointAttachmentModel pointAttachment = (PointAttachmentModel)this.activeTarget;
        float angleX = pointAttachment.getAxisAngleX(EditorGlobals.prefs.axisType);
        float angleY = pointAttachment.getAxisAngleY(EditorGlobals.prefs.axisType);
        float pixelScale = EditorGlobals.viewport.camera.zoom * EditorGlobals.editor.uiScale;
        Vector2 origin = pointAttachment.getWorldPosition(EditorGlobals.tempVec2B);
        AxisHandleHelper.Axis hit = AxisHandleHelper.hitTest(point.x, point.y, origin.x, origin.y, angleX, angleY, pixelScale);
        this.isXAxisActive = hit == AxisHandleHelper.Axis.X;
        this.isYAxisActive = hit == AxisHandleHelper.Axis.Y;
    }

    @Override
    public boolean nudge(float x, float y, boolean shouldUpdateToolbar) {
        if (this.activeTarget == null) {
            return false;
        }
        this.isXAxisActive = false;
        this.isYAxisActive = false;
        Vector2 offset = EditorGlobals.tempVec2(x, y);
        PointAttachmentModel pointAttachmentModel = (PointAttachmentModel)this.activeTarget;
        if (x != 0.0f) {
            EditorGlobals.rotateVector(offset, pointAttachmentModel.getAxisAngleX(EditorGlobals.prefs.axisType));
        } else {
            EditorGlobals.rotateVector(offset, pointAttachmentModel.getAxisAngleY(EditorGlobals.prefs.axisType) - 90.0f);
        }
        pointAttachmentModel.getWorldPosition(this.dragStart);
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

