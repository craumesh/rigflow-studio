package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.OrderedSet;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.MeshEditMode;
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
import com.ownProject.rigflow.editor.playback.PlaybackViewportBounds;
import com.ownProject.rigflow.editor.viewport.PathAttachmentRenderer;
import com.ownProject.rigflow.editor.viewport.ViewportToolRenderer;

public abstract class SelectionManager {
    private static VertexSelection vertexHit = new VertexSelection();
    private static EdgeHitResult edgeHit = new EdgeHitResult();
    public SelectionBox selectionBox;
    public PoseSelectionBox poseSelectionBox;
    public boolean canSelectVertices = true;
    public final OrderedSet selected = new OrderedSet();
    public final Array<VertexSelection> selectedVertices = new Array<>();
    public boolean isEdgeSelection;
    public float vertexHitRadius = 19.0f;
    public float edgeHitRadius = 18.0f;
    private Vector2 stagePoint = new Vector2();
    public int activeButton = -1;

    public SelectionManager() {
        this.poseSelectionBox = new PoseSelectionBox();
    }

    public void activate() {
    }

    private boolean handlesButton(int button) {
        return this.selectionBox.handlesLeftButton && EditorGlobals.isLeftButton(button) || this.selectionBox.handlesRightButton && EditorGlobals.isRightButton(button) || this.selectionBox.handlesMiddleButton && EditorGlobals.isMiddleButton(button);
    }

    public void touchDown(float x, float y, int pointer, int button) {
        if (this.activeButton == -1 && this.handlesButton(button)) {
            this.activeButton = button;
            this.selectionBox.touchDown(x, y, button);
        }
    }

    public boolean tap(float x, float y, int count, int button) {
        if (!this.handlesButton(button)) {
            return false;
        }
        return this.selectionBox.tap(x, y, count, button);
    }

    public boolean touchUp(int screenX, int screenY, int pointer, int button) {
        if (this.activeButton == button) {
            this.selectionBox.touchUp(button);
            this.activeButton = -1;
        }
        return false;
    }

    public boolean keyDown(int keycode) {
        return this.selectionBox.keyDown(keycode);
    }

    public boolean keyUp(int keycode) {
        return this.selectionBox.keyUp(keycode);
    }

    public final void updateHover() {
        this.updateHoverAt(Gdx.input.getX(), Gdx.input.getY());
    }

    public final void updateHoverAt(float x, float y) {
        this.selectionBox.hoveredTarget = null;
        this.selectionBox.hoveredVertexAttachment = null;
        this.selectionBox.hoveredEdgeAttachment = null;
        if (EditorGlobals.ui.topBar.viewportZoomPanel.isPanning || EditorGlobals.ui.topBar.viewportZoomPanel.isGesturePanning) {
            return;
        }
        EditorGlobals.stage.screenToStageCoordinates(this.stagePoint.set(x, y));
        if (EditorGlobals.stage.hit(this.stagePoint.x, this.stagePoint.y, true) != null) {
            return;
        }
        Vector2 worldPos = EditorGlobals.editor.screenToWorld(x, y);
        float scale = EditorGlobals.viewport.camera.zoom * EditorGlobals.editor.uiScale;
        this.updateHoverTarget(worldPos, scale);
        this.selectionBox.mouseMoved(x, y);
    }

    public void updateHoverTarget(Vector2 point, float tolerance) {
    }

    public final void setSelectionBox(SelectionBox tool, boolean refreshHover, boolean resetTool) {
        if (this.selectionBox == tool) {
            return;
        }
        if (this.selectionBox != null) {
            this.selectionBox.stopDragging();
        }
        this.selectionBox = tool;
        this.onSelectionChanged();
        if (resetTool) {
            this.selectionBox.update();
        }
        if (refreshHover) {
            this.updateHoverAt(Gdx.input.getX(), Gdx.input.getY());
        }
        EditorGlobals.ui.updateToolbar();
    }

    public final void selectOnly(Object item) {
        if (item == null) {
            throw new IllegalArgumentException("object cannot be null.");
        }
        this.clear();
        this.selected.clear(64);
        this.selected.add(item);
        this.onSelectionChanged();
    }

