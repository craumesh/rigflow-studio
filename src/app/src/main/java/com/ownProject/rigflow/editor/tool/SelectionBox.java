package com.ownProject.rigflow.editor.tool;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;

public class SelectionBox {
    public final int toolType;
    private Class<?>[] supportedTypes;
    public Object hoveredTarget;
    public Object activeTarget;
    public VertexAttachmentModel hoveredVertexAttachment;
    public VertexAttachmentModel hoveredEdgeAttachment;
    public int hoveredVertexIndex;
    public int hoveredEdgeIndex;
    public float hoveredEdgeX;
    public float hoveredEdgeY;
    public final Array dragItems = new Array();
    public final Vector2 dragStart = new Vector2();
    public boolean handlesLeftButton = true;
    public boolean handlesRightButton;
    public boolean handlesMiddleButton;
    public boolean isDragging;
    public boolean isAwaitingDrag;
    public boolean alwaysAwaitDrag;
    public boolean dragImmediately;
    public boolean resetDragStartOnDrag = true;
    public boolean isPressed;
    public Drawable cursor;
    public float dragThreshold = 10.0f;
    private boolean suppressNextTap;

    public SelectionBox(int toolType, Class ... types) {
        this.toolType = toolType;
        this.supportedTypes = types;
    }

    public void update() {
        this.stopDragging();
        this.isAwaitingDrag = false;
        this.hoveredTarget = null;
    }

    public boolean keyDown(int keycode) {
        return false;
    }

    public boolean keyUp(int keycode) {
        return false;
    }

    public boolean onDragStart() {
        return true;
    }

    public void onDrag(Vector2 worldPos) {
    }

    public void onDragEnd() {
    }

    public void onMouseMoved(Vector2 worldPos, boolean isOffscreen) {
    }

    public void render() {
    }

    public void act(float delta) {
    }

    public boolean isOverHandle() {
        return false;
    }

    public final boolean hasHoveredVertex() {
        return this.hoveredVertexAttachment != null;
    }

    public final boolean hasHoveredEdge() {
        return this.hoveredEdgeAttachment != null;
    }

    public boolean isHoveredVertex(VertexAttachmentModel attachment, int vertexIndex) {
        return this.hoveredVertexAttachment == attachment && this.hoveredVertexIndex == vertexIndex;
    }

    public final boolean supportsType(Class<?> type) {
        if (this.supportedTypes == null) {
            return true;
        }
        Class<?>[] types = this.supportedTypes;
        int typeCount = this.supportedTypes.length;
        for (int j = 0; j < typeCount; ++j) {
            Class<?> supported = types[j];
            if (type != supported) continue;
            return true;
        }
        return false;
    }

    public void setActiveTarget(Object target) {
        if (target != null && !this.supportsType(target.getClass())) {
            throw new IllegalArgumentException("Invalid selection for " + this.getClass().getSimpleName() + ": " + target.getClass().getName());
        }
        if (this.activeTarget == target) {
            return;
        }
        this.hoveredTarget = this.activeTarget = target;
        if (this.activeTarget == null && !(this instanceof PoseSelectionBox)) {
            this.stopDragging();
        }
        EditorGlobals.ui.updateToolbar();
    }

    public void startDragging(float x, float y) {
        Vector2 worldPos = EditorGlobals.editor.screenToWorld(x, y);
        if (this.resetDragStartOnDrag) {
            this.dragStart.set(worldPos);
        }
        this.isDragging = true;
        this.captureDragItems();
        if (!this.onDragStart()) {
            this.isAwaitingDrag = false;
            this.isDragging = false;
        } else {
            this.onDrag(worldPos);
        }
        EditorGlobals.ui.updateToolbar();
    }

    public void stopDragging() {
        this.isAwaitingDrag = false;
        if (!this.isDragging) {
            return;
        }
        this.isDragging = false;
        if (this.activeTarget != null) {
            this.onDragEnd();
        }
        EditorGlobals.ui.updateToolbar();
    }

    protected final void captureDragItems() {
        this.dragItems.clear();
        for (Object item : EditorGlobals.editor.selectionMgr.selected.orderedItems().toArray()) {
            this.dragItems.add(item);
        }
    }

