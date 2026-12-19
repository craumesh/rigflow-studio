package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.PolygonTriangulator;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.viewport.ViewportToolRenderer;

public class TransformSelectionBox extends SelectionBox {
    public final Vector2 origin = new Vector2();
    public final Array<VertexSelection> dragVertices = new Array<>();
    private FloatArray tempVertices = new FloatArray();
    public boolean isOriginHovered;
    public boolean isDraggingAllVertices;
    public boolean isDraggingOrigin;
    public boolean hasCustomOrigin;
    public boolean allowOriginDrag;
    private boolean isMouseNearOrigin;
    private float originHoverDelay;

    public TransformSelectionBox(int toolType, Class ... supportedTypes) {
        super(toolType, supportedTypes);
        this.alwaysAwaitDrag = true;
        this.dragThreshold = 6.0f;
    }

    @Override
    public final void setActiveTarget(Object target) {
        VertexAttachmentModel attachment = (VertexAttachmentModel)target;
        boolean targetChanged = attachment != this.activeTarget;
        super.setActiveTarget(attachment);
        if (targetChanged && attachment == this.activeTarget) {
            this.resetOrigin(false);
        }
    }

    @Override
    public boolean tap(float x, float y, int count, int button) {
        if (this.isOriginHovered && count == 1) {
            this.resetOrigin(true);
            return false;
        }
        if (count == 2 && EditorGlobals.isCtrlDown() && this.hoveredVertexAttachment != null && EditorGlobals.editor.animateMode) {
            boolean isWeighted = this.hoveredVertexAttachment.weights.isVertexDeformed(this.hoveredVertexIndex);
            int vertexCoordCount = this.hoveredVertexAttachment.weights.weights.size << 1;
            for (int j = 0; j < vertexCoordCount; j += 2) {
                if (this.hoveredVertexAttachment.weights.isVertexDeformed(j) != isWeighted) continue;
                EditorGlobals.editor.selectionMgr.selectVertex(this.hoveredVertexAttachment, j, 1.0f, true);
            }
        }
        return super.tap(x, y, count, button);
    }

    @Override
    public void touchDown(float x, float y, int button) {
        boolean previousAlwaysAwaitDrag = this.alwaysAwaitDrag;
        if (this.isOriginHovered) {
            this.isDraggingOrigin = this.isOriginHovered;
            this.alwaysAwaitDrag = false;
        }
        super.touchDown(x, y, button);
        this.alwaysAwaitDrag = previousAlwaysAwaitDrag;
    }

    @Override
    public boolean onDragStart() {
        if (this.isDraggingOrigin) {
            return true;
        }
        this.dragVertices.clear();
        int selectedCount = EditorGlobals.editor.selectionMgr.selectedVertices.size;
        int vertexIndex;
        selectionLoop: for (int j = 0; j < selectedCount; ++j) {
            VertexSelection transformState = EditorGlobals.editor.selectionMgr.selectedVertices.get(j);
            vertexIndex = transformState.vertexIndex;
            VertexAttachmentModel attachment = transformState.vertexAttachmentModel;
            int existingCount = this.dragVertices.size;
            for (int k = 0; k < existingCount; ++k) {
                VertexSelection existingState = this.dragVertices.get(k);
                if (existingState.vertexIndex == vertexIndex && existingState.vertexAttachmentModel == attachment) continue selectionLoop;
            }
            this.dragVertices.add(new VertexSelection(transformState));
        }
        if (this.dragVertices.isEmpty()) {
            this.isDraggingAllVertices = true;
            for (VertexAttachmentModel dragAttachment : (Iterable<VertexAttachmentModel>)this.dragItems) {
                vertexIndex = dragAttachment.vertices.size;
                for (int j = 0; j < vertexIndex; j += 2) {
                    this.dragVertices.add(new VertexSelection(dragAttachment, j, -1, 1.0f));
                }
            }
        } else {
            this.isDraggingAllVertices = false;
        }
        return !this.dragVertices.isEmpty();
    }

