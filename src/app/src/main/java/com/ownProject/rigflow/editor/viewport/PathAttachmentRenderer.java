package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.CubicBezierStepper;
import com.ownProject.rigflow.editor.geometry.EdgeLineThickness;
import com.ownProject.rigflow.editor.mesh.weights.PathDeleteVertexSelectionBox;
import com.ownProject.rigflow.editor.mesh.weights.PathNewSelectionBox;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.tool.PathConstraintPositionTool;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.tool.TransformSelectionBox;

public final class PathAttachmentRenderer extends VertexAttachmentRenderer {
    @Override
    public float pickVertex(int vertexIndex, Vector2 worldPoint, float bestDistance, VertexSelection transformState) {
        if (!(((PathAttachmentModel)this.vertexAttachmentModel).closed || vertexIndex != 0 && vertexIndex != this.vertexAttachmentModel.vertices.size - 2)) {
            return bestDistance;
        }
        Vector2 vertexPos = this.getVertexPositionA(vertexIndex);
        float distance = worldPoint.dst(vertexPos);
        if (distance < bestDistance) {
            if (transformState.vertexAttachmentModel != null && transformState.vertexIndex % 6 != 2 && vertexIndex % 6 == 2) {
                return bestDistance;
            }
            bestDistance = distance;
            transformState.vertexAttachmentModel = this.vertexAttachmentModel;
            transformState.vertexIndex = vertexIndex;
            transformState.edgeIndex = -1;
        }
        return bestDistance;
    }

    @Override
    public float pickEdge(int startIndex, int endIndex, Vector2 worldPoint, float maxDistance, Vector2 outNearestPoint) {
        EditorGlobals.bezierStepper.initFromVertices(this.worldVertices, startIndex, endIndex, 15);
        if (EditorGlobals.bezierStepper.distanceTo(worldPoint.x, worldPoint.y) > maxDistance * 2.0f) {
            return Float.MAX_VALUE;
        }
        EditorGlobals.bezierStepper.initFromVertices(this.worldVertices, startIndex, endIndex, 32);
        float targetY = worldPoint.y;
        float targetX = worldPoint.x;
        CubicBezierStepper stepper = EditorGlobals.bezierStepper;
        stepper.reset();
        float minDistance = Float.MAX_VALUE;
        float prevX = stepper.curX;
        float prevY = stepper.curY;
        while (stepper.hasNext()) {
            stepper.next();
            Vector2 nearestPoint = Intersector.nearestSegmentPoint(prevX, prevY, stepper.curX, stepper.curY, targetX, targetY, EditorGlobals.tempVec2B);
            prevY = nearestPoint.dst(targetX, targetY);
            if (prevY < minDistance) {
                minDistance = prevY;
                outNearestPoint.set(nearestPoint);
            }
            prevX = stepper.curX;
            prevY = stepper.curY;
        }
        float resultDistance = minDistance;
        return resultDistance > maxDistance ? Float.MAX_VALUE : resultDistance;
    }

    @Override
    protected void drawCurveEdge(int startIndex, int endIndex, Color color, int thickness) {
        EditorGlobals.bezierStepper.initFromVertices(this.worldVertices, startIndex, endIndex, 32);
        EditorGlobals.bezierStepper.reset();
        float prevX = EditorGlobals.bezierStepper.curX;
        float prevY = EditorGlobals.bezierStepper.curY;
        while (EditorGlobals.bezierStepper.hasNext()) {
            Vector2 nextPoint = EditorGlobals.bezierStepper.next();
            this.drawEdgeLine(prevX, prevY, nextPoint.x, nextPoint.y, color, thickness, false);
            prevX = nextPoint.x;
            prevY = nextPoint.y;
        }
    }

