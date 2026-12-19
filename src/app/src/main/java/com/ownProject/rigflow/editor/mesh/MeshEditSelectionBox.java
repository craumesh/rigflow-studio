package com.ownProject.rigflow.editor.mesh;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.action.DeferredAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.undo.UndoManager;

public abstract class MeshEditSelectionBox extends MeshVertexSelectionBox {
    final Drawable cursorTranslateDrawable;
    final Drawable cursorPlusDrawable;
    final Drawable cursorCircleDrawable;
    public SelectionBox previousSelectionBox;
    public boolean isFinished = true;
    public int undoMark;
    public boolean canAddVertex;
    public boolean canCloseHull;
    public final Vector2 cursorPosition = new Vector2();
    public int closeVertex;
    public final DeferredAction finishAction = new DeferredAction(false) {
        @Override
        public void execute() {
            finishHull();
        }
    };

    public MeshEditSelectionBox(VertexAttachmentModel vertexAttachmentModel) {
        super(vertexAttachmentModel.getClass());
        this.cursorTranslateDrawable = EditorGlobals.skin.getDrawable("cursor-translate");
        this.cursorPlusDrawable = EditorGlobals.skin.getDrawable("cursor-plus");
        this.cursorCircleDrawable = EditorGlobals.skin.getDrawable("cursor-circle");
    }

    public void startHull(VertexAttachmentModel vertexAttachmentModel) {
        if (!this.isFinished) {
            throw new IllegalStateException();
        }
        this.isFinished = false;
        EditorGlobals.editor.selectionMgr.clear();
        this.undoMark = UndoManager.getLatestRecordId();
        UndoManager.record(this.finishAction);
        UndoManager.record(vertexAttachmentModel);
        UndoManager.record(vertexAttachmentModel.vertices);
        UndoManager.record(vertexAttachmentModel.edges);
        UndoManager.record(vertexAttachmentModel.weights.bones);
        UndoManager.record(vertexAttachmentModel.weights.weights);
        UndoManager.record(vertexAttachmentModel.weights.floatItems);
        vertexAttachmentModel.hullLength = 0;
        vertexAttachmentModel.vertices.size = 0;
        vertexAttachmentModel.edges.size = 0;
        vertexAttachmentModel.weights.weights.clear();
        this.previousSelectionBox = EditorGlobals.editor.selectionMgr.selectionBox;
    }

    public abstract boolean finishHull();

    @Override
    public boolean tap(float x, float y, int clickCount, int button) {
        if (this.canCloseHull) {
            this.finishHull();
            return true;
        }
        if (super.tap(x, y, clickCount, button)) {
            return true;
        }
        if (this.hasHoveredVertex()) {
            return false;
        }
        if (this.activeTarget == null) {
            return false;
        }
        UndoManager.beginGroup();
        this.addHullVertex(this.cursorPosition);
        UndoManager.commitGroup();
        if (((VertexAttachmentModel)this.activeTarget).vertices.size >> 1 >= VertexAttachmentModel.maxVertexCount) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("The maximum number of vertices has been reached."));
            this.finishHull();
            return false;
        }
        return true;
    }

    protected void addHullVertex(Vector2 position) {
        UndoManager.record(this.activeTarget);
        VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)this.activeTarget;
        UndoManager.record(vertexAttachmentModel.vertices);
        UndoManager.record(vertexAttachmentModel.weights.weights);
        if (vertexAttachmentModel.vertices.notEmpty()) {
            UndoManager.record(vertexAttachmentModel.edges);
            vertexAttachmentModel.edges.add(vertexAttachmentModel.vertices.size - 2, vertexAttachmentModel.vertices.size);
        }
        vertexAttachmentModel.weights.insertVertex(vertexAttachmentModel.hullLength, position.x, position.y);
        vertexAttachmentModel.addVertex(position.x, position.y);
        vertexAttachmentModel.hullLength += 2;
        vertexAttachmentModel.updateAttachment();
    }

    @Override
    public void onMouseMoved(Vector2 position, boolean isOffscreen) {
        if (this.hasHoveredEdge()) {
            this.cursorPosition.set(this.hoveredEdgeX, this.hoveredEdgeY);
        } else {
            this.cursorPosition.set(position);
        }
        this.canAddVertex = !isOffscreen && !this.hasHoveredVertex() && EditorGlobals.ui.findActor() == null;
        this.canCloseHull = this.isHoveringCloseVertex();
        this.cursor = this.canCloseHull ? this.cursorCircleDrawable : (this.canAddVertex ? this.cursorPlusDrawable : (this.hasHoveredVertex() ? this.cursorTranslateDrawable : null));
    }

    protected boolean isHoveringCloseVertex() {
        return this.isHoveredVertex((VertexAttachmentModel)this.activeTarget, this.closeVertex) && ((VertexAttachmentModel)this.activeTarget).vertices.size >= 6;
    }
}