    public final void addFirst(Object item) {
        if (item == null) {
            throw new IllegalArgumentException("object cannot be null.");
        }
        if (this.selected.contains(item)) {
            return;
        }
        Object[] items = this.selected.orderedItems().items;
        int count = this.selected.size;
        for (int j = 0; j < count; ++j) {
            Object existing = items[j];
            if (item.getClass() == existing.getClass()) continue;
            throw new IllegalArgumentException("Invalid selection: " + item.getClass().getSimpleName() + " added to " + existing.getClass().getSimpleName() + " selection");
        }
        this.selected.add(item, 0);
        this.onSelectionChanged();
    }

    public Class<?> findConflictingClass(Object item) {
        Class<?> itemClass = item.getClass();
        Object[] items = this.selected.orderedItems().items;
        int count = this.selected.size;
        for (int j = 0; j < count; ++j) {
            if (itemClass == items[j].getClass()) continue;
            return items[j].getClass();
        }
        return null;
    }

    public final boolean toggleSelected(Object item) {
        if (item == null) {
            throw new IllegalArgumentException("object cannot be null.");
        }
        int index = this.selected.orderedItems().indexOf(item, true);
        boolean added = true;
        if (index != -1) {
            this.selected.remove(item);
            added = false;
        } else {
            Class<?> conflictClass = this.findConflictingClass(item);
            if (conflictClass != null) {
                throw new IllegalArgumentException("Invalid selection: " + item.getClass().getSimpleName() + " added to " + conflictClass.getSimpleName() + " selection.");
            }
            this.selected.add(item);
        }
        this.onSelectionChanged();
        return added;
    }

    public void clearSelection() {
        this.poseSelectionBox.weightsHintTask.cancel();
        EditorGlobals.editor.cancelMode();
        this.selected.clear(64);
        this.clear();
        this.onSelectionChanged();
    }

    public void onSelectionChanged() {
        if (this.selected.notEmpty()) {
            if (!this.selectionBox.supportsType(this.selected.orderedItems().first().getClass())) {
                this.clearSelection();
            }
        }
        for (int index = this.selectedVertices.size - 1; index >= 0; --index) {
            if (this.selected.contains(this.selectedVertices.get(index).vertexAttachmentModel)) continue;
            this.selectedVertices.removeIndex(index);
        }
        boolean wasInactive = this.selectionBox.activeTarget == null && !(this.selectionBox instanceof PoseSelectionBox);
        Object first = this.selected.isEmpty() ? null : this.selected.orderedItems().first();
        this.selectionBox.setActiveTarget(first);
        if (wasInactive) {
            this.selectionBox.update();
        }
    }

    public final boolean isSelectionOfType(Class<?> type) {
        if (this.selected.isEmpty()) {
            return false;
        }
        return type.isInstance(this.selected.orderedItems().first());
    }

    public String getTitle() {
        return "";
    }

    public final Array<SkeletonModel> getSelectedSkeletons() {
        Array<SkeletonModel> result = new Array<>();
        if (this.selected.notEmpty()) {
            Object[] items = this.selected.orderedItems().items;
            int count = this.selected.size;
            for (int j = 0; j < count; ++j) {
                Object item = items[j];
                SkeletonModel skeletonModel = null;
                if (item instanceof BoneModel) {
                    skeletonModel = ((BoneModel)item).skeleton;
                }
                if (item instanceof AttachmentModel) {
                    skeletonModel = ((AttachmentModel)item).getActiveSkeleton();
                }
                if (skeletonModel == null || !skeletonModel.visible || result.contains(skeletonModel, true)) continue;
                result.add(skeletonModel);
            }
        } else if (EditorGlobals.tree != null) {
            for (SkeletonModel skeleton : EditorGlobals.tree.getSelectedSkeletons()) {
                if (!skeleton.visible || result.contains(skeleton, true)) continue;
                result.add(skeleton);
            }
        }
        return result;
    }

    public final Array<VertexSelection> copyVertexSelection(Array<VertexSelection> out, VertexAttachmentModel attachment, boolean fullOnly) {
        int count = this.selectedVertices.size;
        for (int j = 0; j < count; ++j) {
            VertexSelection state = this.selectedVertices.get(j);
            if (attachment != null && state.vertexAttachmentModel != attachment || fullOnly && state.weight != 1.0f) continue;
            out.add(new VertexSelection(state));
        }
        return out;
    }

    public final void restoreVertexSelection(Array<VertexSelection> states) {
        this.selectedVertices.clear();
        int count = states.size;
        for (int j = 0; j < count; ++j) {
            VertexSelection state = states.get(j);
            if (!state.isValid()) continue;
            this.selectedVertices.add(new VertexSelection(state));
        }
    }

