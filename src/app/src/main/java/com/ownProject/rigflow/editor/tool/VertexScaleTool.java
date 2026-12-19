package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.undo.UndoManager;

public class VertexScaleTool extends VertexTranslateTool {
    private FloatArray startScalesX = new FloatArray();
    private FloatArray startScalesY = new FloatArray();
    private Array<float[]> startVertices = new Array<>();
    private Vector2 localPivot = new Vector2();
    private final Drawable cursorTranslateDrawable;
    private float scaleDeltaX;
    private float scaleDeltaY;

    public VertexScaleTool(Class ... classArray) {
        super(TransformToolType.SCALE, classArray);
        this.allowOriginDrag = true;
        this.cursorTranslateDrawable = EditorGlobals.skin.getDrawable("cursor-translate");
    }

    @Override
    public final void render() {
        float scaleX = 1.0f;
        float scaleY = 1.0f;
        VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)this.activeTarget;
        if (this.isDragging && !this.isDraggingOrigin && this.dragVertices.size > 1) {
            float startScaleX;
            float startScaleY;
            if (this.isDraggingAllVertices) {
                startScaleX = this.startScalesX.first();
                startScaleY = this.startScalesY.first();
                scaleX = vertexAttachmentModel.getScaleX();
                scaleY = vertexAttachmentModel.getScaleY();
            } else {
                startScaleX = 1.0f;
                startScaleY = 1.0f;
                scaleX = 1.0f + this.scaleDeltaX;
                scaleY = 1.0f + this.scaleDeltaY;
            }
            scaleX = 1.0f + (Math.abs(scaleX) - Math.abs(startScaleX)) / startScaleX * Math.signum(startScaleX);
            scaleY = 1.0f + (Math.abs(scaleY) - Math.abs(startScaleY)) / startScaleY * Math.signum(startScaleY);
        }
        float axisAngleX = vertexAttachmentModel.getAxisAngleX(EditorGlobals.prefs.axisType);
        float axisAngleY = vertexAttachmentModel.getAxisAngleY(EditorGlobals.prefs.axisType);
        EditorGlobals.viewport.toolHandleRenderer.drawScaleHandles(this.origin.x, this.origin.y, scaleX, scaleY, axisAngleX, axisAngleY, this.isXAxisActive, this.isYAxisActive, this.isOriginHovered);
    }

    @Override
    public final boolean onDragStart() {
        if (!super.onDragStart()) {
            return false;
        }
        if (this.isDraggingOrigin) {
            return true;
        }
        this.startScalesX.size = 0;
        this.startScalesY.size = 0;
        for (VertexAttachmentModel attachment : (Iterable<VertexAttachmentModel>)this.dragItems) {
            this.startScalesX.add(attachment.getScaleX());
            this.startScalesY.add(attachment.getScaleY());
        }
        this.startVertices.clear();
        for (VertexAttachmentModel attachment : (Iterable<VertexAttachmentModel>)this.dragItems) {
            this.startVertices.add(new FloatArray(attachment.vertices).items);
        }
        UndoManager.beginGroup();
        if (this.isDraggingAllVertices) {
            for (VertexAttachmentModel attachment : (Iterable<VertexAttachmentModel>)this.dragItems) {
                UndoManager.record(attachment);
            }
        }
        int stateCount = this.dragVertices.size;
        for (int j = 0; j < stateCount; ++j) {
            UndoManager.record(this.dragVertices.get(j).vertexAttachmentModel.vertices);
        }
        return true;
    }

    @Override
    public final void onDragEnd() {
        if (this.isDraggingAllVertices) {
            int index = 0;
            for (VertexAttachmentModel attachment : (Iterable<VertexAttachmentModel>)this.dragItems) {
                float sign = this.startScalesX.get(index);
                float startScaleY = this.startScalesY.get(index++);
                sign = Math.signum(sign);
                if (Math.abs(attachment.getScaleX()) <= 0.01f) {
                    attachment.setScaleX(0.01f * (sign == 0.0f ? 1.0f : sign));
                }
                sign = Math.signum(startScaleY);
                if (!(Math.abs(attachment.getScaleY()) <= 0.01f)) continue;
                attachment.setScaleY(0.01f * (sign == 0.0f ? 1.0f : sign));
            }
        }
        super.onDragEnd();
    }

    @Override
    public final void onDrag(Vector2 worldPos) {
        if (this.isDraggingOrigin || !this.hasCustomOrigin && this.dragVertices.size == 1) {
            super.onDrag(worldPos);
            return;
        }
        float deltaX;
        float deltaY;
        VertexAttachmentModel targetVertexAttachmentModel = (VertexAttachmentModel)this.activeTarget;
        if (EditorGlobals.prefs.axisType == AxisSpace.world) {
            if (this.isYAxisActive) {
                worldPos.x = 0.0f;
                this.dragStart.x = 0.0f;
            }
            if (this.isXAxisActive) {
                worldPos.y = 0.0f;
                this.dragStart.y = 0.0f;
            }
            deltaX = (worldPos.x - this.dragStart.x) * 0.01f;
            deltaY = (worldPos.y - this.dragStart.y) * 0.01f;
        } else {
            Vector2 localCurrent = Editor.worldToLocal(targetVertexAttachmentModel.slot.bone, EditorGlobals.setTempVec2A(worldPos));
            Vector2 localStart = Editor.worldToLocal(targetVertexAttachmentModel.slot.bone, EditorGlobals.setTempVec2B(this.dragStart));
            if (EditorGlobals.prefs.axisType == AxisSpace.local) {
                EditorGlobals.rotateVector(localCurrent, -targetVertexAttachmentModel.getActiveRotation());
                EditorGlobals.rotateVector(localStart, -targetVertexAttachmentModel.getActiveRotation());
            }
            deltaX = (localCurrent.x - localStart.x) * 0.01f;
            deltaY = (localCurrent.y - localStart.y) * 0.01f;
        }
        this.scaleDeltaX = deltaX;
        this.scaleDeltaY = deltaY;
        int stateCount = this.dragVertices.size;
        for (int j = 0; j < stateCount; ++j) {
            VertexSelection transformState = this.dragVertices.get(j);
            VertexAttachmentModel attachment = transformState.vertexAttachmentModel;
            int attachmentIndex = this.dragItems.indexOf(attachment, true);
            float startScaleX = this.startScalesX.get(attachmentIndex);
            float startScaleY = this.startScalesY.get(attachmentIndex);
            float scaleX = deltaX;
            float scaleY = deltaY;
            if (this.isYAxisActive) {
                scaleX = 0.0f;
            } else if (this.isXAxisActive) {
                scaleY = 0.0f;
            } else {
                Vector2 originalVertices = EditorGlobals.tempVec2(scaleX, scaleY);
                float length = originalVertices.len();
                float angle = originalVertices.angleDeg();
                if (angle > 90.0f && angle <= 180.0f) {
                    length += -2.0f * length * ((angle - 90.0f) / 90.0f);
                } else if (angle > 180.0f && angle <= 270.0f) {
                    length = -length;
                } else if (angle > 270.0f && angle <= 360.0f) {
                    length += -2.0f * length * (1.0f - (angle - 270.0f) / 90.0f);
                }
                scaleX = length;
                scaleY = length;
            }
            if (startScaleX < 0.0f) {
                scaleX = -scaleX;
            }
            if (startScaleY < 0.0f) {
                scaleY = -scaleY;
            }
            scaleX *= transformState.weight;
            scaleY *= transformState.weight;
            if (this.isDraggingAllVertices) {
                if (scaleX != 0.0f) {
                    attachment.setScaleX((scaleX + 1.0f) * startScaleX);
                }
                if (scaleY != 0.0f) {
                    attachment.setScaleY((scaleY + 1.0f) * startScaleY);
                }
            }
            float[] floatArray = this.startVertices.get(attachmentIndex);
            Vector2 pivot = Editor.worldToLocal(attachment.slot.bone, this.localPivot.set(this.origin));
            int vertexIndex = transformState.vertexIndex;
            VertexScaleTool.scaleVertex(attachment, attachment.vertices.items, floatArray, transformState.vertexIndex, scaleX += 1.0f, scaleY += 1.0f, pivot, EditorGlobals.prefs.axisType);
        }
        this.onVertexSelectionChanging();
    }

    @Override
    public final void onMouseMoved(Vector2 worldPos, boolean isOffscreen) {
        super.onMouseMoved(worldPos, isOffscreen);
        this.cursor = null;
        if (!this.isOriginHovered && !this.hasCustomOrigin && (EditorGlobals.editor.selectionMgr.selectedVertices.size == 1 || EditorGlobals.editor.selectionMgr.selectedVertices.isEmpty() && this.hasHoveredVertex() && !EditorGlobals.ui.softSelectionPanel.softSelectionCheckBox.isChecked())) {
            this.isXAxisActive = false;
            this.isYAxisActive = false;
            this.cursor = this.cursorTranslateDrawable;
        }
    }

    private static void scaleVertex(VertexAttachmentModel attachment, float[] vertices, float[] originalVertices, int index, float scaleX, float scaleY, Vector2 pivot, AxisSpace axisSpace) {
        float dx = originalVertices[index] - pivot.x;
        float dy = originalVertices[index + 1] - pivot.y;
        if (axisSpace == AxisSpace.world) {
            EditorGlobals.rotateVector(EditorGlobals.setTempVec2C(dx, dy), attachment.slot.bone.getWorldRotationX());
            dx = EditorGlobals.tempVec2C.x;
            dy = EditorGlobals.tempVec2C.y;
        } else if (axisSpace == AxisSpace.local) {
            EditorGlobals.rotateVector(EditorGlobals.setTempVec2C(dx, dy), -attachment.getActiveRotation());
            dx = EditorGlobals.tempVec2C.x;
            dy = EditorGlobals.tempVec2C.y;
        }
        dx *= scaleX;
        dy *= scaleY;
        if (axisSpace == AxisSpace.world) {
            EditorGlobals.rotateVector(EditorGlobals.setTempVec2C(dx, dy), -attachment.slot.bone.getWorldRotationX());
            dx = EditorGlobals.tempVec2C.x;
            dy = EditorGlobals.tempVec2C.y;
        } else if (axisSpace == AxisSpace.local) {
            EditorGlobals.rotateVector(EditorGlobals.setTempVec2C(dx, dy), attachment.getActiveRotation());
            dx = EditorGlobals.tempVec2C.x;
            dy = EditorGlobals.tempVec2C.y;
        }
        float offsetX = dx + pivot.x - vertices[index];
        float offsetY = dy + pivot.y - vertices[index + 1];
        attachment.moveVertex(index, offsetX, offsetY);
        VertexScaleTool.adjustSelectedKeys(attachment, offsetX, offsetY, index);
    }

    public static void scaleVertices(VertexAttachmentModel attachment, float scaleX, float scaleY, Vector2 pivot, AxisSpace axisSpace) {
        FloatArray vertices = attachment.vertices;
        UndoManager.record(vertices);
        Vector2 localPivot = attachment.toLocal(EditorGlobals.setTempVec2D(pivot));
        int count = vertices.size;
        for (int j = 0; j < count; j += 2) {
            VertexScaleTool.scaleVertex(attachment, vertices.items, vertices.items, j, scaleX, scaleY, localPivot, axisSpace);
        }
        attachment.updateAttachment();
    }
}

