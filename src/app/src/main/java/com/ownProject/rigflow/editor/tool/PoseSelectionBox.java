package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.OrderedSet;
import com.badlogic.gdx.utils.Timer;
import com.badlogic.gdx.utils.Timer.Task;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.action.EditorActionManager;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.geometry.PolygonGeometry;
import com.ownProject.rigflow.editor.mesh.MeshEditMode;
import com.ownProject.rigflow.editor.mesh.weights.WeightsSelectionTool;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.viewport.PathAttachmentRenderer;
import com.ownProject.rigflow.editor.viewport.ToolHandleRenderer;
import com.ownProject.rigflow.editor.viewport.ViewportToolRenderer;

public class PoseSelectionBox extends SelectionBox {
    private float rectX;
    private float rectY;
    private float rectWidth;
    private float rectHeight;
    public float[] rectVertices = new float[8];
    public boolean isBoxSelectEnabled = true;
    public Class<?> filterType;
    public boolean isVerticesOnly;
    private OrderedSet<Object> initialSelection = new OrderedSet<>();
    private Array<Object> boxedItems = new Array<>();
    private Array<VertexSelection> initialVertices = new Array<>();
    private Array<VertexSelection> boxedVertices = new Array<>();
    private Array initialPending = new Array();
    public Task weightsHintTask = new Task() {
        @Override
        public void run() {
            EditorGlobals.ui.showToast(EditorGlobals.localize("Select vertices then drag up/down to adjust weights."));
        }
    };

    public PoseSelectionBox() {
        super(TransformToolType.OTHER, null);
        this.handlesMiddleButton = true;
    }

    @Override
    public final void render() {
        if (this.rectWidth != 0.0f && this.rectHeight != 0.0f) {
            float height = this.rectHeight;
            float width = this.rectWidth;
            float y = this.rectY;
            float x = this.rectX;
            ToolHandleRenderer renderer = EditorGlobals.viewport.toolHandleRenderer;
            Gdx.gl.glEnable(GL20.GL_BLEND);
            renderer.shapeRenderer.setColor(ToolHandleRenderer.SELECTION_BOX_FILL_COLOR);
            renderer.shapeRenderer.begin(ShapeType.Filled);
            renderer.shapeRenderer.rect(x, y, width, height);
            renderer.shapeRenderer.end();
            renderer.shapeRenderer.setColor(ToolHandleRenderer.SELECTION_BOX_BORDER_COLOR);
            renderer.shapeRenderer.begin(ShapeType.Line);
            renderer.shapeRenderer.rect(x, y, width, height);
            renderer.shapeRenderer.end();
        }
    }

    @Override
    public final boolean selectHoveredAndDrag(int screenX, int screenY) {
        return false;
    }

    @Override
    public final void touchDown(float x, float y, int button) {
        super.touchDown(x, y, button);
        if (this.hoveredTarget == null && !this.isDragging) {
            this.isAwaitingDrag = false;
            this.isDragging = true;
            this.onDragStart();
        }
    }

    @Override
    public final void touchDragged(int screenX, int screenY) {
        super.touchDragged(screenX, screenY);
        if (this.isDragging) {
            this.hoveredTarget = null;
            this.hoveredVertexAttachment = null;
            this.hoveredEdgeAttachment = null;
        }
    }