    private void selectVertex(VertexAttachmentModel attachment, int vertexIndex, boolean isSelected, boolean isToggle) {
        if (attachment == null) {
            throw new IllegalArgumentException("polygon cannot be null.");
        }
        if (EditorGlobals.editor.selectionMgr.isEdgeSelection) {
            EditorGlobals.editor.selectionMgr.clear();
        }
        if (isToggle) {
            if (isSelected) {
                EditorGlobals.editor.selectionMgr.deselectVertex(attachment, vertexIndex, true);
            } else {
                EditorGlobals.editor.selectionMgr.selectVertex(attachment, vertexIndex, 1.0f, true);
            }
        } else if (!isSelected) {
            EditorGlobals.editor.selectionMgr.clear();
            EditorGlobals.editor.selectionMgr.selectVertex(attachment, vertexIndex, 1.0f, true);
        }
        EditorGlobals.editor.selectionMgr.isEdgeSelection = false;
    }

    public boolean selectHoveredVertices(boolean skipIfSelected) {
        if (!EditorGlobals.editor.selectionMgr.canSelectVertices) {
            return false;
        }
        VertexAttachmentModel vertexAttachment = this.hoveredVertexAttachment;
        VertexAttachmentModel edgeAttachment = this.hoveredEdgeAttachment;
        if (vertexAttachment != null) {
            boolean isSelected = EditorGlobals.editor.selectionMgr.isVertexSelected(vertexAttachment, this.hoveredVertexIndex, true);
            if (isSelected && skipIfSelected) {
                return false;
            }
            this.selectVertex(vertexAttachment, this.hoveredVertexIndex, isSelected, EditorGlobals.isCtrlDown());
            this.onVertexSelectionChanging();
            this.onVertexSelectionChanged();
            return true;
        }
        if (edgeAttachment != null) {
            int startVertex = edgeAttachment.edges.get(this.hoveredEdgeIndex);
            int endVertex = edgeAttachment.edges.get(this.hoveredEdgeIndex + 1);
            boolean bothSelected = EditorGlobals.editor.selectionMgr.isVertexSelected(edgeAttachment, startVertex, true) && EditorGlobals.editor.selectionMgr.isVertexSelected(edgeAttachment, endVertex, true);
            boolean isToggle = EditorGlobals.isCtrlDown();
            if (edgeAttachment instanceof MeshAttachmentModel && EditorGlobals.isShiftDown()) {
                if (!isToggle) {
                    bothSelected = false;
                }
                this.selectVertex(edgeAttachment, startVertex, bothSelected, isToggle);
                this.selectVertex(edgeAttachment, endVertex, bothSelected, true);
                MeshAttachmentModel mesh = (MeshAttachmentModel)edgeAttachment;
                IntArray path = mesh.walkEdgePath(startVertex, endVertex);
                for (int i = 0, n = path.size; i < n; ++i) {
                    this.selectVertex(edgeAttachment, path.get(i), bothSelected, true);
                }
                path = mesh.walkEdgePath(endVertex, startVertex);
                for (int i = 0, n = path.size; i < n; ++i) {
                    this.selectVertex(edgeAttachment, path.get(i), bothSelected, true);
                }
                this.suppressNextTap = true;
            } else {
                if (bothSelected && skipIfSelected) {
                    return false;
                }
                this.selectVertex(edgeAttachment, startVertex, bothSelected, isToggle);
                this.selectVertex(edgeAttachment, endVertex, bothSelected, true);
            }
            this.onVertexSelectionChanging();
            this.onVertexSelectionChanged();
            return true;
        }
        return false;
    }

    public void touchDown(float x, float y, int button) {
        this.isPressed = true;
        if (EditorGlobals.isRightButton(button)) {
            this.stopDragging();
            return;
        }
        this.suppressNextTap = false;
        boolean selectedVertex = !EditorGlobals.isCtrlDown() && this.selectHoveredVertices(true);
        this.dragStart.set(EditorGlobals.editor.screenToWorld(x, y));
        if (this.activeTarget != null) {
            this.isAwaitingDrag = !this.dragImmediately && (this.alwaysAwaitDrag || selectedVertex || this.hoveredTarget != null && this.hoveredTarget != this.activeTarget);
            if (!this.isAwaitingDrag) {
                this.isDragging = true;
                this.captureDragItems();
                this.onDragStart();
            }
        } else {
            this.isAwaitingDrag = true;
        }
    }