    public final void clear() {
        this.selectedVertices.clear();
        EditorGlobals.ui.mainToolbar.refreshTransformFields();
    }

    public void selectVertex(VertexAttachmentModel attachment, int vertexIndex, float weight, boolean applySoftSelection) {
        if (!this.canSelectVertices) {
            return;
        }
        if (attachment == null) {
            throw new IllegalArgumentException("polygon cannot be null.");
        }
        if (vertexIndex >= attachment.vertices.size) {
            return;
        }
        if (this.isEdgeSelection) {
            this.clear();
            this.isEdgeSelection = false;
        } else if (this.isVertexSelected(attachment, vertexIndex, true)) {
            return;
        }
        boolean wasEmpty = this.selectedVertices.isEmpty();
        VertexSelection existing = null;
        int count = this.selectedVertices.size;
        for (int j = 0; j < count; ++j) {
            VertexSelection state = this.selectedVertices.get(j);
            if (state.vertexAttachmentModel != attachment || state.vertexIndex != vertexIndex) continue;
            if (state.weight > weight) {
                return;
            }
            existing = state;
            state.weight = weight;
        }
        if (existing == null) {
            existing = new VertexSelection(attachment, vertexIndex, -1, weight);
            this.selectedVertices.add(existing);
        }
        float softRadius = EditorGlobals.ui.softSelectionPanel.meshsizeSlider.value / 2.0f;
        if (applySoftSelection && weight == 1.0f && softRadius > 0.0f && attachment instanceof MeshAttachmentModel && EditorGlobals.ui.softSelectionPanel.softSelectionCheckBox.isChecked()) {
            EditorGlobals.editor.softSelectionCollector.begin(this);
            EditorGlobals.editor.softSelectionCollector.collectSoftSelection(attachment, vertexIndex, softRadius, EditorGlobals.ui.softSelectionPanel.meshfeatherSlider.value / 100.0f);
            EditorGlobals.editor.softSelectionCollector.end();
        }
        if (wasEmpty) {
            EditorGlobals.ui.mainToolbar.refreshTransformFields();
        }
    }

    public final void clearVertexSelection() {
        for (int j = this.selectedVertices.size - 1; j >= 0; --j) {
            VertexSelection items = this.selectedVertices.get(j);
            if (items.weight == 1.0f) continue;
            this.selectedVertices.removeIndex(j);
        }
        float softRadius = EditorGlobals.ui.softSelectionPanel.meshsizeSlider.value / 2.0f;
        Object[] objectArray = this.selected.orderedItems().toArray();
        int count = objectArray.length;
        if (!(softRadius > 0.0f && count > 0 && objectArray[0] instanceof MeshAttachmentModel && EditorGlobals.ui.softSelectionPanel.softSelectionCheckBox.isChecked())) {
            return;
        }
        float feather = EditorGlobals.ui.softSelectionPanel.meshfeatherSlider.value / 100.0f;
        EditorGlobals.editor.softSelectionCollector.begin(this);
        int stateCount = this.selectedVertices.size;
        for (count = 0; count < stateCount; ++count) {
            VertexSelection state = this.selectedVertices.get(count);
            EditorGlobals.editor.softSelectionCollector.collectSoftSelection(state.vertexAttachmentModel, state.vertexIndex, softRadius, feather);
        }
        EditorGlobals.editor.softSelectionCollector.end();
    }

    public final void deselectVertex(VertexAttachmentModel attachment, int vertexIndex, boolean updateSoftSelection) {
        for (int j = this.selectedVertices.size - 1; j >= 0; --j) {
            VertexSelection state = this.selectedVertices.get(j);
            if (state.vertexAttachmentModel != attachment || state.vertexIndex != vertexIndex) continue;
            boolean wasLast = this.selectedVertices.size == 1;
            this.selectedVertices.removeIndex(j);
            if (!wasLast) continue;
            EditorGlobals.ui.mainToolbar.refreshTransformFields();
        }
        if (updateSoftSelection) {
            this.clearVertexSelection();
        }
    }

    public final boolean isVertexSelected(VertexAttachmentModel attachment, int vertexIndex, boolean fullOnly) {
        return this.findSelectedVertex(attachment, vertexIndex, fullOnly) != null;
    }

