package com.ownProject.rigflow.editor.mesh;

import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.ownProject.rigflow.editor.action.DeferredAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.weights.MeshOrientationSnapshot;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class MeshNewHullSelectionBox extends MeshEditSelectionBox {
    private SelectionBox selectionBoxToRestore;
    private DeferredAction syncAction;
    private Vector2 imageOrigin = new Vector2();
    private boolean isInvalidWarningShown;
    private Vector2 lastDragPosition = new Vector2();
    private int draggedVertex = -1;
    private MeshOrientationSnapshot triangleMetrics;

    public MeshNewHullSelectionBox(MeshAttachmentModel mesh) {
        super(mesh);
        this.alwaysAwaitDrag = false;
        this.syncAction = new DeferredAction(true) {
            @Override
            public void execute() {
                mesh.updateAttachment();
                mesh.triangulate();
            }
        };
    }

    public void startNewHull(MeshAttachmentModel mesh) {
        this.triangleMetrics = new MeshOrientationSnapshot(mesh);
        super.startHull(mesh);
        EditorGlobals.viewport.meshUvRenderer.setAttachment(mesh);
        this.imageOrigin.set(EditorGlobals.viewport.meshUvRenderer.originX, EditorGlobals.viewport.meshUvRenderer.originY);
        UndoManager.record(mesh.regionUvs);
        UndoManager.record(mesh.triangles);
        UndoManager.record(mesh.fullSyncAction);
        for (MeshAttachmentModel linkedMesh : mesh.linkedMeshes) {
            UndoManager.record(linkedMesh);
        }
        mesh.regionUvs.size = 0;
        mesh.triangles.size = 0;
        mesh.clearTriangleEdges();
        this.selectionBoxToRestore = MeshEditMode.meshEditDialog.meshEditMode.takeActiveSelectionBox();
    }

    public void tryFinishHull() {
        if (this.isFinished) {
            return;
        }
        MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)this.activeTarget;
        meshAttachmentModel.edges.add(0, meshAttachmentModel.vertices.size - 2);
        boolean isValid = meshAttachmentModel.triangulate();
        meshAttachmentModel.edges.pop();
        meshAttachmentModel.edges.pop();
        if (isValid || this.isInvalidWarningShown || meshAttachmentModel.vertices.size < 6) {
            this.finishHull();
        } else {
            EditorGlobals.ui.showToast(EditorGlobals.localize("Invalid mesh. Mesh edges must not cross."));
        }
        this.isInvalidWarningShown = true;
    }

    @Override
    public boolean finishHull() {
        try {
            if (this.isFinished) {
                boolean alreadyFinished = false;
                return alreadyFinished;
            }
            this.isFinished = true;
            this.isInvalidWarningShown = false;
            MeshAttachmentModel mesh = (MeshAttachmentModel)this.activeTarget;
            if (mesh == null) {
                boolean noMesh = false;
                return noMesh;
            }
            boolean isValid = false;
            if (mesh.vertices.size >= 6 && UndoManager.getLatestRecordId() > this.undoMark) {
                this.triangleMetrics.restoreOrientation(mesh);
                mesh.edges.add(0, mesh.vertices.size - 2);
                isValid = mesh.triangulate();
            }
            if (isValid) {
                UndoManager.combineSince(this.undoMark);
                UndoManager.unrecord(this.finishAction);
            } else {
                UndoManager.rollbackTo(this.undoMark);
            }
            boolean finished = true;
            return finished;
        }
        finally {
            MeshEditMode.meshEditDialog.meshEditMode.restoreSelectionBox(this.selectionBoxToRestore);
        }
    }

    @Override
    public boolean onDragStart() {
        this.draggedVertex = this.hasHoveredVertex() ? this.hoveredVertexIndex : -1;
        this.lastDragPosition.set(this.dragStart);
        this.isInvalidWarningShown = false;
        UndoManager.beginGroup();
        UndoManager.record(this.syncAction);
        MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)this.activeTarget;
        UndoManager.record(meshAttachmentModel.vertices);
        UndoManager.record(meshAttachmentModel.regionUvs);
        UndoManager.record(meshAttachmentModel.weights.weights);
        return true;
    }

    @Override
    public void onDrag(Vector2 position) {
        if (this.draggedVertex == -1) {
            return;
        }
        Vector2 delta = EditorGlobals.setTempVec2A(position).sub(this.lastDragPosition);
        this.lastDragPosition.set(position);
        MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)this.activeTarget;
        MeshVertexSnapshot backup = meshAttachmentModel.createVertexSnapshot();
        meshAttachmentModel.weights.translateSetupVertex(this.draggedVertex, delta.x, delta.y, meshAttachmentModel.slot.bone);
        meshAttachmentModel.regionUvs.set(this.draggedVertex, MathUtils.clamp(meshAttachmentModel.regionUvs.get(this.draggedVertex) + delta.x / meshAttachmentModel.getImageWidth(), 0.0f, 1.0f));
        meshAttachmentModel.regionUvs.set(this.draggedVertex + 1, MathUtils.clamp(meshAttachmentModel.regionUvs.get(this.draggedVertex + 1) - delta.y / meshAttachmentModel.getImageHeight(), 0.0f, 1.0f));
        if (meshAttachmentModel.hullLength >= 6 && !meshAttachmentModel.triangulate()) {
            backup.restore((VertexAttachmentModel)this.activeTarget);
        }
    }

    @Override
    protected void addHullVertex(Vector2 position) {
        if (!this.canAddVertex) {
            return;
        }
        Vector2 imageOffset = EditorGlobals.setTempVec2A(position).sub(this.imageOrigin);
        UndoManager.record(this.syncAction);
        MeshAttachmentModel mesh = (MeshAttachmentModel)this.activeTarget;
        UndoManager.record(mesh.regionUvs);
        UndoManager.record(mesh.weights.weights);
        for (MeshAttachmentModel linkedMesh : mesh.linkedMeshes) {
            UndoManager.record(linkedMesh.weights.weights);
        }
        mesh.regionUvs.add(MathUtils.clamp(imageOffset.x / mesh.getImageWidth(), 0.0f, 1.0f));
        mesh.regionUvs.add(MathUtils.clamp(1.0f - imageOffset.y / mesh.getImageHeight(), 0.0f, 1.0f));
        Vector2 boneOffset = EditorGlobals.setTempVec2A(position).sub(mesh.slot.bone.getWorldX(), mesh.slot.bone.getWorldY());
        super.addHullVertex(boneOffset);
        mesh.triangulate();
        this.isInvalidWarningShown = false;
    }

    @Override
    protected WeightedVertexData insertVertex(int edge, int edgeStart, int edgeEnd, boolean isHullEdge, int insertIndex, float alpha, Vector2 position) {
        UndoManager.record(this.syncAction);
        MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)this.activeTarget;
        UndoManager.record(meshAttachmentModel.regionUvs);
        UndoManager.record(meshAttachmentModel.weights.weights);
        for (MeshAttachmentModel linkedMesh : meshAttachmentModel.linkedMeshes) {
            UndoManager.record(linkedMesh);
        }
        Vector2 uv = new Vector2(meshAttachmentModel.regionUvs.get(edgeStart), meshAttachmentModel.regionUvs.get(edgeStart + 1));
        Vector2 endUv = new Vector2(meshAttachmentModel.regionUvs.get(edgeEnd), meshAttachmentModel.regionUvs.get(edgeEnd + 1));
        uv = new Vector2(endUv).sub(uv).scl(alpha).add(uv);
        meshAttachmentModel.regionUvs.insert(insertIndex, MathUtils.clamp(uv.y, 0.0f, 1.0f));
        meshAttachmentModel.regionUvs.insert(insertIndex, MathUtils.clamp(uv.x, 0.0f, 1.0f));
        this.isInvalidWarningShown = false;
        return super.insertVertex(edge, edgeStart, edgeEnd, isHullEdge, insertIndex, alpha, position);
    }

    @Override
    public boolean tap(float x, float y, int clickCount, int button) {
        this.isInvalidWarningShown = false;
        if (this.canCloseHull) {
            this.tryFinishHull();
            return true;
        }
        if (clickCount >= this.actionClickCount) {
            MeshEditMode editMode = MeshEditMode.meshEditDialog.meshEditMode;
            MeshEditMode.meshEditDialog.meshEditMode.deleteSelectionBox.activeTarget = this.activeTarget;
            if (this.hasHoveredVertex()) {
                editMode.canSelectVertices = true;
                editMode.selectVertex((VertexAttachmentModel)this.activeTarget, this.hoveredVertexIndex, 1.0f, true);
                editMode.canSelectVertices = false;
                ((MeshAttachmentModel)this.activeTarget).edges.add(0, ((MeshAttachmentModel)this.activeTarget).vertices.size - 2);
                MeshEditMode.meshEditDialog.deleteSelectedVertices();
                ((MeshAttachmentModel)this.activeTarget).removeEdgeBetween(0, ((MeshAttachmentModel)this.activeTarget).edges.size - 2);
                return true;
            }
            if (clickCount > 2) {
                return true;
            }
        }
        return super.tap(x, y, clickCount, button);
    }

    @Override
    public void onMouseMoved(Vector2 position, boolean isOffscreen) {
        MeshAttachmentModel mesh = (MeshAttachmentModel)this.activeTarget;
        FloatArray vertices = mesh.vertices;
        IntArray meshEdges = mesh.edges;
        this.cursorPosition.set(position);
        this.canAddVertex = !isOffscreen && !this.hasHoveredVertex() && EditorGlobals.ui.findActor() == null;
        if (this.hasHoveredEdge()) {
            this.cursorPosition.set(this.hoveredEdgeX, this.hoveredEdgeY);
        } else {
            float imageWidth = mesh.getImageWidth();
            float imageHeight = mesh.getImageHeight();
            float localX = this.cursorPosition.x - this.imageOrigin.x;
            float localY = this.cursorPosition.y - this.imageOrigin.y;
            if (this.canAddVertex && (localX < 0.0f || localX > imageWidth || localY < 0.0f || localY > imageHeight)) {
                float bottomDistance = Intersector.distanceSegmentPoint(0.0f, 0.0f, imageWidth, 0.0f, localX, localY);
                float leftDistance = Intersector.distanceSegmentPoint(0.0f, 0.0f, 0.0f, imageHeight, localX, localY);
                float rightDistance = Intersector.distanceSegmentPoint(imageWidth, imageHeight, imageWidth, 0.0f, localX, localY);
                float topDistance = Intersector.distanceSegmentPoint(imageWidth, imageHeight, 0.0f, imageHeight, localX, localY);
                float minDistance = Math.min(bottomDistance, Math.min(leftDistance, Math.min(rightDistance, topDistance)));
                if (minDistance == bottomDistance) {
                    Intersector.nearestSegmentPoint(0.0f, 0.0f, imageWidth, 0.0f, localX, localY, this.cursorPosition);
                } else if (minDistance == leftDistance) {
                    Intersector.nearestSegmentPoint(0.0f, 0.0f, 0.0f, imageHeight, localX, localY, this.cursorPosition);
                } else if (minDistance == rightDistance) {
                    Intersector.nearestSegmentPoint(imageWidth, imageHeight, imageWidth, 0.0f, localX, localY, this.cursorPosition);
                } else {
                    Intersector.nearestSegmentPoint(imageWidth, imageHeight, 0.0f, imageHeight, localX, localY, this.cursorPosition);
                }
                this.cursorPosition.add(this.imageOrigin);
            }
            if (this.canAddVertex && vertices.notEmpty()) {
                MeshUvToolRenderer uvRenderer = EditorGlobals.viewport.meshUvRenderer;
                uvRenderer.setAttachment(mesh);
                Vector2 lastVertex = uvRenderer.getVertexPositionC(vertices.size - 2);
                int edgeCount = mesh.edges.size;
                for (int j = 0; j < edgeCount; j += 2) {
                    Vector2 edgeStart = uvRenderer.getVertexPositionA(mesh.edges.get(j));
                    Vector2 edgeEnd = uvRenderer.getVertexPositionB(mesh.edges.get(j + 1));
                    if (EditorGlobals.segmentsIntersect(edgeStart, edgeEnd, position, lastVertex)) {
                        this.canAddVertex = false;
                        break;
                    }
                }
            }
        }
        this.canCloseHull = this.isHoveredVertex(mesh, 0) && vertices.size >= 6;
        this.cursor = this.canCloseHull ? this.cursorCircleDrawable : (this.canAddVertex ? this.cursorPlusDrawable : (this.hasHoveredVertex() ? this.cursorTranslateDrawable : null));
    }
}

