package com.ownProject.rigflow.editor.action;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.tool.TransformToolType;
import com.ownProject.rigflow.editor.tool.VertexTranslateTool;
import com.ownProject.rigflow.editor.undo.UndoManager;

public class VertexRotateTool extends VertexTranslateTool {
    private float startRotation;
    private float currentRotation;
    private Vector2 localPivot = new Vector2();
    private final Drawable cursorTranslateDrawable;
    private boolean suppressSnap;
    private float displayRotation;
    private VertexAttachmentModel lastTarget;
    private boolean isAnimating;

    public VertexRotateTool(Class ... classArray) {
        super(TransformToolType.ROTATE, classArray);
        this.allowOriginDrag = true;
        this.cursorTranslateDrawable = EditorGlobals.skin.getDrawable("cursor-translate");
    }

    @Override
    public final void render() {
        VertexAttachmentModel target = (VertexAttachmentModel)this.activeTarget;
        float rotation = target.slot.bone.getWorldRotationX();
        float flipSign = target.slot.bone.getScaleXSign() * target.slot.bone.getScaleYSign();
        rotation += this.isDragging && !this.isDraggingOrigin ? this.currentRotation * flipSign : target.getActiveRotation() * flipSign;
        rotation = EditorGlobals.normalizeAngle(rotation);
        if (this.activeTarget != this.lastTarget) {
            this.displayRotation = rotation;
            this.lastTarget = target;
            this.isAnimating = false;
        } else if (this.isDragging) {
            this.displayRotation = rotation;
            this.isAnimating = false;
        } else if (!this.isAnimating) {
            this.displayRotation = rotation;
        } else {
            this.displayRotation = EditorGlobals.normalizeAngle(this.displayRotation);
            float difference = this.displayRotation - rotation;
            if (!MathUtils.isEqual(this.displayRotation, rotation)) {
                this.displayRotation += Math.min(8.0f, Math.abs(difference)) * (difference < 0.0f ? 1 : -1);
                Gdx.graphics.requestRendering();
            } else {
                this.isAnimating = false;
            }
        }
        EditorGlobals.viewport.toolHandleRenderer.drawRotateHandle(this.origin.x, this.origin.y, this.displayRotation, this.isOriginHovered);
    }

    @Override
    public final boolean onDragStart() {
        if (!super.onDragStart()) {
            return false;
        }
        if (this.isDraggingOrigin) {
            return true;
        }
        this.startRotation = ((VertexAttachmentModel)this.activeTarget).getActiveRotation();
        this.currentRotation = this.startRotation;
        if (this.isDraggingAllVertices) {
            for (VertexAttachmentModel attachment : (Iterable<VertexAttachmentModel>)this.dragItems) {
                UndoManager.record(attachment);
            }
        }
        return true;
    }

    @Override
    public final void onDrag(Vector2 worldPos) {
        if (this.isDraggingOrigin || !this.hasCustomOrigin && this.dragVertices.size == 1) {
            super.onDrag(worldPos);
            return;
        }
        float startAngle = (float)Math.atan2(this.dragStart.y - this.origin.y, this.dragStart.x - this.origin.x) * MathUtils.radiansToDegrees;
        float angle = (float)Math.atan2(worldPos.y - this.origin.y, worldPos.x - this.origin.x) * MathUtils.radiansToDegrees;
        VertexAttachmentModel target = (VertexAttachmentModel)this.activeTarget;
        if (target.slot.bone.getScaleXSign() != target.slot.bone.getScaleYSign()) {
            angle = -angle;
            startAngle = -startAngle;
        }
        float rotation = this.startRotation + angle - startAngle;
        if (EditorGlobals.isShiftDown() && !this.suppressSnap) {
            rotation -= rotation % 15.0f;
        }
        float rotationDelta = rotation - this.currentRotation;
        this.currentRotation += rotationDelta;
        float cos = (float)Math.cos(rotationDelta * MathUtils.degreesToRadians);
        float sin = (float)Math.sin(rotationDelta * MathUtils.degreesToRadians);
        Vector2 pivot = this.localPivot;
        int stateCount = this.dragVertices.size;
        for (int j = 0; j < stateCount; ++j) {
            VertexSelection transformState = this.dragVertices.get(j);
            VertexAttachmentModel attachment = transformState.vertexAttachmentModel;
            attachment.updateAttachment();
            FloatArray vertices = attachment.vertices;
            UndoManager.record(vertices);
            Editor.worldToLocal(attachment.slot.bone, pivot.set(this.origin));
            if (transformState.weight < 1.0f) {
                float partialAngle = rotationDelta * transformState.weight * MathUtils.degreesToRadians;
                float partialCos = (float)Math.cos(partialAngle);
                float partialSin = (float)Math.sin(partialAngle);
                this.rotateVertex(attachment, vertices.items, transformState.vertexIndex, partialCos, partialSin, pivot);
                continue;
            }
            this.rotateVertex(attachment, vertices.items, transformState.vertexIndex, cos, sin, pivot);
        }
        if (this.isDraggingAllVertices) {
            for (VertexAttachmentModel attachment : (Iterable<VertexAttachmentModel>)this.dragItems) {
                attachment.setRotation(attachment.getActiveRotation() + rotationDelta);
            }
        }
        this.onVertexSelectionChanging();
        AnimationKeyStateManager.scheduleAutoKey(false);
    }