    public final VertexSelection findSelectedVertex(VertexAttachmentModel attachment, int vertexIndex, boolean fullOnly) {
        int count = this.selectedVertices.size;
        for (int j = 0; j < count; ++j) {
            VertexSelection state = this.selectedVertices.get(j);
            if (state.vertexAttachmentModel != attachment || state.vertexIndex != vertexIndex || fullOnly && state.weight != 1.0f) continue;
            return state;
        }
        return null;
    }

    public final void selectEdge(VertexAttachmentModel attachment, int edgeIndex) {
        if (!this.canSelectVertices) {
            return;
        }
        if (edgeIndex >= attachment.edges.size) {
            return;
        }
        if (!this.isEdgeSelection) {
            this.clear();
            this.isEdgeSelection = true;
        } else if (this.isEdgeSelected(attachment, edgeIndex)) {
            return;
        }
        boolean wasEmpty = this.selectedVertices.isEmpty();
        this.selectedVertices.add(new VertexSelection(attachment, attachment.edges.get(edgeIndex), edgeIndex, 1.0f));
        this.selectedVertices.add(new VertexSelection(attachment, attachment.edges.get(edgeIndex + 1), edgeIndex, 1.0f));
        if (wasEmpty) {
            EditorGlobals.ui.mainToolbar.refreshTransformFields();
        }
    }

    public final boolean isEdgeSelected(VertexAttachmentModel attachment, int edgeIndex) {
        int count = this.selectedVertices.size;
        for (int j = 0; j < count; ++j) {
            VertexSelection state = this.selectedVertices.get(j);
            if (state.vertexAttachmentModel != attachment || state.edgeIndex != edgeIndex) continue;
            return true;
        }
        return false;
    }