    @Override
    public void onDrag(Vector2 worldPos) {
        if (!this.isDraggingOrigin) {
            return;
        }
        this.origin.set(worldPos);
        if (!EditorGlobals.isShiftDown()) {
            float snapDistance = 9.5f * EditorGlobals.viewport.camera.zoom;
            float closestDistance = Integer.MAX_VALUE;
            Vector2 closestVertex = EditorGlobals.tempVec2C;
            VertexAttachmentModel closestAttachment = null;
            for (Object selectedItem : EditorGlobals.editor.selectionMgr.selected.orderedItems().toArray()) {
                VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)selectedItem;
                Vector2 localPos = vertexAttachmentModel.toLocal(EditorGlobals.setTempVec2A(worldPos));
                FloatArray vertices = vertexAttachmentModel.vertices;
                int vertexCount = vertices.size;
                for (int j = 0; j < vertexCount; j += 2) {
                    Vector2 vertexPos = EditorGlobals.setTempVec2B(vertices.get(j), vertices.get(j + 1));
                    float distance = localPos.dst(vertexPos);
                    if (!(distance < snapDistance) || !(distance < closestDistance)) continue;
                    closestDistance = distance;
                    closestVertex.set(vertexPos);
                    closestAttachment = vertexAttachmentModel;
                }
            }
            if (closestAttachment != null) {
                this.origin.set(closestVertex);
                closestAttachment.toWorld(this.origin);
            }
        }
        this.hasCustomOrigin = true;
    }

    @Override
    public void onDragEnd() {
        this.isDraggingOrigin = false;
        this.originHoverDelay = 0.0f;
        UndoManager.commitGroup();
    }

    @Override
    public void onMouseMoved(Vector2 worldPos, boolean isOffscreen) {
        float pixelScale = EditorGlobals.viewport.camera.zoom * EditorGlobals.editor.uiScale;
        this.isMouseNearOrigin = !EditorGlobals.isCtrlDown() && worldPos.dst(this.origin) < 7.0f * pixelScale;
    }

    @Override
    public void act(float delta) {
        if (this.activeTarget == null) {
            return;
        }
        super.act(delta);
        if (!this.allowOriginDrag) {
            return;
        }
        this.isOriginHovered = this.isDraggingOrigin;
        if (this.isMouseNearOrigin && !this.isDragging) {
            if (this.originHoverDelay > 0.0f) {
                this.originHoverDelay -= EditorGlobals.editor.frameDelta;
                Gdx.graphics.requestRendering();
            } else {
                this.isOriginHovered = true;
                this.hoveredVertexAttachment = null;
                this.hoveredEdgeAttachment = null;
                EditorGlobals.editor.selectionMgr.updateHover();
            }
        } else {
            this.originHoverDelay = 0.25f;
        }
    }

    @Override
    public final void onVertexSelectionChanged() {
        if (!this.hasCustomOrigin) {
            this.resetOrigin(false);
        }
    }

    @Override
    public final void onSelectionCleared() {
        this.resetOrigin(false);
    }

    public final void resetOrigin(boolean force) {
        if (this.isDragging && !force) {
            return;
        }
        if (this.activeTarget == null) {
            return;
        }
        this.hasCustomOrigin = false;
        if (EditorGlobals.editor.selectionMgr.isSelectionOfType(VertexAttachmentModel.class)) {
            Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
            int selectedCount = EditorGlobals.editor.selectionMgr.selected.size;
            for (int j = 0; j < selectedCount; ++j) {
                ((VertexAttachmentModel)selectedItems[j]).updateAttachment();
            }
            this.computeOrigin(this.origin);
        }
    }

    private Vector2 computeOrigin(Vector2 out) {
        Array<VertexSelection> vertices = EditorGlobals.editor.selectionMgr.selectedVertices;
        if (this.isDragging && !this.isMouseNearOrigin) {
            vertices = this.dragVertices;
        }
        ViewportToolRenderer renderer = EditorGlobals.editor.selectionMgr.getVertexRenderer();
        this.tempVertices.size = 0;
        if (vertices.notEmpty()) {
            int count = vertices.size;
            Vector2 vertexPos;
            VertexSelection transformState;
            int index;
            for (index = 0; index < count; ++index) {
                transformState = vertices.get(index);
                if (transformState.weight != 1.0f) continue;
                renderer.setAttachment(transformState.vertexAttachmentModel);
                vertexPos = renderer.getVertexPositionA(transformState.vertexIndex);
                this.tempVertices.add(vertexPos.x);
                this.tempVertices.add(vertexPos.y);
            }
            if (this.tempVertices.isEmpty()) {
                count = vertices.size;
                for (index = 0; index < count; ++index) {
                    transformState = vertices.get(index);
                    renderer.setAttachment(transformState.vertexAttachmentModel);
                    vertexPos = renderer.getVertexPositionA(transformState.vertexIndex);
                    this.tempVertices.add(vertexPos.x);
                    this.tempVertices.add(vertexPos.y);
                }
            }
        } else {
            Object[] objectArray = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
            int selectedCount = EditorGlobals.editor.selectionMgr.selected.size;
            for (int j = 0; j < selectedCount; ++j) {
                VertexAttachmentModel attachment = (VertexAttachmentModel)objectArray[j];
                renderer.setAttachment(attachment);
                int vertexCoordCount = attachment.vertices.size;
                for (int k = 0; k < vertexCoordCount; k += 2) {
                    Vector2 coordPos = renderer.getVertexPositionA(k);
                    this.tempVertices.add(coordPos.x);
                    this.tempVertices.add(coordPos.y);
                }
            }
        }
        if (this.tempVertices.isEmpty()) {
            return out.set(0.0f, 0.0f);
        }
        if (this.tempVertices.size == 2) {
            return out.set(this.tempVertices.first(), this.tempVertices.peek());
        }
        FloatArray hull = EditorGlobals.editor.convexHull.computePolygon(this.tempVertices, false);
        if (hull.size < 4) {
            return out.set(this.tempVertices.first(), this.tempVertices.peek());
        }
        if (PolygonTriangulator.polygonArea(hull.items, 0, hull.size) < 0.01f) {
            return this.computeBoundsCenter(out, this.tempVertices);
        }
        return PolygonTriangulator.polygonCentroid(hull.items, 0, hull.size, out);
    }

    private Vector2 computeBoundsCenter(Vector2 out, FloatArray vertices) {
        float minX = Integer.MAX_VALUE;
        float minY = Integer.MAX_VALUE;
        float maxX = Integer.MIN_VALUE;
        float maxY = Integer.MIN_VALUE;
        int count = vertices.size;
        for (int j = 0; j < count; j += 2) {
            float vx = vertices.get(j);
            float vy = vertices.get(j + 1);
            minX = Math.min(minX, vx);
            minY = Math.min(minY, vy);
            maxX = Math.max(maxX, vx);
            maxY = Math.max(maxY, vy);
        }
        out.x = minX + (maxX - minX) / 2.0f;
        out.y = minY + (maxY - minY) / 2.0f;
        return out;
    }

    @Override
    public boolean isOverHandle() {
        if (this.activeTarget == null) {
            this.isOriginHovered = false;
        }
        return this.isOriginHovered;
    }
}