    public boolean tap(float x, float y, int count, int button) {
        if (!EditorGlobals.isLeftButton(button)) {
            return false;
        }
        if (this.suppressNextTap) {
            return false;
        }
        boolean wasDragging = this.isDragging;
        this.stopDragging();
        if (this.isAwaitingDrag && wasDragging) {
            return false;
        }
        if (this.hoveredTarget instanceof AttachmentModel && !((AttachmentModel)this.hoveredTarget).isViewportVisible(true, EditorGlobals.editor.animateMode)) {
            EditorGlobals.tree.selectOnly(this.hoveredTarget);
            return false;
        }
        boolean isCtrlDown = EditorGlobals.isCtrlDown();
        if (this.activeTarget != null && isCtrlDown) {
            if (this.hoveredTarget != null && EditorGlobals.editor.selectionMgr.findConflictingClass(this.hoveredTarget) == null) {
                EditorGlobals.editor.selectionMgr.toggleSelected(this.hoveredTarget);
            }
            EditorGlobals.editor.selectionMgr.updateHover();
            EditorGlobals.tree.selectOnly(null);
            return true;
        }
        if (this.hoveredTarget != null && this.activeTarget != this.hoveredTarget) {
            Object hoveredAttachment = EditorGlobals.actions.hoveredAttachment;
            EditorGlobals.editor.selectionMgr.selectOnly(this.hoveredTarget);
            EditorGlobals.editor.selectionMgr.updateHover();
            EditorGlobals.tree.selectOnly(hoveredAttachment);
            return true;
        }
        if (count == 2) {
            EditorGlobals.editor.selectionMgr.clearSelection();
            EditorGlobals.editor.selectionMgr.updateHover();
            EditorGlobals.tree.selectOnly(null);
            return true;
        }
        if (this.hoveredTarget != null) {
            EditorGlobals.tree.selectOnly(EditorGlobals.actions.hoveredAttachment);
        }
        if (!isCtrlDown) {
            boolean hadVertexSelection = EditorGlobals.editor.selectionMgr.selectedVertices.notEmpty();
            EditorGlobals.editor.selectionMgr.clear();
            if (this.hoveredVertexAttachment != null) {
                EditorGlobals.editor.selectionMgr.selectVertex(this.hoveredVertexAttachment, this.hoveredVertexIndex, 1.0f, true);
            } else if (this.hoveredEdgeAttachment != null) {
                int startVertex = this.hoveredEdgeAttachment.edges.get(this.hoveredEdgeIndex);
                int endVertex = this.hoveredEdgeAttachment.edges.get(this.hoveredEdgeIndex + 1);
                EditorGlobals.editor.selectionMgr.selectVertex(this.hoveredEdgeAttachment, startVertex, 1.0f, true);
                EditorGlobals.editor.selectionMgr.selectVertex(this.hoveredEdgeAttachment, endVertex, 1.0f, true);
            } else {
                EditorGlobals.editor.selectionMgr.updateHover();
            }
            if (!hadVertexSelection || this.hoveredVertexAttachment == null && this.hoveredEdgeAttachment == null) {
                this.onSelectionCleared();
            } else {
                this.onVertexSelectionChanging();
                this.onVertexSelectionChanged();
            }
        }
        return false;
    }

    public void touchUp(int button) {
        this.isPressed = false;
        if (button != Input.Buttons.LEFT) {
            return;
        }
        this.stopDragging();
        this.dragItems.clear();
        EditorGlobals.editor.selectionMgr.updateHover();
    }

    public void touchDragged(int screenX, int screenY) {
        Vector2 worldPos = EditorGlobals.editor.screenToWorld(screenX, screenY);
        if (this.isAwaitingDrag) {
            if (worldPos.dst2(this.dragStart) <= this.dragThreshold * EditorGlobals.ui.topBar.viewportZoomPanel.targetZoom * (this.dragThreshold * EditorGlobals.ui.topBar.viewportZoomPanel.targetZoom)) {
                return;
            }
            if (this.selectHoveredAndDrag(screenX, screenY)) {
                return;
            }
            if (this.activeTarget == null) {
                return;
            }
            this.isAwaitingDrag = false;
            this.hoveredTarget = null;
            this.startDragging(screenX, screenY);
        } else {
            if (!this.isDragging) {
                return;
            }
            this.onDrag(worldPos);
        }
        EditorGlobals.ui.updateToolbar();
    }