    public final BoneModel pickBone(Vector2 point, float scale, SelectionHitPriority priority) {
        boolean isWeightsTool = this.selectionBox == EditorGlobals.actions.weightsTool || this == EditorGlobals.actions && EditorGlobals.actions.currentTool == EditorGlobals.actions.weightsTool;
        if (isWeightsTool && EditorGlobals.actions.currentTool.activeTarget == null) {
            return null;
        }
        Vector2 screenPos = EditorGlobals.editor.worldToScreen(point.x, point.y);
        EditorGlobals.stage.screenToStageCoordinates(screenPos);
        for (PlaybackViewportBounds bounds : EditorGlobals.viewport.nameLabels) {
            if (!bounds.drawn || !(bounds.target instanceof BoneModel) || !bounds.contains(screenPos.x, screenPos.y)) continue;
            BoneModel bone = (BoneModel)bounds.target;
            if (isWeightsTool && !((VertexAttachmentModel)EditorGlobals.actions.weightsTool.activeTarget).weights.hasBone(bone) || !bone.exportEnabled) continue;
            return bone;
        }
        BoneModel closestBone = null;
        float segmentRadius = Math.max(3.0f, priority.segmentRadius) * scale * 1.4f;
        float pointRadius = Math.max(5.0f, priority.pointRadius) * scale * 1.4f;
        float snapRadius = Math.max(5.0f, priority.snapRadius) * scale * 1.4f;
        float closestDistance = Integer.MAX_VALUE;
        int skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(j);
            if (!skeletonModel.visible) continue;
            for (BoneModel bone : skeletonModel.bones) {
                if (!bone.active || !bone.visible || !bone.exportEnabled || isWeightsTool && !((VertexAttachmentModel)EditorGlobals.actions.weightsTool.activeTarget).weights.hasBone(bone)) continue;
                Vector2 origin = EditorGlobals.tempVec2(bone.getWorldX(), bone.getWorldY());
                if (bone.length < 1.0f) {
                    float distance = point.dst(origin);
                    if (!(distance < pointRadius)) continue;
                    closestDistance = distance;
                    closestBone = bone;
                    if (!(distance < snapRadius)) continue;
                    break;
                }
                Vector2 tip = Editor.localToWorld(bone, EditorGlobals.setTempVec2B(bone.length, 0.0f));
                float segmentDistance = Intersector.distanceSegmentPoint(origin, tip, point);
                if (!(segmentDistance < segmentRadius) || !(segmentDistance < closestDistance)) continue;
                closestDistance = segmentDistance;
                closestBone = bone;
            }
        }
        return closestBone;
    }

    public final AttachmentModel pickAttachment(Vector2 point, float scale, boolean allowRegions, boolean allowMeshes, boolean allowBoundingBoxes, boolean allowPaths, boolean allowPoints, boolean allowClipping, SelectionHitPriority pathPriority, SelectionHitPriority pointPriority) {
        BoneCreateTool createTool = null;
        if (this == EditorGlobals.actions && this.selectionBox == this.poseSelectionBox && EditorGlobals.actions.currentTool == EditorGlobals.actions.createTool && EditorGlobals.actions.currentTool.activeTarget != null) {
            createTool = EditorGlobals.actions.createTool;
        }
        Vector2 screenPos = EditorGlobals.editor.worldToScreen(point.x, point.y);
        EditorGlobals.stage.screenToStageCoordinates(screenPos);
        for (PlaybackViewportBounds bounds : EditorGlobals.viewport.nameLabels) {
            if (!bounds.drawn || !(bounds.target instanceof AttachmentModel) || !bounds.contains(screenPos.x, screenPos.y)) continue;
            AttachmentModel attachment = (AttachmentModel)bounds.target;
            if (createTool != null && attachment.getActiveSkeleton() != ((BoneModel)createTool.activeTarget).skeleton || !allowBoundingBoxes && attachment instanceof BoundingBoxAttachmentModel || !allowPaths && attachment instanceof PathAttachmentModel || !allowRegions && attachment instanceof RegionAttachmentModel || !allowMeshes && attachment instanceof MeshAttachmentModel || !allowPoints && attachment instanceof PointAttachmentModel || !allowClipping && attachment instanceof ClippingAttachmentModel || !attachment.isViewportVisible(true, false)) continue;
            return attachment;
        }
        AttachmentModel closest = null;
        float pathRadius = Math.max(3.0f, pathPriority.segmentRadius) * scale * 1.4f;
        float pointRadius = Math.max(3.0f, pointPriority.pointRadius) * scale * 1.4f;
        float snapRadius = Math.max(3.0f, pointPriority.snapRadius) * scale * 1.4f;
        float closestDistance = Integer.MAX_VALUE;
        int skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(j);
            if (!skeletonModel.visible || createTool != null && skeletonModel != ((BoneModel)createTool.activeTarget).skeleton) continue;
            Object[] attachments = skeletonModel.attachments.items;
            int attachmentCount = skeletonModel.attachments.size;
            for (int k = 0; k < attachmentCount; ++k) {
                AttachmentModel attachment = (AttachmentModel)attachments[k];
                if (!allowBoundingBoxes && attachment instanceof BoundingBoxAttachmentModel || !allowPaths && attachment instanceof PathAttachmentModel || !allowRegions && attachment instanceof RegionAttachmentModel || !allowMeshes && attachment instanceof MeshAttachmentModel || !allowPoints && attachment instanceof PointAttachmentModel || !allowClipping && attachment instanceof ClippingAttachmentModel || !attachment.isViewportVisible(true, false)) continue;
                float distance = attachment.getHitDistance(point);
                if (distance < 0.0f || !(distance < closestDistance) || attachment instanceof PathAttachmentModel && distance >= pathRadius || attachment instanceof PointAttachmentModel && distance >= pointRadius) continue;
                closestDistance = distance;
                closest = attachment;
                if (attachment instanceof PointAttachmentModel && distance < snapRadius) break;
            }
        }
        return closest;
    }

    public final VertexSelection pickVertex(Vector2 point, float scale) {
        return this.pickVertexIn(point, scale, this.selected.orderedItems());
    }

    public final VertexSelection pickVertexIn(Vector2 point, float scale, Iterable<?> candidates) {
        ViewportToolRenderer vertexRenderer = this.getVertexRenderer();
        PathAttachmentRenderer pathRenderer = EditorGlobals.viewport.pathRenderer;
        boolean skipMeshes = EditorGlobals.isShiftDown();
        SelectionManager.vertexHit.vertexAttachmentModel = null;
        float radius = this.vertexHitRadius * scale;
        for (Object entry : candidates) {
            if (!(entry instanceof VertexAttachmentModel)) continue;
            VertexAttachmentModel attachment = (VertexAttachmentModel)entry;
            if ((!(this instanceof MeshEditMode) || attachment != ((MeshEditMode)this).meshAttachmentModel) && !EditorGlobals.editor.isSelected(entry)) continue;
            ViewportToolRenderer renderer = vertexRenderer;
            if (attachment instanceof MeshAttachmentModel) {
                if (skipMeshes) {
                    continue;
                }
            } else if (attachment instanceof PathAttachmentModel) {
                renderer = pathRenderer;
            }
            renderer.setAttachment(attachment);
            int vertexCount = attachment.vertices.size;
            for (int j = 0; j < vertexCount; j += 2) {
                radius = renderer.pickVertex(j, point, radius, vertexHit);
            }
        }
        return SelectionManager.vertexHit.vertexAttachmentModel == null ? null : vertexHit;
    }

    public final EdgeHitResult pickEdge(Vector2 point, float scale) {
        ViewportToolRenderer vertexRenderer = this.getVertexRenderer();
        PathAttachmentRenderer pathRenderer = EditorGlobals.viewport.pathRenderer;
        SelectionManager.edgeHit.vertexAttachmentModel = null;
        float hitRadius = Math.max(2.0f, this.edgeHitRadius) * scale;
        float closestDistance = Integer.MAX_VALUE;
        Object[] items = this.selected.orderedItems().items;
        int count = this.selected.size;
        for (int j = 0; j < count; ++j) {
            Object entry = items[j];
            if (!(entry instanceof VertexAttachmentModel)) continue;
            VertexAttachmentModel attachment = (VertexAttachmentModel)entry;
            boolean isEditedMesh = this instanceof MeshEditMode && attachment == ((MeshEditMode)this).meshAttachmentModel;
            if (!isEditedMesh && !EditorGlobals.editor.isSelected(entry) && !attachment.isViewportVisible(true, true)) continue;
            if (!(attachment instanceof PathAttachmentModel) && attachment.vertices.size <= 4) continue;
            ViewportToolRenderer renderer = vertexRenderer;
            if (attachment instanceof PathAttachmentModel) {
                renderer = pathRenderer;
            }
            renderer.setAttachment(attachment);
            int[] edges = attachment.edges.items;
            int edgeCount = attachment.edges.size;
            for (int k = 0; k < edgeCount; k += 2) {
                int startVertex = edges[k];
                int endVertex = edges[k + 1];
                float distance = renderer.pickEdge(startVertex, endVertex, point, hitRadius, EditorGlobals.tempVec2A);
                if (!(distance < closestDistance)) continue;
                closestDistance = distance;
                SelectionManager.edgeHit.vertexAttachmentModel = attachment;
                SelectionManager.edgeHit.edgeIndex = k;
                SelectionManager.edgeHit.hitX = EditorGlobals.tempVec2A.x;
                SelectionManager.edgeHit.hitY = EditorGlobals.tempVec2A.y;
            }
        }
        return SelectionManager.edgeHit.vertexAttachmentModel == null ? null : edgeHit;
    }

    public final ViewportToolRenderer getVertexRenderer() {
        boolean useAltRenderer = !EditorGlobals.viewport.isSecondaryViewport && EditorGlobals.editor.selectionMgr instanceof MeshEditMode && MeshEditMode.meshEditDialog.isNotEditingDeformed();
        return useAltRenderer ? EditorGlobals.viewport.meshUvRenderer : EditorGlobals.viewport.vertexRenderer;
    }

    public boolean canSelectBones(SelectionBox tool, boolean requireSameType) {
        if (!EditorGlobals.prefs.selectBones) {
            return false;
        }
        return !requireSameType || this.selected.isEmpty() || this.isSelectionOfType(BoneModel.class);
    }

    public boolean canSelectRegions(SelectionBox tool, boolean requireSameType) {
        if (!EditorGlobals.prefs.selectRegions) {
            return false;
        }
        return !requireSameType || this.selected.isEmpty() || this.isSelectionOfType(RegionAttachmentModel.class);
    }

    public boolean canSelectMeshes(SelectionBox tool, boolean requireSameType) {
        if (!EditorGlobals.prefs.selectRegions) {
            return false;
        }
        return !requireSameType || this.selected.isEmpty() || this.isSelectionOfType(MeshAttachmentModel.class);
    }

    public boolean canSelectOthers(SelectionBox tool, boolean requireSameType, Class<?> type) {
        if (!EditorGlobals.prefs.selectOthers) {
            return false;
        }
        return !requireSameType || this.selected.isEmpty() || this.isSelectionOfType(type);
    }
}

