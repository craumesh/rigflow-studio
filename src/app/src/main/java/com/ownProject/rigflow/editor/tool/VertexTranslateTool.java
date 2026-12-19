package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.OrderedSet;
import com.badlogic.gdx.utils.OrderedSet.OrderedSetIterator;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

public class VertexTranslateTool extends TransformSelectionBox {
    public boolean isXAxisActive;
    public boolean isYAxisActive;
    private final Vector2 scaledDelta = new Vector2();

    public VertexTranslateTool(int value, Class ... classArray) {
        super(value, classArray);
        this.allowOriginDrag = false;
    }

    @Override
    public void render() {
        AxisSpace axisSpace = EditorGlobals.prefs.axisType;
        float axisAngleX = ((VertexAttachmentModel)this.activeTarget).getAxisAngleX(axisSpace);
        float axisAngleY = ((VertexAttachmentModel)this.activeTarget).getAxisAngleY(axisSpace);
        EditorGlobals.viewport.toolHandleRenderer.drawTranslateHandles(this.origin.x, this.origin.y, axisAngleX, axisAngleY, this.isXAxisActive, this.isYAxisActive);
    }

    @Override
    public boolean onDragStart() {
        if (!super.onDragStart()) {
            return false;
        }
        if (this.isDraggingOrigin) {
            return true;
        }
        UndoManager.beginGroup();
        return true;
    }

    @Override
    public void onDragEnd() {
        AnimationKeyStateManager.scheduleAutoKey(false);
        super.onDragEnd();
    }

    @Override
    public void onDrag(Vector2 point) {
        if (this.isDraggingOrigin) {
            super.onDrag(point);
            return;
        }
        AxisSpace axisSpace = EditorGlobals.prefs.axisType;
        VertexAttachmentModel attachment = this.dragVertices.first().vertexAttachmentModel;
        Vector2 currentLocal;
        Vector2 startLocal;
        if (axisSpace == AxisSpace.local) {
            currentLocal = attachment.toLocal(EditorGlobals.setTempVec2A(point));
            startLocal = attachment.toLocal(EditorGlobals.setTempVec2B(this.dragStart));
            attachment.worldToLocalCenter(currentLocal);
            attachment.worldToLocalCenter(startLocal);
            if (this.isYAxisActive) {
                currentLocal.x = 0.0f;
                startLocal.x = 0.0f;
            }
            if (this.isXAxisActive) {
                currentLocal.y = 0.0f;
                startLocal.y = 0.0f;
            }
            attachment.localToWorldCenter(currentLocal);
            attachment.localToWorldCenter(startLocal);
        } else if (axisSpace == AxisSpace.world) {
            if (this.isYAxisActive) {
                point.x = 0.0f;
                this.dragStart.x = 0.0f;
            }
            if (this.isXAxisActive) {
                point.y = 0.0f;
                this.dragStart.y = 0.0f;
            }
            currentLocal = attachment.toLocal(EditorGlobals.setTempVec2A(point));
            startLocal = attachment.toLocal(EditorGlobals.setTempVec2B(this.dragStart));
        } else {
            currentLocal = Editor.worldToLocal(attachment.slot.bone, EditorGlobals.setTempVec2A(point));
            startLocal = Editor.worldToLocal(attachment.slot.bone, EditorGlobals.setTempVec2B(this.dragStart));
            if (this.isYAxisActive) {
                currentLocal.x = 0.0f;
                startLocal.x = 0.0f;
            }
            if (this.isXAxisActive) {
                currentLocal.y = 0.0f;
                startLocal.y = 0.0f;
            }
            Editor.localToWorld(attachment.slot.bone, currentLocal);
            Editor.localToWorld(attachment.slot.bone, startLocal);
            attachment.toLocal(currentLocal);
            attachment.toLocal(startLocal);
        }
        Vector2 delta = currentLocal.sub(startLocal);
        if (axisSpace == AxisSpace.world) {
            attachment.toWorld(delta).sub(attachment.toWorld(EditorGlobals.setTempVec2C(0.0f, 0.0f)));
            this.origin.add(delta);
        } else {
            Vector2 worldDelta = attachment.toWorld(EditorGlobals.setTempVec2C(delta)).sub(attachment.toWorld(EditorGlobals.setTempVec2B(0.0f, 0.0f)));
            this.origin.add(worldDelta);
        }
        int count = this.dragVertices.size;
        for (int j = 0; j < count; ++j) {
            VertexSelection dragVertex = this.dragVertices.get(j);
            this.scaledDelta.set(delta).scl(dragVertex.weight);
            VertexAttachmentModel vertexAttachment = dragVertex.vertexAttachmentModel;
            Vector2 localDelta;
            if (EditorGlobals.prefs.axisType == AxisSpace.world) {
                localDelta = vertexAttachment.toLocal(vertexAttachment.toWorld(EditorGlobals.setTempVec2C(0.0f, 0.0f)).add(this.scaledDelta));
            } else {
                localDelta = this.scaledDelta;
            }
            UndoManager.record(vertexAttachment.vertices);
            this.moveVertex(vertexAttachment, dragVertex.vertexIndex, localDelta.x, localDelta.y);
        }
        for (VertexAttachmentModel updatedAttachment : (Iterable<VertexAttachmentModel>)this.dragItems) {
            updatedAttachment.updateAttachment();
        }
        this.dragStart.set(point);
        AnimationKeyStateManager.scheduleAutoKey(false);
    }