    public boolean selectHoveredAndDrag(int screenX, int screenY) {
        Object target = this.hoveredTarget;
        if (target != null && !EditorGlobals.editor.isSelected(target) && !this.isOverHandle()) {
            this.stopDragging();
            if (target instanceof AttachmentModel && !((AttachmentModel)target).isViewportVisible(true, EditorGlobals.editor.animateMode)) {
                return false;
            }
            EditorGlobals.editor.selectionMgr.selectOnly(target);
            EditorGlobals.tree.selectOnly(null);
            if (EditorGlobals.editor.selectionMgr.selectionBox.activeTarget != null) {
                EditorGlobals.editor.selectionMgr.selectionBox.startDragging(screenX, screenY);
            }
            return true;
        }
        return false;
    }

    public void mouseMoved(float x, float y) {
        if (this.activeTarget == null) {
            return;
        }
        Vector2 worldPos = EditorGlobals.editor.screenToWorld(x, y);
        this.onMouseMoved(worldPos, x == Integer.MAX_VALUE);
    }

    public boolean nudge(float x, float y, boolean shouldUpdateToolbar) {
        return false;
    }

    public void onVertexSelectionChanging() {
    }

    public void onVertexSelectionChanged() {
    }

    public void onSelectionCleared() {
    }

    public static Object resolvePickTarget(Object target, boolean checkVisibility) {
        if (target instanceof DrawOrderEntryModel) {
            target = ((DrawOrderEntryModel)target).slotModel;
        }
        if (target instanceof IkConstraintModel) {
            target = ((IkConstraintModel)target).targetBone;
        }
        if (target instanceof TransformConstraintModel) {
            target = ((TransformConstraintModel)target).targetBone;
        }
        if (target instanceof PathConstraintModel) {
            target = ((PathConstraintModel)target).targetSlot;
        }
        if (target instanceof SlotModel) {
            SlotModel slot = (SlotModel)target;
            target = slot.getCurrentAttachment();
            if (target == null) {
                target = slot.bone;
            }
        }
        if (target instanceof AttachmentModel) {
            AttachmentModel attachment = (AttachmentModel)target;
            if (!attachment.isCurrentAttachment()) {
                target = attachment.slot.bone;
            } else if (target instanceof SkinPlaceholderModel) {
                SkinPlaceholderModel placeholder = (SkinPlaceholderModel)target;
                target = placeholder.getCurrentSkinAttachment();
                if (target == null) {
                    target = placeholder.slot.bone;
                }
            }
            if (!attachment.isViewportVisible(checkVisibility, checkVisibility && EditorGlobals.editor.animateMode)) {
                target = attachment.slot.bone;
            }
        }
        if (target instanceof SkeletonModel) {
            SkeletonModel skeleton = (SkeletonModel)target;
            if (skeleton.bones.isEmpty()) {
                return null;
            }
            target = skeleton.bones.first();
        }
        if (target instanceof BoneModel && checkVisibility) {
            BoneModel bone = (BoneModel)target;
            if (!bone.active) {
                return null;
            }
            if (!bone.visible) {
                return null;
            }
        }
        if (!(target instanceof BoneModel) && !(target instanceof AttachmentModel)) {
            return null;
        }
        return target;
    }

    public static BoneModel resolveBone(Object target) {
        Object resolved = SelectionBox.resolvePickTarget(target, false);
        if (resolved instanceof AttachmentModel) {
            resolved = ((AttachmentModel)resolved).slot.bone;
        }
        return resolved instanceof BoneModel ? (BoneModel)resolved : null;
    }

    public static SlotModel findSlot(Object target) {
        if (target instanceof DrawOrderEntryModel) {
            target = ((DrawOrderEntryModel)target).slotModel;
        }
        if (target instanceof AttachmentModel) {
            target = ((AttachmentModel)target).slot;
        }
        return target instanceof SlotModel ? (SlotModel)target : null;
    }
}