    @Override
    public boolean tap(float x, float y, int clickCount, int button) {
        BoneCreateTool createTool = EditorGlobals.editor.selectionMgr instanceof EditorActionManager && EditorGlobals.actions.currentTool == EditorGlobals.actions.createTool ? EditorGlobals.actions.createTool : null;
        if (createTool != null) {
            if (createTool.activeTarget != null && this.hoveredTarget instanceof AttachmentModel) {
                if (!createTool.pendingAttachments.removeValue((AttachmentModel)this.hoveredTarget, true)) {
                    createTool.pendingAttachments.add((AttachmentModel)this.hoveredTarget);
                }
                return false;
            }
            if (this.hoveredTarget instanceof AttachmentModel) {
                this.hoveredTarget = null;
            }
        }
        boolean ctrlDown = EditorGlobals.isCtrlDown();
        if (ctrlDown && EditorGlobals.isAltDown() && this.hoveredVertexAttachment != null) {
            VertexSelection transformState = EditorGlobals.editor.selectionMgr.findSelectedVertex(this.hoveredVertexAttachment, this.hoveredVertexIndex, false);
            if (transformState != null && transformState.weight < 1.0f) {
                EditorGlobals.editor.selectionMgr.deselectVertex(this.hoveredVertexAttachment, transformState.vertexIndex, false);
            }
            return true;
        }
        if (this.selectHoveredVertices(false)) {
            return true;
        }
        WeightsSelectionTool weightsTool = EditorGlobals.editor.selectionMgr instanceof EditorActionManager && EditorGlobals.actions.currentTool == EditorGlobals.actions.weightsTool ? EditorGlobals.actions.weightsTool : null;
        if (EditorGlobals.actions.currentTool == EditorGlobals.actions.poseTool && this.activeTarget == null && !EditorGlobals.actions.poseTool.selectionCleared && this.hoveredTarget == null) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("Select one or more bones to pose."));
            return true;
        }
        if (this.hoveredTarget == null) {
            if (!EditorGlobals.editor.selectionMgr.selectedVertices.notEmpty() && weightsTool == null && EditorGlobals.isLeftButton(button)) {
                boolean isActionManager = EditorGlobals.editor.selectionMgr instanceof EditorActionManager;
                EditorGlobals.editor.selectionMgr.clearSelection();
                if (isActionManager) {
                    ((EditorActionManager)EditorGlobals.editor.selectionMgr).currentTool.setActiveTarget(null);
                }
            }
        }
        if (weightsTool != null) {
            if (this.hoveredTarget != null && ctrlDown) {
                EditorGlobals.editor.selectionMgr.selected.clear(64);
            }
            if (this.hoveredTarget instanceof BoneModel && weightsTool.activeTarget != null) {
                EditorGlobals.actions.weightsTool.selectBone((BoneModel)this.hoveredTarget);
                EditorActionManager editorActionManager = EditorGlobals.actions;
                editorActionManager.selectOnly(editorActionManager.weightsTool.activeTarget);
                return true;
            }
            if (!(this.hoveredTarget instanceof VertexAttachmentModel)) {
                if (this.activeTarget == null) {
                    EditorGlobals.ui.showToast(EditorGlobals.localize("Select a mesh, path, bounding box, or clipping attachment to adjust weights."));
                } else if (this.activeTarget != null) {
                    if (!EditorGlobals.editor.selectionMgr.selectedVertices.notEmpty()) {
                        if (EditorGlobals.ui.weightsPanel.bonesList.getItems().notEmpty() && EditorGlobals.ui.weightsPanel.isDirectMode()) {
                            this.weightsHintTask.cancel();
                            Timer.schedule(this.weightsHintTask, 0.3f);
                        }
                    }
                }
                return true;
            }
        }
        return super.tap(x, y, clickCount, button);
    }

    @Override
    public final boolean onDragStart() {
        this.initialSelection.clear(64);
        this.initialSelection.addAll(EditorGlobals.editor.selectionMgr.selected);
        this.initialVertices.clear();
        EditorGlobals.editor.selectionMgr.copyVertexSelection(this.initialVertices, null, false);
        this.initialPending.clear();
        if (EditorGlobals.editor.selectionMgr instanceof EditorActionManager && EditorGlobals.actions.currentTool == EditorGlobals.actions.createTool && EditorGlobals.actions.currentTool.activeTarget != null) {
            this.initialPending.addAll(EditorGlobals.actions.createTool.pendingAttachments);
        }
        return true;
    }

    @Override
    public final void onDrag(Vector2 dragPoint) {
        if (!this.isBoxSelectEnabled) {
            return;
        }
        this.rectWidth = dragPoint.x - this.dragStart.x;
        this.rectHeight = dragPoint.y - this.dragStart.y;
        this.rectX = this.dragStart.x;
        this.rectY = this.dragStart.y;
        if (this.rectWidth >= 0.0f && this.rectWidth < 1.0f) {
            this.rectWidth = 1.0f;
        } else if (this.rectWidth < 0.0f && this.rectWidth > -1.0f) {
            this.rectWidth = -1.0f;
        }
        if (this.rectHeight > 0.0f && this.rectHeight < 1.0f) {
            this.rectHeight = 1.0f;
        } else if (this.rectHeight <= 0.0f && this.rectHeight > -1.0f) {
            this.rectHeight = -1.0f;
        }
        if (this.rectWidth < 0.0f) {
            this.rectX += this.rectWidth;
            this.rectWidth = -this.rectWidth;
        }
        if (this.rectHeight < 0.0f) {
            this.rectY += this.rectHeight;
            this.rectHeight = -this.rectHeight;
        }
        float left = this.rectX;
        float bottom = this.rectY;
        float width = this.rectWidth;
        float height = this.rectHeight;
        float[] rect = this.rectVertices;
        rect[0] = left;
        rect[1] = bottom;
        rect[2] = left + width;
        rect[3] = bottom;
        rect[4] = left + width;
        rect[5] = bottom + height;
        rect[6] = left;
        rect[7] = bottom + height;
        SelectionBox activeTool = EditorGlobals.editor.selectionMgr instanceof EditorActionManager ? EditorGlobals.actions.currentTool : this;
        boolean isPendingMode = false;
        BoneCreateTool createTool = null;
        int mode = (EditorGlobals.isCtrlDown() ? 1 : 0);
        if (mode != 0 && EditorGlobals.editor.selectionMgr instanceof EditorActionManager && activeTool == EditorGlobals.actions.createTool && activeTool.activeTarget != null) {
            createTool = EditorGlobals.actions.createTool;
            isPendingMode = true;
        }
        boolean shouldSelect = createTool == null;
        this.boxedItems.clear();
        EditorGlobals.editor.selectionMgr.selected.clear(64);
        EditorGlobals.editor.selectionMgr.selectedVertices.clear();
        if (mode != 0 || this.isVerticesOnly || activeTool == EditorGlobals.actions.weightsTool) {
            EditorGlobals.editor.selectionMgr.selected.addAll(this.initialSelection);
            EditorGlobals.editor.selectionMgr.restoreVertexSelection(this.initialVertices);
        }
        if (EditorGlobals.editor.selectionMgr.isSelectionOfType(VertexAttachmentModel.class) && (this.filterType == null || this.filterType == VertexAttachmentModel.class)) {
            this.boxedVertices.clear();
            ViewportToolRenderer viewportToolRenderer = EditorGlobals.editor.selectionMgr.getVertexRenderer();
            Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
            int selectedSize = EditorGlobals.editor.selectionMgr.selected.size;
            for (int index = 0; index < selectedSize; ++index) {
                VertexAttachmentModel vertexItem = (VertexAttachmentModel)selectedItems[index];
                viewportToolRenderer.setAttachment(vertexItem);
                int vertexCount = vertexItem.worldVertices.size;
                for (int j = 0; j < vertexCount; j += 2) {
                    Vector2 vertexPos = viewportToolRenderer.getVertexPositionA(j);
                    if (!PolygonGeometry.isPointInPolygon(rect, 8, vertexPos.x, vertexPos.y, true)) continue;
                    this.boxedVertices.add(new VertexSelection(vertexItem, j, -1, 1.0f));
                }
            }
            if (EditorGlobals.isAltDown()) {
                int boxedSize = this.boxedVertices.size;
                for (int index = 0; index < boxedSize; ++index) {
                    VertexSelection transformState = this.boxedVertices.get(index);
                    if (EditorGlobals.editor.selectionMgr.isVertexSelected(transformState.vertexAttachmentModel, transformState.vertexIndex, true)) continue;
                    EditorGlobals.editor.selectionMgr.deselectVertex(transformState.vertexAttachmentModel, transformState.vertexIndex, false);
                }
            } else {
                boolean restoredInitial = false;
                if (this.boxedVertices.notEmpty() && this.boxedVertices.size < this.initialVertices.size) {
                    int boxedCount = this.boxedVertices.size;
                    boolean allBoxedInitial = true;
                    for (int idx = 0; idx < boxedCount; ++idx) {
                        VertexSelection transformState = this.boxedVertices.get(idx);
                        if (transformState.weight == 1.0f && !this.containsSelectedVertex(transformState.vertexAttachmentModel, transformState.vertexIndex, this.initialVertices)) {
                            allBoxedInitial = false;
                            break;
                        }
                    }
                    if (allBoxedInitial) {
                        restoredInitial = true;
                        EditorGlobals.editor.selectionMgr.clear();
                        int initialCount = this.initialVertices.size;
                        for (int idx = 0; idx < initialCount; ++idx) {
                            VertexSelection initialState = this.initialVertices.get(idx);
                            if (initialState.weight != 1.0f || this.containsSelectedVertex(initialState.vertexAttachmentModel, initialState.vertexIndex, this.boxedVertices)) continue;
                            EditorGlobals.editor.selectionMgr.selectVertex(initialState.vertexAttachmentModel, initialState.vertexIndex, 1.0f, false);
                        }
                    }
                }
                if (!restoredInitial) {
                    int boxedSize = this.boxedVertices.size;
                    for (int idx = 0; idx < boxedSize; ++idx) {
                        VertexSelection boxedState = this.boxedVertices.get(idx);
                        EditorGlobals.editor.selectionMgr.selectVertex(boxedState.vertexAttachmentModel, boxedState.vertexIndex, boxedState.weight, false);
                    }
                }
                EditorGlobals.editor.selectionMgr.clearVertexSelection();
            }
            this.onVertexSelectionChanging();
        }
        if (this.isVerticesOnly) {
            return;
        }
        boolean allowBones = EditorGlobals.editor.selectionMgr.canSelectBones(activeTool, true) && activeTool != EditorGlobals.actions.weightsTool;
        if (allowBones && !isPendingMode) {
            if (!EditorGlobals.editor.selectionMgr.selected.isEmpty() && !EditorGlobals.editor.selectionMgr.isSelectionOfType(BoneModel.class)) {
                allowBones = false;
            }
        }
        if (allowBones && (this.filterType == null || this.filterType == BoneModel.class)) {
            int skeletonCount = EditorGlobals.editor.project.skeletons.size;
            for (mode = 0; mode < skeletonCount; ++mode) {
                SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(mode);
                if (!skeletonModel.visible) continue;
                for (BoneModel bone : skeletonModel.bones) {
                    if (!bone.active || !bone.visible || !bone.exportEnabled) continue;
                    Vector2 boneTip = Editor.localToWorld(bone, EditorGlobals.tempVec2(bone.length, 0.0f));
                    if (!EditorGlobals.segmentIntersectsRect(left, bottom, width, height, bone.getWorldX(), bone.getWorldY(), boneTip.x, boneTip.y)) continue;
                    EditorGlobals.editor.selectionMgr.selected.add(bone);
                    this.boxedItems.add(bone);
                }
            }
        }
        mode = (EditorGlobals.editor.selectionMgr.canSelectMeshes(activeTool, true) ? 1 : 0);
        SelectionManager selectionManager = EditorGlobals.editor.selectionMgr;
        if (selectionManager.selectedVertices.notEmpty()) {
            mode = 0;
        }
        if (activeTool == EditorGlobals.actions.weightsTool && this.initialSelection.size == 1) {
            mode = 0;
        }
        if (mode != 0 && !isPendingMode) {
            selectionManager = EditorGlobals.editor.selectionMgr;
            if (!selectionManager.selected.isEmpty() && !EditorGlobals.editor.selectionMgr.isSelectionOfType(MeshAttachmentModel.class)) {
                mode = 0;
            }
        }
        if (mode != 0 && (this.filterType == null || this.filterType == MeshAttachmentModel.class) && this.initialVertices.isEmpty()) {
            float right = left + width;
            float top = bottom + height;
            int meshSkeletonCount = EditorGlobals.editor.project.skeletons.size;
            skeletonLoop: for (int idx = 0; idx < meshSkeletonCount; ++idx) {
                SkeletonModel meshSkeleton = EditorGlobals.editor.project.skeletons.get(idx);
                if (!meshSkeleton.visible || createTool != null && meshSkeleton != ((BoneModel)createTool.activeTarget).skeleton) continue;
                for (AttachmentModel attachment : meshSkeleton.attachments) {
                    if (!(attachment instanceof MeshAttachmentModel) || !attachment.isViewportVisible(true, true)) continue;
                    MeshAttachmentModel mesh = (MeshAttachmentModel)attachment;
                    float[] meshVertices = mesh.worldVertices.items;
                    float minX = Integer.MAX_VALUE;
                    float minY = Integer.MAX_VALUE;
                    float maxX = Integer.MIN_VALUE;
                    float maxY = Integer.MIN_VALUE;
                    int hullLength = mesh.hullLength;
                    for (int j = 0; j < hullLength; j += 2) {
                        float vx = meshVertices[j];
                        float vy = meshVertices[j + 1];
                        minX = Math.min(minX, vx);
                        minY = Math.min(minY, vy);
                        maxX = Math.max(maxX, vx);
                        maxY = Math.max(maxY, vy);
                    }
                    if (!(left < maxX && right > minX && bottom < maxY && top > minY)) continue;
                    if (PolygonGeometry.isPointInPolygon(rect, 8, meshVertices[0], meshVertices[1], true)) {
                        if (shouldSelect) {
                            if (activeTool == EditorGlobals.actions.weightsTool) {
                                EditorGlobals.editor.selectionMgr.selected.clear(64);
                            }
                            EditorGlobals.editor.selectionMgr.selected.add(attachment);
                        }
                        this.boxedItems.add(attachment);
                        if (activeTool != EditorGlobals.actions.weightsTool) continue;
                        break skeletonLoop;
                    }
                    short[] triangles = mesh.triangles.items;
                    int triangleIndexCount = mesh.triangles.size;
                    for (int t = 0; t < triangleIndexCount; t += 3) {
                        int ia = triangles[t] << 1;
                        int ib = triangles[t + 1] << 1;
                        int ic = triangles[t + 2] << 1;
                        float x1 = meshVertices[ia];
                        float y1 = meshVertices[ia + 1];
                        float x2 = meshVertices[ib];
                        float y2 = meshVertices[ib + 1];
                        float x3 = meshVertices[ic];
                        float y3 = meshVertices[ic + 1];
                        if (!(PoseSelectionBox.segmentsIntersect(x1, y1, x2, y2, left, bottom, right, bottom) || PoseSelectionBox.segmentsIntersect(x2, y2, x3, y3, left, bottom, right, bottom) || PoseSelectionBox.segmentsIntersect(x3, y3, x1, y1, left, bottom, right, bottom) || PoseSelectionBox.segmentsIntersect(x1, y1, x2, y2, left, bottom, left, top) || PoseSelectionBox.segmentsIntersect(x2, y2, x3, y3, left, bottom, left, top) || PoseSelectionBox.segmentsIntersect(x3, y3, x1, y1, left, bottom, left, top) || PoseSelectionBox.segmentsIntersect(x1, y1, x2, y2, left, top, right, top) || PoseSelectionBox.segmentsIntersect(x2, y2, x3, y3, left, top, right, top) || PoseSelectionBox.segmentsIntersect(x3, y3, x1, y1, left, top, right, top) || PoseSelectionBox.segmentsIntersect(x1, y1, x2, y2, right, bottom, right, top) || PoseSelectionBox.segmentsIntersect(x2, y2, x3, y3, right, bottom, right, top) || PoseSelectionBox.segmentsIntersect(x3, y3, x1, y1, right, bottom, right, top) || Intersector.isPointInTriangle(left, bottom, x1, y1, x2, y2, x3, y3))) continue;
                        if (activeTool == EditorGlobals.actions.weightsTool) {
                            EditorGlobals.editor.selectionMgr.selected.clear(64);
                        }
                        if (shouldSelect) {
                            EditorGlobals.editor.selectionMgr.selected.add(attachment);
                        }
                        this.boxedItems.add(attachment);
                        if (activeTool != EditorGlobals.actions.weightsTool) break;
                        break skeletonLoop;
                    }
                }
            }
        }
        boolean allowRegions = EditorGlobals.editor.selectionMgr.canSelectRegions(activeTool, true);
        if (allowRegions && !isPendingMode) {
            if (!EditorGlobals.editor.selectionMgr.selected.isEmpty() && !EditorGlobals.editor.selectionMgr.isSelectionOfType(RegionAttachmentModel.class)) {
                allowRegions = false;
            }
        }
        if (allowRegions && (this.filterType == null || this.filterType == RegionAttachmentModel.class)) {
            int regionSkeletonCount = EditorGlobals.editor.project.skeletons.size;
            for (int j = 0; j < regionSkeletonCount; ++j) {
                SkeletonModel regionSkeleton = EditorGlobals.editor.project.skeletons.get(j);
                if (!regionSkeleton.visible || createTool != null && regionSkeleton != ((BoneModel)createTool.activeTarget).skeleton) continue;
                for (AttachmentModel attachment : regionSkeleton.attachments) {
                    if (!(attachment instanceof RegionAttachmentModel) || !attachment.isViewportVisible(true, EditorGlobals.editor.animateMode)) continue;
                    float[] regionVertices = ((RegionAttachmentModel)attachment).worldVertices;
                    if (!Intersector.overlapConvexPolygons(rect, 0, 8, regionVertices, 0, 8, null)) continue;
                    if (shouldSelect) {
                        EditorGlobals.editor.selectionMgr.selected.add(attachment);
                    }
                    this.boxedItems.add(attachment);
                }
            }
        }
        boolean allowBoundingBoxes = EditorGlobals.editor.selectionMgr.canSelectOthers(activeTool, true, BoundingBoxAttachmentModel.class);
        if (EditorGlobals.editor.selectionMgr.selectedVertices.notEmpty()) {
            allowBoundingBoxes = false;
        }
        if (activeTool == EditorGlobals.actions.weightsTool && this.initialSelection.size == 1) {
            allowBoundingBoxes = false;
        }
        if (allowBoundingBoxes && !isPendingMode) {
            if (!EditorGlobals.editor.selectionMgr.selected.isEmpty() && !EditorGlobals.editor.selectionMgr.isSelectionOfType(BoundingBoxAttachmentModel.class)) {
                allowBoundingBoxes = false;
            }
        }
        if (allowBoundingBoxes && (this.filterType == null || this.filterType == BoundingBoxAttachmentModel.class) && this.initialVertices.isEmpty()) {
            int boxSkeletonCount = EditorGlobals.editor.project.skeletons.size;
            for (int idx = 0; idx < boxSkeletonCount; ++idx) {
                SkeletonModel boxSkeleton = EditorGlobals.editor.project.skeletons.get(idx);
                if (createTool != null && boxSkeleton != ((BoneModel)createTool.activeTarget).skeleton || !boxSkeleton.visible) continue;
                for (AttachmentModel attachment : boxSkeleton.attachments) {
                    if (!(attachment instanceof BoundingBoxAttachmentModel) || !attachment.isViewportVisible(true, true)) continue;
                    FloatArray boundingVertices = ((BoundingBoxAttachmentModel)attachment).worldVertices;
                    if (boundingVertices.isEmpty() || !Intersector.overlapConvexPolygons(rect, 0, rect.length, boundingVertices.items, 0, boundingVertices.size, null)) continue;
                    if (shouldSelect) {
                        EditorGlobals.editor.selectionMgr.selected.add(attachment);
                    }
                    this.boxedItems.add(attachment);
                }
            }
        }
        boolean allowClipping = EditorGlobals.editor.selectionMgr.canSelectOthers(activeTool, true, ClippingAttachmentModel.class);
        if (EditorGlobals.editor.selectionMgr.selectedVertices.notEmpty()) {
            allowClipping = false;
        }
        if (activeTool == EditorGlobals.actions.weightsTool && this.initialSelection.size == 1) {
            allowClipping = false;
        }
        if (allowClipping && !isPendingMode) {
            if (!EditorGlobals.editor.selectionMgr.selected.isEmpty() && !EditorGlobals.editor.selectionMgr.isSelectionOfType(ClippingAttachmentModel.class)) {
                allowClipping = false;
            }
        }
        if (allowClipping && (this.filterType == null || this.filterType == ClippingAttachmentModel.class) && this.initialVertices.isEmpty()) {
            int clipSkeletonCount = EditorGlobals.editor.project.skeletons.size;
            for (int j = 0; j < clipSkeletonCount; ++j) {
                SkeletonModel clipSkeleton = EditorGlobals.editor.project.skeletons.get(j);
                if (createTool != null && clipSkeleton != ((BoneModel)createTool.activeTarget).skeleton || !clipSkeleton.visible) continue;
                for (AttachmentModel attachment : clipSkeleton.attachments) {
                    if (!(attachment instanceof ClippingAttachmentModel) || !attachment.isViewportVisible(true, true)) continue;
                    FloatArray clipVertices = ((ClippingAttachmentModel)attachment).worldVertices;
                    if (clipVertices.isEmpty() || !Intersector.overlapConvexPolygons(rect, 0, rect.length, clipVertices.items, 0, clipVertices.size, null)) continue;
                    if (shouldSelect) {
                        EditorGlobals.editor.selectionMgr.selected.add(attachment);
                    }
                    this.boxedItems.add(attachment);
                }
            }
        }
        boolean allowPaths = EditorGlobals.editor.selectionMgr.canSelectOthers(activeTool, true, PathAttachmentModel.class);
        if (EditorGlobals.editor.selectionMgr.selectedVertices.notEmpty()) {
            allowPaths = false;
        }
        if (activeTool == EditorGlobals.actions.weightsTool && this.initialSelection.size == 1) {
            allowPaths = false;
        }
        if (allowPaths && !isPendingMode) {
            if (!EditorGlobals.editor.selectionMgr.selected.isEmpty() && !EditorGlobals.editor.selectionMgr.isSelectionOfType(PathAttachmentModel.class)) {
                allowPaths = false;
            }
        }
        if (allowPaths && (this.filterType == null || this.filterType == PathAttachmentModel.class) && this.initialVertices.isEmpty()) {
            PathAttachmentRenderer pathRenderer = EditorGlobals.viewport.pathRenderer;
            int pathSkeletonCount = EditorGlobals.editor.project.skeletons.size;
            for (int j = 0; j < pathSkeletonCount; ++j) {
                SkeletonModel pathSkeleton = EditorGlobals.editor.project.skeletons.get(j);
                if (createTool != null && pathSkeleton != ((BoneModel)createTool.activeTarget).skeleton || !pathSkeleton.visible) continue;
                for (AttachmentModel attachment : pathSkeleton.attachments) {
                    if (!(attachment instanceof PathAttachmentModel) || !attachment.isViewportVisible(true, true)) continue;
                    PathAttachmentModel path = (PathAttachmentModel)attachment;
                    pathRenderer.setAttachment(path);
                    int pathVertexCount = path.worldVertices.size;
                    for (int k = 2; k < pathVertexCount; k += 6) {
                        Vector2 pathPoint = pathRenderer.getVertexPositionA(k);
                        if (PolygonGeometry.isPointInPolygon(rect, 8, pathPoint.x, pathPoint.y, true)) {
                            if (shouldSelect) {
                                EditorGlobals.editor.selectionMgr.selected.add(attachment);
                            }
                            this.boxedItems.add(attachment);
                            break;
                        }
                    }
                }
            }
        }
        boolean allowPoints = EditorGlobals.editor.selectionMgr.canSelectOthers(activeTool, true, PointAttachmentModel.class);
        if (allowPoints && !isPendingMode) {
            if (!EditorGlobals.editor.selectionMgr.selected.isEmpty() && !EditorGlobals.editor.selectionMgr.isSelectionOfType(PointAttachmentModel.class)) {
                allowPoints = false;
            }
        }
        if (allowPoints && (this.filterType == null || this.filterType == PointAttachmentModel.class)) {
            int pointSkeletonCount = EditorGlobals.editor.project.skeletons.size;
            for (int j = 0; j < pointSkeletonCount; ++j) {
                SkeletonModel pointSkeleton = EditorGlobals.editor.project.skeletons.get(j);
                if (createTool != null && pointSkeleton != ((BoneModel)createTool.activeTarget).skeleton || !pointSkeleton.visible) continue;
                for (AttachmentModel attachment : pointSkeleton.attachments) {
                    if (!(attachment instanceof PointAttachmentModel) || !attachment.isViewportVisible(true, true)) continue;
                    PointAttachmentModel pointAttachmentModel = (PointAttachmentModel)attachment;
                    Vector2 pointPos = pointAttachmentModel.getWorldPosition(EditorGlobals.tempVec2A);
                    if (PolygonGeometry.isPointInPolygon(rect, 8, pointPos.x, pointPos.y, true)) {
                        if (shouldSelect) {
                            EditorGlobals.editor.selectionMgr.selected.add(attachment);
                        }
                        this.boxedItems.add(attachment);
                        break;
                    }
                }
            }
        }
        if (shouldSelect) {
            if (this.boxedItems.size < this.initialSelection.size) {
                if (!EditorGlobals.editor.selectionMgr.selectedVertices.notEmpty()) {
                    boolean allBoxedSelected = true;
                    for (Object boxedItem : this.boxedItems) {
                        if (!this.initialSelection.contains(boxedItem)) {
                            allBoxedSelected = false;
                            break;
                        }
                    }
                    if (allBoxedSelected) {
                        EditorGlobals.editor.selectionMgr.selected.clear(64);
                        Object[] initialItems = this.initialSelection.orderedItems().items;
                        int initialCount = this.initialSelection.size;
                        for (int j = 0; j < initialCount; ++j) {
                            Object initialItem = initialItems[j];
                            if (this.boxedItems.contains(initialItem, true)) continue;
                            EditorGlobals.editor.selectionMgr.selected.add(initialItem);
                        }
                    }
                }
            }
        } else {
            createTool.pendingAttachments.clear();
            createTool.pendingAttachments.addAll(this.initialPending);
            int itemCount = this.boxedItems.size;
            for (int boxedIndex = 0; boxedIndex < itemCount; ++boxedIndex) {
                Object candidate = this.boxedItems.get(boxedIndex);
                if (!(candidate instanceof AttachmentModel)) continue;
                createTool.pendingAttachments.add((AttachmentModel)candidate);
            }
            if (createTool.pendingAttachments.notEmpty()) {
                for (int boxedIndex = this.boxedItems.size - 1; boxedIndex >= 0; --boxedIndex) {
                    Object entry = this.boxedItems.get(boxedIndex);
                    if (entry instanceof AttachmentModel) continue;
                    this.boxedItems.removeIndex(boxedIndex);
                }
            }
            if (this.boxedItems.size < this.initialPending.size) {
                boolean allBoxedPending = true;
                for (Object boxedEntry : this.boxedItems) {
                    if (!this.initialPending.contains(boxedEntry, true)) {
                        allBoxedPending = false;
                        break;
                    }
                }
                if (allBoxedPending) {
                    createTool.pendingAttachments.clear();
                    Object[] pendingItems = this.initialPending.items;
                    int pendingCount = this.initialPending.size;
                    for (int j = 0; j < pendingCount; ++j) {
                        AttachmentModel pendingAttachment = (AttachmentModel)pendingItems[j];
                        if (this.boxedItems.contains(pendingAttachment, true)) continue;
                        createTool.pendingAttachments.add(pendingAttachment);
                    }
                }
            }
            EditorGlobals.editor.selectionMgr.selected.clear(64);
            EditorGlobals.editor.selectionMgr.selected.addAll(this.initialSelection);
        }
        if (this.activeTarget != null && !EditorGlobals.editor.isSelected(this.activeTarget)) {
            this.activeTarget = null;
            this.hoveredTarget = null;
        }
        EditorGlobals.editor.selectionMgr.onSelectionChanged();
        EditorGlobals.tree.selectOnly(null);
    }

    private boolean containsSelectedVertex(VertexAttachmentModel attachment, int vertexIndex, Array<VertexSelection> states) {
        int size = states.size;
        for (int j = 0; j < size; ++j) {
            VertexSelection transformState = states.get(j);
            if (transformState.vertexAttachmentModel != attachment || transformState.vertexIndex != vertexIndex || transformState.weight != 1.0f) continue;
            return true;
        }
        return false;
    }

    @Override
    public final void stopDragging() {
        this.rectWidth = 0.0f;
        this.rectHeight = 0.0f;
        super.stopDragging();
    }

    @Override
    public final void onVertexSelectionChanging() {
        if (EditorGlobals.editor.selectionMgr instanceof EditorActionManager) {
            ((EditorActionManager)EditorGlobals.editor.selectionMgr).currentTool.onVertexSelectionChanging();
        } else if (EditorGlobals.editor.selectionMgr instanceof MeshEditMode) {
            MeshEditMode meshEditMode = (MeshEditMode)EditorGlobals.editor.selectionMgr;
            if (meshEditMode.savedSelectionBox != null) {
                meshEditMode.savedSelectionBox.onVertexSelectionChanging();
            }
        }
    }

    @Override
    public final void onVertexSelectionChanged() {
        if (EditorGlobals.editor.selectionMgr instanceof EditorActionManager) {
            ((EditorActionManager)EditorGlobals.editor.selectionMgr).currentTool.onVertexSelectionChanged();
        } else if (EditorGlobals.editor.selectionMgr instanceof MeshEditMode) {
            MeshEditMode meshEditMode = (MeshEditMode)EditorGlobals.editor.selectionMgr;
            if (meshEditMode.savedSelectionBox != null) {
                meshEditMode.savedSelectionBox.onVertexSelectionChanged();
            }
        }
    }

    @Override
    public final void onSelectionCleared() {
        if (EditorGlobals.editor.selectionMgr instanceof EditorActionManager) {
            ((EditorActionManager)EditorGlobals.editor.selectionMgr).currentTool.onSelectionCleared();
        }
    }

    private static boolean segmentsIntersect(float x1, float y1, float x2, float y2, float x3, float y3, float x4, float y4) {
        float denom = (y4 - y3) * (x2 - x1) - (x4 - x3) * (y2 - y1);
        if (denom == 0.0f) {
            return false;
        }
        float ua = ((x4 - x3) * (y1 - y3) - (y4 - y3) * (x1 - x3)) / denom;
        if (ua < 0.0f || ua > 1.0f) {
            return false;
        }
        float ub = ((x2 - x1) * (y1 - y3) - (y2 - y1) * (x1 - x3)) / denom;
        return !(ub < 0.0f) && !(ub > 1.0f);
    }
}