    protected void moveVertex(VertexAttachmentModel attachment, int vertexIndex, float x, float y) {
        attachment.moveVertex(vertexIndex, x, y);
        VertexTranslateTool.adjustSelectedKeys(attachment, x, y, vertexIndex);
    }

    @Override
    public void onMouseMoved(Vector2 mousePoint, boolean isOffscreen) {
        super.onMouseMoved(mousePoint, isOffscreen);
        AxisSpace axisSpace = EditorGlobals.prefs.axisType;
        float axisAngleX = ((VertexAttachmentModel)this.activeTarget).getAxisAngleX(axisSpace);
        float axisAngleY = ((VertexAttachmentModel)this.activeTarget).getAxisAngleY(axisSpace);
        float scale = EditorGlobals.viewport.camera.zoom * EditorGlobals.editor.uiScale;
        AxisHandleHelper.Axis hit = AxisHandleHelper.hitTest(mousePoint.x, mousePoint.y, this.origin.x, this.origin.y, axisAngleX, axisAngleY, scale);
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
        AxisSpace axisSpace = EditorGlobals.prefs.axisType;
        Vector2 offset = EditorGlobals.tempVec2(x, y);
        VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)this.activeTarget;
        if (x != 0.0f) {
            EditorGlobals.rotateVector(offset, vertexAttachmentModel.getAxisAngleX(axisSpace));
        } else {
            EditorGlobals.rotateVector(offset, vertexAttachmentModel.getAxisAngleY(axisSpace) - 90.0f);
        }
        vertexAttachmentModel.toWorld(this.dragStart.set(0.0f, 0.0f));
        this.captureDragItems();
        this.onDragStart();
        this.onDrag(new Vector2().set(this.dragStart).add(offset));
        if (shouldUpdateToolbar) {
            EditorGlobals.ui.updateToolbar();
        }
        return true;
    }

    @Override
    public final boolean isOverHandle() {
        if (this.activeTarget == null) {
            this.isXAxisActive = false;
            this.isYAxisActive = false;
        }
        return this.isXAxisActive || this.isYAxisActive || super.isOverHandle();
    }

    public static void adjustSelectedKeys(VertexAttachmentModel attachment, float x, float y, int vertexIndex) {
        if (!EditorGlobals.editor.animateMode) {
            return;
        }
        if (!EditorGlobals.ui.dopesheet.dopesheet.adjustButton.isChecked()) {
            return;
        }
        UnstableOrderedSet<AnimationKey> selectedKeys = EditorGlobals.ui.dopesheet.dopesheet.keyCanvas.selectedKeys;
        VertexTranslateTool.adjustKeysForAttachment(selectedKeys, attachment, x, y, vertexIndex);
        if (attachment instanceof MeshAttachmentModel) {
            MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)attachment;
            if (meshAttachmentModel.isLinkedMesh()) {
                VertexTranslateTool.adjustKeysForAttachment(selectedKeys, meshAttachmentModel.parentMesh, x, y, vertexIndex);
            }
            for (MeshAttachmentModel mesh : meshAttachmentModel.linkedMeshes) {
                if (!mesh.hasOwnDeform()) continue;
                VertexTranslateTool.adjustKeysForAttachment(selectedKeys, mesh, x, y, vertexIndex);
            }
        }
    }

    private static void adjustKeysForAttachment(UnstableOrderedSet<AnimationKey> selectedKeys, VertexAttachmentModel attachment, float x, float y, int vertexIndex) {
        OrderedSet.OrderedSetIterator<AnimationKey> orderedSetIterator = selectedKeys.iterator();
        while (orderedSetIterator.hasNext()) {
            AnimationKey animationKey = orderedSetIterator.next();
            if (animationKey.timeline.targetAttachment != attachment) continue;
            UndoManager.record(animationKey.deformOffsets);
            animationKey.timeline.targetAttachment.weights.translateKeyVertex(animationKey, vertexIndex, x, y, attachment.slot.bone);
            EditorUi.adjustFlashTime = 0.1f;
        }
    }

    static {
    }
}