    @Override
    public final void onDragEnd() {
        this.isAnimating = true;
        super.onDragEnd();
    }

    private void rotateVertex(VertexAttachmentModel attachment, float[] vertices, int index, float cos, float sin, Vector2 pivot) {
        float oldX = vertices[index];
        float oldY = vertices[index + 1];
        float dx = oldX - pivot.x;
        float dy = oldY - pivot.y;
        float newX = dx * cos - dy * sin + pivot.x;
        float newY = dx * sin + dy * cos + pivot.y;
        float moveX = newX - oldX;
        float moveY = newY - oldY;
        attachment.moveVertex(index, moveX, moveY);
        VertexRotateTool.adjustSelectedKeys(attachment, moveX, moveY, index);
    }

    @Override
    public final boolean nudge(float x, float y, boolean shouldUpdateToolbar) {
        if (this.activeTarget == null) {
            return false;
        }
        this.isXAxisActive = false;
        this.isYAxisActive = false;
        float angle = EditorGlobals.tempVec2(x, y).angleDeg() < 180.0f ? 1.0f : -1.0f;
        angle *= Math.max(Math.abs(x), Math.abs(y));
        Vector2 offset = EditorGlobals.rotateVector(EditorGlobals.tempVec2(100.0f, 0.0f), angle);
        this.dragStart.set(this.origin);
        this.dragStart.add(100.0f, 0.0f);
        this.captureDragItems();
        this.onDragStart();
        this.suppressSnap = true;
        this.onDrag(new Vector2().set(this.dragStart).add(-100.0f, 0.0f).add(offset));
        this.suppressSnap = false;
        if (shouldUpdateToolbar) {
            EditorGlobals.ui.updateToolbar();
        }
        return true;
    }

    @Override
    public final void onMouseMoved(Vector2 worldPos, boolean isOffscreen) {
        super.onMouseMoved(worldPos, isOffscreen);
        this.isXAxisActive = false;
        this.isYAxisActive = false;
        this.cursor = null;
        if (!this.isOriginHovered && !this.hasCustomOrigin && (EditorGlobals.editor.selectionMgr.selectedVertices.size == 1 || EditorGlobals.editor.selectionMgr.selectedVertices.isEmpty() && this.hasHoveredVertex())) {
            this.cursor = this.cursorTranslateDrawable;
        }
    }

    @Override
    public final void act(float delta) {
        if (this.activeTarget == null) {
            this.cursor = null;
        }
        super.act(delta);
    }

    public static void rotateVertices(VertexAttachmentModel attachment, float angle, float pivotX, float pivotY) {
        FloatArray vertices = attachment.vertices;
        UndoManager.record(vertices);
        float cos = (float)Math.cos(angle * MathUtils.degreesToRadians);
        float sin = (float)Math.sin(angle * MathUtils.degreesToRadians);
        Vector2 pivot = attachment.toLocal(EditorGlobals.setTempVec2B(pivotX, pivotY));
        int count = vertices.size;
        for (int j = 0; j < count; j += 2) {
            float dx = vertices.get(j) - pivot.x;
            float dy = vertices.get(j + 1) - pivot.y;
            float newX = dx * cos - dy * sin + pivot.x;
            float newY = dx * sin + dy * cos + pivot.y;
            float moveX = newX - vertices.get(j);
            float moveY = newY - vertices.get(j + 1);
            attachment.moveVertex(j, moveX, moveY);
            VertexRotateTool.adjustSelectedKeys(attachment, moveX, moveY, j);
        }
    }
}

