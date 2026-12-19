package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.runtime.constraint.PositionMode;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.viewport.PathAttachmentRenderer;

public final class PathConstraintPositionTool extends SelectionBox {
    public PathAttachmentModel pathAttachmentModel;
    public PathConstraintModel pathConstraintModel;

    public PathConstraintPositionTool() {
        super(TransformToolType.OTHER, PathAttachmentModel.class);
    }

    @Override
    public boolean onDragStart() {
        EditorGlobals.viewport.isEditingPathConstraint = true;
        UndoManager.record(this.pathConstraintModel);
        return true;
    }

    @Override
    public void stopDragging() {
        boolean wasDragging = this.isDragging;
        super.stopDragging();
        EditorGlobals.viewport.isEditingPathConstraint = false;
        if (wasDragging) {
            AnimationKeyStateManager.autoKeyChanges();
        }
    }

    @Override
    public void onDrag(Vector2 worldPos) {
        float pathLength = this.pathAttachmentModel.getTotalLength();
        PathAttachmentRenderer pathHelper = EditorGlobals.viewport.pathRenderer;
        pathHelper.setAttachment(this.pathAttachmentModel);
        int bestStart = -1;
        int bestEnd = -1;
        float bestDist = Integer.MAX_VALUE;
        int vertexCount = this.pathAttachmentModel.worldVertices.size;
        float[] vertices = this.pathAttachmentModel.worldVertices.items;
        int curveEnd = this.pathAttachmentModel.worldVertices.size - 6;
        int curveStart;
        float dist;
        for (curveStart = 2; curveStart < curveEnd; curveStart += 6) {
            int segmentStart = curveStart;
            int segmentEnd = curveStart + 6;
            dist = pathHelper.pickEdge(segmentStart, segmentEnd, worldPos, bestDist, EditorGlobals.tempVec2A);
            if (!(dist < bestDist)) continue;
            bestDist = dist;
            bestStart = segmentStart;
            bestEnd = segmentEnd;
        }
        if (this.pathAttachmentModel.closed) {
            float closingDist = pathHelper.pickEdge(vertexCount - 4, 2, worldPos, bestDist, EditorGlobals.tempVec2A);
            if (closingDist < bestDist) {
                bestDist = closingDist;
                bestStart = vertexCount - 4;
                bestEnd = 2;
            }
        }
        if (!this.pathAttachmentModel.closed) {
            float extension = -1.0f;
            Vector2 endPoint = EditorGlobals.tempVec2(vertices[2], vertices[3]);
            Vector2 farPoint = EditorGlobals.setTempVec2B(endPoint).sub(vertices[0], vertices[1]).scl(-999999.0f).add(endPoint);
            Vector2 projected = Intersector.nearestSegmentPoint(endPoint, farPoint, worldPos, EditorGlobals.tempVec2C);
            dist = projected.dst(worldPos);
            if (dist < bestDist) {
                bestDist = dist;
                extension = endPoint.dst(projected);
                bestStart = -2;
            }
            endPoint = EditorGlobals.tempVec2(vertices[vertexCount - 4], vertices[vertexCount - 3]);
            farPoint = EditorGlobals.setTempVec2B(vertices[vertexCount - 6], vertices[vertexCount - 5]).sub(endPoint).scl(-999999.0f).add(endPoint);
            projected = Intersector.nearestSegmentPoint(endPoint, farPoint, worldPos, EditorGlobals.tempVec2C);
            dist = projected.dst(worldPos);
            if (dist < bestDist) {
                extension = endPoint.dst(projected);
                if (this.pathConstraintModel.positionMode == PositionMode.percent) {
                    this.pathConstraintModel.setPosition(1.0f + extension / pathLength);
                } else {
                    this.pathConstraintModel.setPosition(pathLength + extension);
                }
                EditorGlobals.tree.syncSelectionState();
                return;
            }
            if (bestStart == -2) {
                if (this.pathConstraintModel.positionMode == PositionMode.percent) {
                    this.pathConstraintModel.setPosition(-extension / pathLength);
                } else {
                    this.pathConstraintModel.setPosition(-extension);
                }
                EditorGlobals.tree.syncSelectionState();
                return;
            }
        }
        if (bestStart == -1) {
            return;
        }
        curveStart = bestStart;
        curveEnd = bestEnd;
        EditorGlobals.bezierStepper.initFromVertices(vertices, curveStart, curveEnd, 256);
        float curveT = EditorGlobals.bezierStepper.findNearestT(worldPos.x, worldPos.y);
        float[] lengths;
        if (EditorGlobals.editor.animateMode) {
            this.pathAttachmentModel.getTotalLength();
            lengths = this.pathAttachmentModel.computedLengths;
        } else {
            lengths = this.pathAttachmentModel.lengths;
        }
        int curveIndex = (curveStart - 2) / 6;
        float position = curveIndex == 0 ? lengths[curveIndex] * curveT : lengths[curveIndex - 1] + (lengths[curveIndex] - lengths[curveIndex - 1]) * curveT;
        if (this.pathConstraintModel.positionMode == PositionMode.percent) {
            this.pathConstraintModel.setPosition(position / pathLength);
        } else {
            this.pathConstraintModel.setPosition(position);
        }
        EditorGlobals.tree.syncSelectionState();
    }

    @Override
    public boolean isOverHandle() {
        return true;
    }
}