    @Override
    protected void drawHandles() {
        boolean isSelected = this.forceSelected || EditorGlobals.editor.isSelected(this.vertexAttachmentModel);
        if (!isSelected) {
            return;
        }
        SelectionBox selectionBox = EditorGlobals.editor.selectionMgr.selectionBox;
        float minFade = EditorGlobals.viewport.isEditingPathConstraint ? 0.0f : 0.45f;
        boolean brokenHandles = EditorGlobals.isShiftDown() || EditorGlobals.isAltDown() || selectionBox instanceof TransformSelectionBox && ((TransformSelectionBox)selectionBox).hasCustomOrigin;
        boolean isDraggingVertices = false;
        int hoveredVertexIndex = -1;
        if (this.vertexAttachmentModel == selectionBox.activeTarget && selectionBox instanceof PathDeleteVertexSelectionBox) {
            PathDeleteVertexSelectionBox vertexTool = (PathDeleteVertexSelectionBox)selectionBox;
            hoveredVertexIndex = vertexTool.deleteVertexIndex;
            isDraggingVertices = vertexTool.canDeleteSelection();
        }
        PathAttachmentModel pathAttachmentModel = (PathAttachmentModel)this.vertexAttachmentModel;
        boolean isClosed = pathAttachmentModel.closed;
        if (selectionBox instanceof PathNewSelectionBox && selectionBox.isDragging) {
            PathNewSelectionBox weightsEditModeWorldToScreenHelper = (PathNewSelectionBox)selectionBox;
            weightsEditModeWorldToScreenHelper.dragVertices.first();
            if (weightsEditModeWorldToScreenHelper.isDraggingNewHandle) {
                isClosed = true;
            }
        }
        float[] worldVerts = this.worldVertices;
        int lastCoordIndex = this.vertexAttachmentModel.worldVertices.size - 2;
        for (int j = 0; j <= lastCoordIndex; j += 2) {
            int handleMod = j % 6;
            if (handleMod == 2) continue;
            int knotIndex = j - handleMod + 2;
            boolean isHandleSelected = this.isVertexSelected(j) || this.isVertexSelected(knotIndex) || !brokenHandles && this.isVertexSelected(knotIndex + (handleMod == 0 ? 2 : -2));
            Color color;
            if (hoveredVertexIndex >= knotIndex - 2 && hoveredVertexIndex <= knotIndex + 2) {
                color = deleteEdgeColor;
            } else if (isDraggingVertices && isHandleSelected) {
                color = deleteEdgeColor;
            } else {
                if (EditorGlobals.viewport.hideSelection) continue;
                if (isHandleSelected) {
                    color = selectedHandleLineColor;
                } else if (EditorGlobals.editor.selectionMgr.selectedVertices.isEmpty()) {
                    color = normalHandleLineColor;
                } else {
                    color = dimHandleLineColor;
                }
            }
            color = EditorGlobals.tempColorWithAlpha(color, EditorGlobals.lerpViewportFade(minFade, 1.0f)).premultiplyAlpha();
            float knotX = worldVerts[knotIndex];
            float knotY = worldVerts[knotIndex + 1];
            float handleX = worldVerts[j];
            float handleY = worldVerts[j + 1];
            if (handleMod == 0) {
                if (j <= 2 && !pathAttachmentModel.closed) continue;
                this.drawEdgeLine(knotX, knotY, handleX, handleY, color, EdgeLineThickness.NORMAL, false);
                continue;
            }
            if (j >= lastCoordIndex && !isClosed) continue;
            this.drawEdgeLine(knotX, knotY, handleX, handleY, color, EdgeLineThickness.NORMAL, false);
        }
        if (!pathAttachmentModel.closed && this.vertexAttachmentModel.worldVertices.size >= 6) {
            Color color = EditorGlobals.tempColorWithAlpha(pathAttachmentModel.color, 0.4f).premultiplyAlpha();
            Vector2 endPoint = EditorGlobals.tempVec2(worldVerts[2], worldVerts[3]);
            Vector2 rayEnd = EditorGlobals.setTempVec2B(endPoint).sub(worldVerts[0], worldVerts[1]).nor().scl(-99999.0f * this.orthographicCamera.zoom).add(endPoint);
            this.drawEdgeLine(endPoint.x, endPoint.y, rayEnd.x, rayEnd.y, color, EdgeLineThickness.NORMAL, true);
            int coordCount = pathAttachmentModel.worldVertices.size;
            endPoint = EditorGlobals.tempVec2(worldVerts[coordCount - 4], worldVerts[coordCount - 3]);
            rayEnd = EditorGlobals.setTempVec2B(worldVerts[coordCount - 6], worldVerts[coordCount - 5]).sub(endPoint).nor().scl(-99999.0f * this.orthographicCamera.zoom).add(endPoint);
            this.drawEdgeLine(endPoint.x, endPoint.y, rayEnd.x, rayEnd.y, color, EdgeLineThickness.NORMAL, true);
        }
    }

    @Override
    public void draw(boolean hullOnly) {
        if (EditorGlobals.viewport.isSecondaryViewport) {
            return;
        }
        super.draw(hullOnly);
        PathAttachmentModel path = (PathAttachmentModel)this.vertexAttachmentModel;
        if (EditorGlobals.editor.isSelected(path)) {
            if (!EditorGlobals.editor.selectionMgr.selectedVertices.notEmpty()) {
                float zoomScale = this.orthographicCamera.zoom * EditorGlobals.editor.uiScale;
                Drawable markerDrawable = EditorGlobals.viewport.toolHandleRenderer.editorPathConstraintDrawable;
                float markerWidth = markerDrawable.getMinWidth() / Math.max(1.0f, zoomScale);
                float markerHeight = markerDrawable.getMinHeight() / markerDrawable.getMinWidth() * markerWidth;
                float markerOffsetX = -10.0f / Math.max(1.0f, zoomScale);
                SlotModel pathSlot = path.slot;
                Array<PathConstraintModel> pathConstraints = pathSlot.skeleton.pathConstraints;
                int constraintCount = pathConstraints.size;
                for (int j = 0; j < constraintCount; ++j) {
                    PathConstraintModel pathConstraintModel = pathConstraints.get(j);
                    if (pathConstraintModel.targetSlot != pathSlot || !path.hasEnoughVertices()) continue;
                    float[] posAndAngle = path.computePositionAt(pathConstraintModel.getPosition(), pathConstraintModel.positionMode, true);
                    if (EditorGlobals.editor.selectionMgr.selectionBox instanceof PathConstraintPositionTool && ((PathConstraintPositionTool)EditorGlobals.editor.selectionMgr.selectionBox).pathConstraintModel == pathConstraintModel) {
                        this.lineRenderer.setColor(Color.WHITE);
                    } else {
                        this.lineRenderer.setColor(pathConstraintModel.getDisplayColor(path));
                    }
                    Matrix4 projectionMatrix = this.lineRenderer.getProjectionMatrix();
                    EditorGlobals.tempMatrix4.set(projectionMatrix);
                    projectionMatrix.translate(posAndAngle[0], posAndAngle[1], 0.0f);
                    projectionMatrix.scl(zoomScale, zoomScale, 1.0f);
                    projectionMatrix.rotate(0.0f, 0.0f, 1.0f, posAndAngle[2]);
                    this.lineRenderer.begin();
                    markerDrawable.draw(this.lineRenderer, markerOffsetX, -markerHeight / 2.0f, markerWidth, markerHeight);
                    this.lineRenderer.end();
                    this.lineRenderer.setProjectionMatrix(EditorGlobals.tempMatrix4);
                }
            }
        }
    }
}

