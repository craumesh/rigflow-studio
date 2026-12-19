package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.Pools;
import com.badlogic.gdx.utils.ShortArray;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.action.DeferredAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.PolygonGeometry;
import com.ownProject.rigflow.editor.geometry.PolygonTriangulator;
import com.ownProject.rigflow.editor.mesh.MeshEditMode;
import com.ownProject.rigflow.editor.mesh.MeshVertexSnapshot;
import com.ownProject.rigflow.editor.mesh.SyncMeshDeferredAction;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.model.WeightVertex;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class TranslateSelectionBox extends TransformSelectionBox {
    private final DeferredAction deferredAction;
    private boolean isXAxisActive;
    private boolean isYAxisActive;
    private MeshVertexSnapshot startSnapshot;
    private final ShortArray startTriangles = new ShortArray();
    private WeightVertex startWeights;
    private final MeshVertexSnapshot rollbackSnapshot = new MeshVertexSnapshot();
    private UvBoundarySnapHelper uvBoundaryHelper = new UvBoundarySnapHelper(this);
    private final Vector2 dragDelta = new Vector2();
    public Array<Vector2> snapBoundaryLines = new Array<>();
    private final Vector2 anchorPos = new Vector2();
    private final Vector2 prevMousePos = new Vector2();
    private final Vector2 clampedUvDelta = new Vector2();
    private final Vector2 targetVertexPos = new Vector2();
    private final Vector2 clampedVertexPos = new Vector2();
    private final Vector2 weightedDelta = new Vector2();
    private final Vector2 minAllowedDelta = new Vector2();
    private final Vector2 localDragStart = new Vector2();
    private final Vector2 desiredVertexPos = new Vector2();
    private final Vector2 barycentricCoord = new Vector2();
    private final Vector2 triPosA = new Vector2();
    private final Vector2 triPosB = new Vector2();
    private final Vector2 triPosC = new Vector2();
    private final Vector2 triUvA = new Vector2();
    private final Vector2 triUvB = new Vector2();
    private final Vector2 triUvC = new Vector2();
    private final Vector2 computedUv = new Vector2();
    private final IntArray vertexTriangleIndices = new IntArray();
    private final Drawable translateCursor = EditorGlobals.skin.getDrawable("cursor-translate");
    private final Drawable translateDisabledCursor = EditorGlobals.skin.newDrawable("cursor-translate", EditorUi.cursorTintColor);

    public TranslateSelectionBox(MeshAttachmentModel mesh) {
        super(TransformToolType.OTHER, MeshAttachmentModel.class);
        this.deferredAction = new SyncMeshDeferredAction(true, mesh);
    }

    @Override
    public void render() {
        if (!EditorGlobals.editor.selectionMgr.selectedVertices.notEmpty()) {
            return;
        }
        boolean isDeformed = MeshEditMode.meshEditDialog.isEditingDeformed();
        AxisSpace axisSpace = isDeformed ? EditorGlobals.prefs.axisType : AxisSpace.world;
        float axisAngleX = ((MeshAttachmentModel)this.activeTarget).getAxisAngleX(axisSpace);
        float axisAngleY = ((MeshAttachmentModel)this.activeTarget).getAxisAngleY(axisSpace);
        EditorGlobals.viewport.toolHandleRenderer.drawTranslateHandles(this.origin.x, this.origin.y, axisAngleX, axisAngleY, this.isXAxisActive, this.isYAxisActive);
    }

    @Override
    public boolean tap(float x, float y, int count, int button) {
        if (count >= 2) {
            MeshEditMode meshEditMode = (MeshEditMode)EditorGlobals.editor.selectionMgr;
            ((MeshEditMode)EditorGlobals.editor.selectionMgr).deleteSelectionBox.activeTarget = this.activeTarget;
            if (this.hasHoveredVertex()) {
                MeshEditMode.meshEditDialog.deleteSelectedVertices();
                return true;
            }
            if (this.hasHoveredEdge()) {
                meshEditMode.deleteSelectionBox.removeEdge(this.hoveredEdgeIndex);
                UndoManager.commitGroup();
                return true;
            }
            if (count > 2) {
                return true;
            }
        }
        return super.tap(x, y, count, button);
    }

    @Override
    public boolean onDragStart() {
        if (!super.onDragStart()) {
            return false;
        }
        UndoManager.beginGroup();
        UndoManager.record(this.deferredAction);
        MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)this.activeTarget;
        UndoManager.record(meshAttachmentModel.vertices);
        UndoManager.record(meshAttachmentModel.regionUvs);
        UndoManager.record(meshAttachmentModel.weights.weights);
        this.startSnapshot = meshAttachmentModel.createVertexSnapshot();
        this.startTriangles.size = 0;
        this.startTriangles.addAll(meshAttachmentModel.triangles);
        this.startWeights = new WeightVertex(meshAttachmentModel.weights, (VertexAttachmentModel)this.activeTarget, meshAttachmentModel.getActiveSkeleton());
        this.prevMousePos.set(this.dragStart);
        this.anchorPos.set(this.dragStart);
        Pools.freeAll(this.snapBoundaryLines, true);
        this.snapBoundaryLines.clear();
        this.vertexTriangleIndices.size = 0;
        float[] startVertices = this.startSnapshot.vertices.items;
        short[] triangles = this.startTriangles.items;
        int dragVertexCount = this.dragVertices.size;
        for (int j = 0; j < dragVertexCount; ++j) {
            int vertexIndex = this.dragVertices.get(j).vertexIndex;
            this.targetVertexPos.set(startVertices[vertexIndex], startVertices[vertexIndex + 1]).add(this.weightedDelta);
            int bestTriangleIndex = -1;
            float bestTriangleArea = 0.0f;
            int triangleCount = this.startTriangles.size;
            for (int k = 0; k < triangleCount; k += 3) {
                int triIndexA = triangles[k] << 1;
                int triIndexB = triangles[k + 1] << 1;
                int triIndexC = triangles[k + 2] << 1;
                if (triIndexA != vertexIndex && triIndexB != vertexIndex && triIndexC != vertexIndex) continue;
                this.triPosA.set(startVertices[triIndexA], startVertices[triIndexA + 1]);
                this.triPosB.set(startVertices[triIndexB], startVertices[triIndexB + 1]);
                this.triPosC.set(startVertices[triIndexC], startVertices[triIndexC + 1]);
                float area = PolygonTriangulator.triangleArea(this.triPosA.x, this.triPosA.y, this.triPosB.x, this.triPosB.y, this.triPosC.x, this.triPosC.y);
                if (bestTriangleIndex != -1 && !(area > bestTriangleArea)) continue;
                bestTriangleIndex = k;
                bestTriangleArea = area;
            }
            this.vertexTriangleIndices.add(bestTriangleIndex);
        }
        return true;
    }

    @Override
    public void onDrag(Vector2 worldPos) {
        VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)this.activeTarget;
        this.rollbackSnapshot.capture(vertexAttachmentModel);
        boolean isDeformed = MeshEditMode.meshEditDialog.isEditingDeformed();
        AxisSpace dragAxisSpace = isDeformed ? EditorGlobals.prefs.axisType : AxisSpace.world;
        Vector2 deltaVec = this.dragDelta.set(this.anchorPos).sub(worldPos);
        Vector2 localDelta;
        MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)this.activeTarget;
        if (dragAxisSpace == AxisSpace.local) {
            Vector2 localPos = meshAttachmentModel.toLocal(EditorGlobals.setTempVec2A(worldPos));
            Vector2 anchorLocal = meshAttachmentModel.toLocal(EditorGlobals.setTempVec2B(this.anchorPos));
            meshAttachmentModel.worldToLocalCenter(localPos);
            meshAttachmentModel.worldToLocalCenter(anchorLocal);
            if (this.isYAxisActive) {
                localPos.x = 0.0f;
                anchorLocal.x = 0.0f;
            }
            if (this.isXAxisActive) {
                localPos.y = 0.0f;
                anchorLocal.y = 0.0f;
            }
            meshAttachmentModel.localToWorldCenter(localPos);
            meshAttachmentModel.localToWorldCenter(anchorLocal);
            localDelta = deltaVec.set(localPos).sub(anchorLocal);
        } else if (dragAxisSpace == AxisSpace.world) {
            if (this.isYAxisActive) {
                worldPos.x = 0.0f;
                this.anchorPos.x = 0.0f;
            }
            if (this.isXAxisActive) {
                worldPos.y = 0.0f;
                this.anchorPos.y = 0.0f;
            }
            Vector2 localPos = meshAttachmentModel.toLocal(EditorGlobals.setTempVec2A(worldPos));
            Vector2 anchorLocal = meshAttachmentModel.toLocal(EditorGlobals.setTempVec2B(this.anchorPos));
            localDelta = deltaVec.set(localPos).sub(anchorLocal);
            meshAttachmentModel.toWorld(localDelta).sub(meshAttachmentModel.toWorld(EditorGlobals.setTempVec2C(0.0f, 0.0f)));
        } else {
            Vector2 localPos = Editor.worldToLocal(meshAttachmentModel.slot.bone, EditorGlobals.setTempVec2A(worldPos));
            Vector2 anchorLocal = Editor.worldToLocal(meshAttachmentModel.slot.bone, EditorGlobals.setTempVec2B(this.anchorPos));
            if (this.isYAxisActive) {
                localPos.x = 0.0f;
                anchorLocal.x = 0.0f;
            }
            if (this.isXAxisActive) {
                localPos.y = 0.0f;
                anchorLocal.y = 0.0f;
            }
            Editor.localToWorld(meshAttachmentModel.slot.bone, localPos);
            Editor.localToWorld(meshAttachmentModel.slot.bone, anchorLocal);
            meshAttachmentModel.toLocal(localPos);
            meshAttachmentModel.toLocal(anchorLocal);
            localDelta = deltaVec.set(localPos).sub(anchorLocal);
        }
        if (isDeformed) {
            boolean isValidDeform = true;
            Pools.freeAll(this.snapBoundaryLines, true);
            this.snapBoundaryLines.clear();
            Vector2 localCursor = meshAttachmentModel.toLocal(worldPos);
            AxisSpace axisSpace = EditorGlobals.prefs.axisType;
            float[] startUvs = this.startSnapshot.regionUvs.items;
            float[] startVertices = this.startSnapshot.vertices.items;
            short[] triangles = this.startTriangles.items;
            WeightVertex initialWeights = this.startWeights;
            this.minAllowedDelta.set(0.0f, 0.0f);
            meshAttachmentModel.toLocal(this.localDragStart.set(this.dragStart));
            int vertexCount = this.dragVertices.size;
            int vertexIndex;
            int triangleIndex;
            for (int j = 0; j < vertexCount; ++j) {
                VertexSelection vertexState = this.dragVertices.get(j);
                vertexIndex = vertexState.vertexIndex;
                float weight = Math.max(vertexState.weight, 1.0E-4f);
                if (axisSpace == AxisSpace.world) {
                    meshAttachmentModel.toLocal(meshAttachmentModel.toWorld(this.weightedDelta.set(0.0f, 0.0f)).add(localDelta.x * weight, localDelta.y * weight));
                } else {
                    this.weightedDelta.set(localDelta.x * weight, localDelta.y * weight);
                }
                this.targetVertexPos.set(startVertices[vertexIndex], startVertices[vertexIndex + 1]).add(this.weightedDelta);
                triangleIndex = this.vertexTriangleIndices.get(j);
                if (triangleIndex == -1) {
                    EditorGlobals.ui.showToast(EditorGlobals.localize("Vertices outside the hull cannot be moved when Deformed is checked."));
                    isValidDeform = false;
                    break;
                }
                int triIndexA = triangles[triangleIndex] << 1;
                int triIndexB = triangles[triangleIndex + 1] << 1;
                int triIndexC = triangles[triangleIndex + 2] << 1;
                if (triIndexA != vertexIndex && triIndexB != vertexIndex && triIndexC != vertexIndex) continue;
                this.triPosA.set(startVertices[triIndexA], startVertices[triIndexA + 1]);
                this.triPosB.set(startVertices[triIndexB], startVertices[triIndexB + 1]);
                this.triPosC.set(startVertices[triIndexC], startVertices[triIndexC + 1]);
                this.triUvA.set(startUvs[triIndexA], startUvs[triIndexA + 1]);
                this.triUvB.set(startUvs[triIndexB], startUvs[triIndexB + 1]);
                this.triUvC.set(startUvs[triIndexC], startUvs[triIndexC + 1]);
                this.clampedVertexPos.set(this.targetVertexPos);
                this.desiredVertexPos.set(startVertices[vertexIndex], startVertices[vertexIndex + 1]).sub(this.localDragStart).add(localCursor);
                Vector2 uvC = this.triUvC;
                Vector2 uvB = this.triUvB;
                Vector2 uvA = this.triUvA;
                Vector2 posC = this.triPosC;
                Vector2 posB = this.triPosB;
                Vector2 posA = this.triPosA;
                Vector2 clampedVertexPos = this.clampedVertexPos;
                Vector2 desiredVertexPos = this.desiredVertexPos;
                UvBoundarySnapHelper boundaryHelper = this.uvBoundaryHelper;
                boolean isClamped;
                if (!boundaryHelper.findIsoLines(clampedVertexPos, posA, posB, posC, uvA.x, uvB.x, uvC.x, boundaryHelper.uZeroLineStart, boundaryHelper.uZeroLineEnd, boundaryHelper.uOneLineStart, boundaryHelper.uOneLineEnd)) {
                    isClamped = false;
                } else if (!boundaryHelper.findIsoLines(clampedVertexPos, posA, posB, posC, uvA.y, uvB.y, uvC.y, boundaryHelper.vZeroLineStart, boundaryHelper.vZeroLineEnd, boundaryHelper.vOneLineStart, boundaryHelper.vOneLineEnd)) {
                    isClamped = false;
                } else if (!Intersector.intersectLines(boundaryHelper.uZeroLineStart, boundaryHelper.uZeroLineEnd, boundaryHelper.vZeroLineStart, boundaryHelper.vZeroLineEnd, boundaryHelper.quadCorner00)) {
                    isClamped = false;
                } else if (!Intersector.intersectLines(boundaryHelper.uOneLineStart, boundaryHelper.uOneLineEnd, boundaryHelper.vZeroLineStart, boundaryHelper.vZeroLineEnd, boundaryHelper.quadCorner10)) {
                    isClamped = false;
                } else if (!Intersector.intersectLines(boundaryHelper.uOneLineStart, boundaryHelper.uOneLineEnd, boundaryHelper.vOneLineStart, boundaryHelper.vOneLineEnd, boundaryHelper.quadCorner11)) {
                    isClamped = false;
                } else if (!Intersector.intersectLines(boundaryHelper.uZeroLineStart, boundaryHelper.uZeroLineEnd, boundaryHelper.vOneLineStart, boundaryHelper.vOneLineEnd, boundaryHelper.quadCorner01)) {
                    isClamped = false;
                } else {
                    boundaryHelper.quadVertices[0] = boundaryHelper.quadCorner00.x;
                    boundaryHelper.quadVertices[1] = boundaryHelper.quadCorner00.y;
                    boundaryHelper.quadVertices[2] = boundaryHelper.quadCorner10.x;
                    boundaryHelper.quadVertices[3] = boundaryHelper.quadCorner10.y;
                    boundaryHelper.quadVertices[4] = boundaryHelper.quadCorner11.x;
                    boundaryHelper.quadVertices[5] = boundaryHelper.quadCorner11.y;
                    boundaryHelper.quadVertices[6] = boundaryHelper.quadCorner01.x;
                    boundaryHelper.quadVertices[7] = boundaryHelper.quadCorner01.y;
                    PolygonTriangulator.toBarycoord(clampedVertexPos, posA, posB, posC, boundaryHelper.barycentric);
                    if (!PolygonGeometry.isPointInPolygon(boundaryHelper.quadVertices, 8, clampedVertexPos.x, clampedVertexPos.y, false)) {
                        float distBottom = Intersector.distanceSegmentPoint(boundaryHelper.quadCorner00, boundaryHelper.quadCorner10, desiredVertexPos);
                        float distRight = Intersector.distanceSegmentPoint(boundaryHelper.quadCorner10, boundaryHelper.quadCorner11, desiredVertexPos);
                        float distTop = Intersector.distanceSegmentPoint(boundaryHelper.quadCorner11, boundaryHelper.quadCorner01, desiredVertexPos);
                        float distLeft = Intersector.distanceSegmentPoint(boundaryHelper.quadCorner01, boundaryHelper.quadCorner00, desiredVertexPos);
                        distLeft = Math.min(distBottom, Math.min(distRight, Math.min(distTop, distLeft)));
                        if (distLeft == distBottom) {
                            Intersector.nearestSegmentPoint(boundaryHelper.quadCorner00, boundaryHelper.quadCorner10, desiredVertexPos, boundaryHelper.nearestPoint);
                        } else if (distLeft == distRight) {
                            Intersector.nearestSegmentPoint(boundaryHelper.quadCorner10, boundaryHelper.quadCorner11, desiredVertexPos, boundaryHelper.nearestPoint);
                        } else if (distLeft == distTop) {
                            Intersector.nearestSegmentPoint(boundaryHelper.quadCorner11, boundaryHelper.quadCorner01, desiredVertexPos, boundaryHelper.nearestPoint);
                        } else {
                            Intersector.nearestSegmentPoint(boundaryHelper.quadCorner01, boundaryHelper.quadCorner00, desiredVertexPos, boundaryHelper.nearestPoint);
                        }
                        if (!PolygonGeometry.isPointInPolygon(boundaryHelper.quadVertices, 8, boundaryHelper.nearestPoint.x, boundaryHelper.nearestPoint.y, false)) {
                            boundaryHelper.nearestPoint.add(EditorGlobals.setTempVec2A(boundaryHelper.nearestPoint).sub(clampedVertexPos).nor().scl(1.0E-4f));
                        }
                        clampedVertexPos.set(boundaryHelper.nearestPoint);
                    }
                    boundaryHelper.addCircleIntersections(boundaryHelper.quadCorner00, boundaryHelper.quadCorner10, clampedVertexPos);
                    boundaryHelper.addCircleIntersections(boundaryHelper.quadCorner10, boundaryHelper.quadCorner11, clampedVertexPos);
                    boundaryHelper.addCircleIntersections(boundaryHelper.quadCorner11, boundaryHelper.quadCorner01, clampedVertexPos);
                    boundaryHelper.addCircleIntersections(boundaryHelper.quadCorner01, boundaryHelper.quadCorner00, clampedVertexPos);
                    isClamped = true;
                }
                if (!isClamped) {
                    isValidDeform = false;
                    break;
                }
                if ((this.isXAxisActive || this.isYAxisActive) && !this.targetVertexPos.equals(this.clampedVertexPos)) {
                    isValidDeform = false;
                    break;
                }
                Vector2 clampedDelta = this.clampedVertexPos.sub(startVertices[vertexIndex], startVertices[vertexIndex + 1]);
                clampedDelta.x /= weight;
                clampedDelta.y /= weight;
                if (j == 0) {
                    this.minAllowedDelta.set(clampedDelta);
                    continue;
                }
                if ((clampedDelta.x < 0.0f ? -1 : 1) != (this.minAllowedDelta.x < 0.0f ? -1 : 1)) {
                    this.minAllowedDelta.x = 0.0f;
                }
                if ((clampedDelta.y < 0.0f ? -1 : 1) != (this.minAllowedDelta.y < 0.0f ? -1 : 1)) {
                    this.minAllowedDelta.y = 0.0f;
                }
                if (Math.abs(clampedDelta.x) < Math.abs(this.minAllowedDelta.x)) {
                    this.minAllowedDelta.x = clampedDelta.x;
                }
                if (!(Math.abs(clampedDelta.y) < Math.abs(this.minAllowedDelta.y))) continue;
                this.minAllowedDelta.y = clampedDelta.y;
            }
            if (isValidDeform) {
                float[] meshVertices = meshAttachmentModel.vertices.items;
                float[] meshUvs = meshAttachmentModel.regionUvs.items;
                vertexIndex = this.dragVertices.size;
                for (int j = 0; j < vertexIndex; ++j) {
                    VertexSelection transformState = this.dragVertices.get(j);
                    triangleIndex = transformState.vertexIndex;
                    float applyWeight = Math.max(transformState.weight, 1.0E-4f);
                    float moveX = this.minAllowedDelta.x * applyWeight;
                    float moveY = this.minAllowedDelta.y * applyWeight;
                    FloatArray boneLocalPositions = meshAttachmentModel.weights.weights.get(triangleIndex / 2).boneLocalPositions;
                    boneLocalPositions.size = 0;
                    boneLocalPositions.addAll(initialWeights.weights.get(triangleIndex / 2).boneLocalPositions);
                    meshAttachmentModel.moveVertex(triangleIndex, moveX, moveY);
                    float newX = startVertices[triangleIndex] + moveX;
                    moveY = startVertices[triangleIndex + 1] + moveY;
                    meshVertices[triangleIndex] = newX;
                    meshVertices[triangleIndex + 1] = moveY;
                    int triIdx = this.vertexTriangleIndices.get(j);
                    int vertA = triangles[triIdx] << 1;
                    int vertB = triangles[triIdx + 1] << 1;
                    triIdx = triangles[triIdx + 2] << 1;
                    this.triPosA.set(startVertices[vertA], startVertices[vertA + 1]);
                    this.triPosB.set(startVertices[vertB], startVertices[vertB + 1]);
                    this.triPosC.set(startVertices[triIdx], startVertices[triIdx + 1]);
                    this.triUvA.set(startUvs[vertA], startUvs[vertA + 1]);
                    this.triUvB.set(startUvs[vertB], startUvs[vertB + 1]);
                    this.triUvC.set(startUvs[triIdx], startUvs[triIdx + 1]);
                    PolygonTriangulator.toBarycoord(this.clampedVertexPos.set(newX, moveY), this.triPosA, this.triPosB, this.triPosC, this.barycentricCoord);
                    PolygonTriangulator.fromBarycoord(this.barycentricCoord, this.triUvA, this.triUvB, this.triUvC, this.computedUv);
                    if (Float.isNaN(this.computedUv.x) || Float.isNaN(this.computedUv.y)) {
                        isValidDeform = false;
                        break;
                    }
                    if (this.computedUv.x < -1.0E-4 || this.computedUv.x > 1.0001) {
                        isValidDeform = false;
                        break;
                    }
                    if (this.computedUv.y < -1.0E-4 || this.computedUv.y > 1.0001) {
                        isValidDeform = false;
                        break;
                    }
                    meshUvs[triangleIndex] = MathUtils.clamp(this.computedUv.x, 0.0f, 1.0f);
                    meshUvs[triangleIndex + 1] = MathUtils.clamp(this.computedUv.y, 0.0f, 1.0f);
                }
            }
            if (!isValidDeform || !meshAttachmentModel.triangulate()) {
                this.rollbackSnapshot.restore(vertexAttachmentModel);
                Pools.freeAll(this.snapBoundaryLines, true);
                this.snapBoundaryLines.clear();
            }
        } else {
            Vector2 appliedDelta = localDelta;
            float[] floatArray = this.startSnapshot.regionUvs.items;
            float uvDeltaX = appliedDelta.x / meshAttachmentModel.getImageWidth();
            float uvDeltaY = appliedDelta.y / meshAttachmentModel.getImageHeight();
            float minDeltaU = Integer.MAX_VALUE;
            float minDeltaV = Integer.MAX_VALUE;
            float maxDeltaU = Integer.MIN_VALUE;
            float maxDeltaV = Integer.MIN_VALUE;
            int uvVertexCount = this.dragVertices.size;
            int idx;
            VertexSelection uvState;
            for (idx = 0; idx < uvVertexCount; ++idx) {
                uvState = this.dragVertices.get(idx);
                float origU = floatArray[uvState.vertexIndex];
                float origV = floatArray[uvState.vertexIndex + 1];
                float clampedU = MathUtils.clamp(origU + uvDeltaX * uvState.weight, 0.0f, 1.0f);
                float clampedV = MathUtils.clamp(origV - uvDeltaY * uvState.weight, 0.0f, 1.0f);
                minDeltaU = Math.min(minDeltaU, (clampedU - origU) / uvState.weight);
                maxDeltaU = Math.max(maxDeltaU, (clampedU - origU) / uvState.weight);
                minDeltaV = Math.min(minDeltaV, (clampedV - origV) / uvState.weight);
                maxDeltaV = Math.max(maxDeltaV, (clampedV - origV) / uvState.weight);
            }
            if (minDeltaU != 2.1474836E9f) {
                uvDeltaX = uvDeltaX > 0.0f ? Math.min(uvDeltaX, minDeltaU) : Math.max(uvDeltaX, maxDeltaU);
                uvDeltaY = uvDeltaY > 0.0f ? Math.min(uvDeltaY, maxDeltaV) : Math.max(uvDeltaY, minDeltaV);
                uvVertexCount = this.dragVertices.size;
                for (idx = 0; idx < uvVertexCount; ++idx) {
                    uvState = this.dragVertices.get(idx);
                    int uvIndex = uvState.vertexIndex;
                    meshAttachmentModel.regionUvs.set(uvIndex, MathUtils.clamp(floatArray[uvIndex] + uvDeltaX * uvState.weight, 0.0f, 1.0f));
                    meshAttachmentModel.regionUvs.set(uvIndex + 1, MathUtils.clamp(floatArray[uvIndex + 1] + uvDeltaY * uvState.weight, 0.0f, 1.0f));
                }
                this.clampedUvDelta.set(appliedDelta);
                this.clampedUvDelta.x = uvDeltaX * meshAttachmentModel.getImageWidth();
                this.clampedUvDelta.y = -uvDeltaY * meshAttachmentModel.getImageHeight();
                appliedDelta = this.clampedUvDelta;
            }
            if (!meshAttachmentModel.triangulate()) {
                this.rollbackSnapshot.restore(vertexAttachmentModel);
                this.anchorPos.add(worldPos).sub(this.prevMousePos);
            } else {
                this.anchorPos.add(localDelta).sub(appliedDelta);
            }
            this.prevMousePos.set(worldPos);
        }
        this.isDragging = false;
        this.onSelectionCleared();
        this.isDragging = true;
    }

    @Override
    public boolean nudge(float x, float y, boolean shouldUpdateToolbar) {
        if (this.activeTarget == null) {
            return false;
        }
        this.isXAxisActive = false;
        this.isYAxisActive = false;
        AxisSpace axisSpace = EditorGlobals.prefs.axisType;
        Vector2 nudgeOffset = EditorGlobals.tempVec2(x, y);
        MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)this.activeTarget;
        if (x != 0.0f) {
            EditorGlobals.rotateVector(nudgeOffset, meshAttachmentModel.getAxisAngleX(axisSpace));
        } else {
            EditorGlobals.rotateVector(nudgeOffset, meshAttachmentModel.getAxisAngleY(axisSpace) - 90.0f);
        }
        meshAttachmentModel.toWorld(this.dragStart.set(0.0f, 0.0f));
        this.captureDragItems();
        this.onDragStart();
        this.onDrag(new Vector2().set(this.dragStart).add(nudgeOffset));
        if (shouldUpdateToolbar) {
            EditorGlobals.ui.updateToolbar();
        }
        return true;
    }

    @Override
    public void onMouseMoved(Vector2 worldPos, boolean isOffscreen) {
        if (EditorGlobals.editor.selectionMgr.selectedVertices.notEmpty()) {
            boolean isDeformed = MeshEditMode.meshEditDialog.isEditingDeformed();
            AxisSpace axisSpace = isDeformed ? EditorGlobals.prefs.axisType : AxisSpace.world;
            float axisAngleX = ((MeshAttachmentModel)this.activeTarget).getAxisAngleX(axisSpace);
            float axisAngleY = ((MeshAttachmentModel)this.activeTarget).getAxisAngleY(axisSpace);
            float pixelScale = EditorGlobals.viewport.camera.zoom * EditorGlobals.editor.uiScale;
            AxisHandleHelper.Axis hit = AxisHandleHelper.hitTest(worldPos.x, worldPos.y, this.origin.x, this.origin.y, axisAngleX, axisAngleY, pixelScale);
            this.isXAxisActive = hit == AxisHandleHelper.Axis.X;
            this.isYAxisActive = hit == AxisHandleHelper.Axis.Y;
        } else {
            this.isXAxisActive = false;
            this.isYAxisActive = false;
        }
        if (!this.hasHoveredVertex()) {
            if (!EditorGlobals.editor.selectionMgr.selectedVertices.notEmpty()) {
                this.cursor = this.translateDisabledCursor;
                return;
            }
        }
        this.cursor = this.translateCursor;
    }

    @Override
    public boolean isOverHandle() {
        if (this.activeTarget == null) {
            this.isXAxisActive = false;
            this.isYAxisActive = false;
        }
        return this.isXAxisActive || this.isYAxisActive || super.isOverHandle();
    }
}

