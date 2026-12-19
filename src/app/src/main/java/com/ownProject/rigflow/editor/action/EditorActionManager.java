package com.ownProject.rigflow.editor.action;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.weights.WeightsSelectionTool;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.path.PathVertexRotateTool;
import com.ownProject.rigflow.editor.path.PathVertexScaleTool;
import com.ownProject.rigflow.editor.path.PathVertexTranslateTool;
import com.ownProject.rigflow.editor.tool.BoneCreateTool;
import com.ownProject.rigflow.editor.tool.BoneRotateTool;
import com.ownProject.rigflow.editor.tool.BoneScaleTool;
import com.ownProject.rigflow.editor.tool.BoneShearTool;
import com.ownProject.rigflow.editor.tool.BoneTipTool;
import com.ownProject.rigflow.editor.tool.BoneTranslateTool;
import com.ownProject.rigflow.editor.tool.EdgeHitResult;
import com.ownProject.rigflow.editor.tool.PathConstraintPositionTool;
import com.ownProject.rigflow.editor.tool.PointRotateTool;
import com.ownProject.rigflow.editor.tool.PointTranslateTool;
import com.ownProject.rigflow.editor.tool.RegionRotateTool;
import com.ownProject.rigflow.editor.tool.RegionScaleTool;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.tool.SelectionHitPriority;
import com.ownProject.rigflow.editor.tool.SelectionManager;
import com.ownProject.rigflow.editor.tool.TransformToolType;
import com.ownProject.rigflow.editor.tool.VertexScaleTool;
import com.ownProject.rigflow.editor.tool.VertexTranslateTool;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;

public final class EditorActionManager extends SelectionManager {
    public BoneTranslateTool translateTool = new BoneTranslateTool();
    public BoneRotateTool rotateTool = new BoneRotateTool();
    public BoneScaleTool scaleTool = new BoneScaleTool();
    public BoneShearTool shearTool = new BoneShearTool();
    private BoneTipTool boneTipTool = new BoneTipTool();
    public BonePoseTool poseTool = new BonePoseTool();
    public BoneCreateTool createTool = new BoneCreateTool();
    public WeightsSelectionTool weightsTool = new WeightsSelectionTool();
    public RegionTranslateTool regionTranslateTool = new RegionTranslateTool();
    public RegionRotateTool regionRotateTool = new RegionRotateTool();
    public RegionScaleTool regionScaleTool = new RegionScaleTool();
    public PathVertexTranslateTool pathTranslateTool = new PathVertexTranslateTool();
    private PathVertexRotateTool pathRotateTool = new PathVertexRotateTool();
    private PathVertexScaleTool pathScaleTool = new PathVertexScaleTool();
    private PointTranslateTool pointTranslateTool = new PointTranslateTool();
    private PointRotateTool pointRotateTool = new PointRotateTool();
    private PathConstraintPositionTool pathConstraintPositionTool = new PathConstraintPositionTool();
    public VertexTranslateTool meshTranslateTool = new VertexTranslateTool(TransformToolType.TRANSLATE, MeshAttachmentModel.class, BoundingBoxAttachmentModel.class, ClippingAttachmentModel.class);
    private VertexRotateTool meshRotateTool = new VertexRotateTool(MeshAttachmentModel.class, BoundingBoxAttachmentModel.class, ClippingAttachmentModel.class);
    private VertexScaleTool meshScaleTool = new VertexScaleTool(MeshAttachmentModel.class, BoundingBoxAttachmentModel.class, ClippingAttachmentModel.class);
    public SelectionBox currentTool;
    public SelectionBox previousTool;
    public Object hoveredAttachment;
    public Object labelHoverTarget;
    public long rotateStateHash;
    public long translateXStateHash;
    public long translateYStateHash;
    public long scaleXStateHash;
    public long scaleYStateHash;
    public long shearXStateHash;
    public long shearYStateHash;

    public EditorActionManager() {
        this.currentTool = this.rotateTool;
        this.selectionBox = this.currentTool;
        this.previousTool = this.translateTool;
    }

    @Override
    public void touchDown(float x, float y, int pointer, int button) {
        if (EditorGlobals.editor.isPlayingAnimation() && EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame > EditorGlobals.editor.getMaxAnimationDuration()) {
            EditorGlobals.ui.dopesheet.dopesheet.timeline.playBackwardButton.setChecked(false);
            EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton.setChecked(false);
        }
        boolean nothingTargeted = this.selectionBox.activeTarget == null && this.selectionBox.hoveredTarget == null || !EditorGlobals.advancedPrefs.mouseMiddlePans && EditorGlobals.isMiddleButton(button);
        if (EditorGlobals.editor.isPlayingAnimation() && this.selectionBox != this.weightsTool || nothingTargeted && this.selectionBox != this.poseTool && this.selectionBox != this.createTool && this.selectionBox != this.shearTool || this.selectionBox == this.weightsTool && EditorGlobals.ui.weightsPanel.isDirectMode() && this.selectedVertices.isEmpty() && !this.selectionBox.hasHoveredVertex()) {
            if (this.selectionBox == this.weightsTool && EditorGlobals.ui.weightsPanel.isDirectMode() && this.selectionBox.hoveredTarget == null) {
                WeightsSelectionTool weights = this.weightsTool;
                if (weights.activeTarget != null && !((VertexAttachmentModel)weights.activeTarget).weighted && !EditorGlobals.editor.selectionMgr.poseSelectionBox.weightsHintTask.isScheduled()) {
                    EditorGlobals.ui.showToast(EditorGlobals.localize("To adjust weights, first bind two or more bones in the Weights view."));
                }
            }
            this.setSelectionBox(this.poseSelectionBox, true, true);
        }
        super.touchDown(x, y, pointer, button);
    }

    @Override
    public boolean touchUp(int screenX, int screenY, int pointer, int button) {
        if (!EditorGlobals.isCtrlDown()) {
            this.restoreCurrentTool();
        }
        EditorGlobals.actions.poseSelectionBox.filterType = null;
        return super.touchUp(screenX, screenY, pointer, button);
    }

    @Override
    public boolean tap(float x, float y, int count, int button) {
        if (count == 2 && EditorGlobals.isLeftButton(button) && (this.selectionBox != this.poseSelectionBox || this.currentTool != this.createTool)) {
            this.restoreCurrentTool();
        }
        if (EditorGlobals.isRightButton(button) && this.switchToPreviousTool()) {
            return true;
        }
        return super.tap(x, y, count, button);
    }

    public boolean switchToPreviousTool() {
        if (EditorGlobals.isLeftButtonPressed()) {
            return false;
        }
        if (this.selectionBox.isDragging) {
            return false;
        }
        if (this.selectionBox == this.poseSelectionBox) {
            return false;
        }
        ImageTextButton previousToolButton = EditorGlobals.ui.mainToolbar.getToolButton(this.previousTool);
        if (previousToolButton != null) {
            if (previousToolButton.isDisabled()) {
                return false;
            }
        }
        if (previousToolButton != null && !previousToolButton.isChecked()) {
            previousToolButton.setChecked(true);
        } else {
            this.setTool(this.previousTool);
        }
        return true;
    }

    @Override
    public boolean keyDown(int keycode) {
        if (EditorGlobals.isShiftKey(keycode)) {
            this.updateHover();
        }
        if (EditorGlobals.isCtrlKey(keycode)) {
            this.setSelectionBox(this.poseSelectionBox, true, true);
            return true;
        }
        return super.keyDown(keycode);
    }

    @Override
    public boolean keyUp(int keycode) {
        if (EditorGlobals.isShiftKey(keycode)) {
            this.updateHover();
        }
        if (EditorGlobals.isCtrlKey(keycode)) {
            if (this.selectionBox != this.currentTool) {
                this.restoreCurrentTool();
            } else {
                this.updateHover();
            }
            return true;
        }
        return super.keyUp(keycode);
    }

    @Override
    public void updateHoverTarget(Vector2 position, float scale) {
        this.hoveredAttachment = null;
        boolean ctrlDown = EditorGlobals.isCtrlDown();
        boolean canHoverBones = this.canSelectBones(this.currentTool, ctrlDown);
        boolean canHoverRegions = this.canSelectRegions(this.currentTool, ctrlDown);
        boolean canHoverMeshes = this.canSelectMeshes(this.currentTool, ctrlDown);
        boolean canHoverBoundingBoxes = this.canSelectOthers(this.currentTool, ctrlDown, BoundingBoxAttachmentModel.class);
        boolean canHoverPaths = this.canSelectOthers(this.currentTool, ctrlDown, PathAttachmentModel.class);
        boolean canHoverPoints = this.canSelectOthers(this.currentTool, ctrlDown, PointAttachmentModel.class);
        boolean canHoverClipping = this.canSelectOthers(this.currentTool, ctrlDown, ClippingAttachmentModel.class);
        this.selectionBox.hoveredVertexAttachment = null;
        this.selectionBox.hoveredEdgeAttachment = null;
        if (canHoverPaths && !this.selectedVertices.notEmpty() && this.isSelectionOfType(PathAttachmentModel.class)) {
            float maxDistance = Math.max(3.0f, SelectionHitPriority.pathOnly.segmentRadius) * scale;
            float nearestDistance = Integer.MAX_VALUE;
            PathConstraintModel hoverCandidate = null;
            PathAttachmentModel nearestPathAttachment = null;
            Object[] selectedItems = this.selected.orderedItems().items;
            int selectedCount = this.selected.size;
            for (int j = 0; j < selectedCount; ++j) {
                PathAttachmentModel pathAttachmentModel = (PathAttachmentModel)selectedItems[j];
                if (!pathAttachmentModel.hasEnoughVertices()) continue;
                SlotModel slot = pathAttachmentModel.slot;
                Array<PathConstraintModel> pathConstraints = slot.skeleton.pathConstraints;
                int constraintCount = pathConstraints.size;
                for (int k = 0; k < constraintCount; ++k) {
                    PathConstraintModel pathConstraint = pathConstraints.get(k);
                    if (pathConstraint.targetSlot != slot) continue;
                    float[] positions = pathAttachmentModel.computePositionAt(pathConstraint.getPosition(), pathConstraint.positionMode, false);
                    float distance = position.dst(positions[0], positions[1]);
                    if (!(distance < maxDistance) || !(distance < nearestDistance)) continue;
                    nearestDistance = distance;
                    hoverCandidate = pathConstraint;
                    nearestPathAttachment = pathAttachmentModel;
                }
            }
            if (this.selectionBox == this.pathConstraintPositionTool) {
                if (hoverCandidate == null) {
                    this.restoreCurrentTool();
                }
            } else if ((this.selectionBox == this.pathRotateTool || this.selectionBox == this.pathScaleTool || this.selectionBox == this.pathTranslateTool) && hoverCandidate != null) {
                this.pathConstraintPositionTool.pathAttachmentModel = nearestPathAttachment;
                this.pathConstraintPositionTool.pathConstraintModel = hoverCandidate;
                this.setSelectionBox(this.pathConstraintPositionTool, true, true);
            }
        } else if (this.selectionBox == this.pathConstraintPositionTool) {
            this.restoreCurrentTool();
        }
        if (!this.selectionBox.isOverHandle() && this.isSelectionOfType(AttachmentModel.class)) {
            VertexSelection transformState = this.pickVertex(position, scale);
            if (transformState != null) {
                this.selectionBox.hoveredVertexAttachment = transformState.vertexAttachmentModel;
                this.selectionBox.hoveredVertexIndex = transformState.vertexIndex;
                this.selectionBox.hoveredEdgeAttachment = null;
                canHoverBones = false;
                canHoverRegions = false;
                canHoverMeshes = false;
                canHoverBoundingBoxes = false;
                canHoverPaths = false;
                canHoverPoints = false;
                canHoverClipping = false;
            } else if (this.currentTool != this.weightsTool) {
                EdgeHitResult edgeHit = this.pickEdge(position, scale);
                if (edgeHit != null) {
                    this.selectionBox.hoveredEdgeAttachment = edgeHit.vertexAttachmentModel;
                    this.selectionBox.hoveredEdgeIndex = edgeHit.edgeIndex;
                    this.selectionBox.hoveredEdgeX = edgeHit.hitX;
                    this.selectionBox.hoveredEdgeY = edgeHit.hitY;
                    canHoverBones = false;
                    canHoverRegions = false;
                    canHoverMeshes = false;
                    canHoverBoundingBoxes = false;
                    canHoverPaths = false;
                    canHoverPoints = false;
                    canHoverClipping = false;
                }
            }
            if (this.isSelectionOfType(MeshAttachmentModel.class) && EditorGlobals.isShiftDown()) {
                canHoverBones = false;
                canHoverRegions = false;
                canHoverMeshes = false;
                canHoverBoundingBoxes = false;
                canHoverPaths = false;
                canHoverPoints = false;
                canHoverClipping = false;
            }
        }
        if (this.selectedVertices.notEmpty()) {
            if (this.selectionBox != this.weightsTool) {
                return;
            }
            canHoverRegions = false;
            canHoverMeshes = false;
            canHoverBoundingBoxes = false;
            canHoverPaths = false;
            canHoverPoints = false;
            canHoverClipping = false;
        }
        if (canHoverBones) {
            if (this.selectionBox == EditorGlobals.actions.poseTool && EditorGlobals.actions.poseTool.originHoveredBone != null) {
                this.selectionBox.hoveredTarget = EditorGlobals.actions.poseTool.originHoveredBone;
            }
            if (this.selectionBox.activeTarget instanceof BoneModel && this.selectionBox != this.poseSelectionBox) {
                if (this.selected.isEmpty() || this.isSelectionOfType(BoneModel.class)) {
                    BoneModel bone = (BoneModel)this.selectionBox.activeTarget;
                    if (this.selectionBox == this.boneTipTool) {
                        if (position.dst(Editor.localToWorld(bone, EditorGlobals.setTempVec2B(bone.length, 0.0f))) > 5.0f * scale) {
                            this.restoreCurrentTool();
                        }
                    } else if (!(this.selectionBox != this.rotateTool && this.selectionBox != this.scaleTool && this.selectionBox != this.shearTool && this.selectionBox != this.translateTool || this.selectionBox.isOverHandle() || EditorGlobals.editor.animateMode)) {
                        if (position.dst(Editor.localToWorld(bone, EditorGlobals.setTempVec2B(bone.length, 0.0f))) < 5.0f * scale && position.dst(bone.getWorldX(), bone.getWorldY()) > 25.0f * scale) {
                            this.setSelectionBox(this.boneTipTool, true, true);
                        }
                    }
                }
            }
            if (this.selectionBox.hoveredTarget == null && !this.selectionBox.isDragging && !this.selectionBox.isOverHandle()) {
                SelectionHitPriority boneHitPriority = this.selectionBox == this.createTool ? (this.selectionBox.activeTarget == null ? SelectionHitPriority.boneOnlyNoSelection : SelectionHitPriority.boneOrOther) : (canHoverRegions || canHoverMeshes || canHoverBoundingBoxes || canHoverPaths || canHoverPoints || canHoverClipping ? (this.selectionBox.activeTarget == null ? SelectionHitPriority.boneOrOtherNoSelection : SelectionHitPriority.boneOrOther) : (this.selectionBox.activeTarget == null ? SelectionHitPriority.boneOnlyNoSelection : SelectionHitPriority.boneOnly));
                this.selectionBox.hoveredTarget = this.pickBone(position, scale, boneHitPriority);
            }
        }
        if (canHoverRegions || canHoverMeshes || canHoverBoundingBoxes || canHoverPaths || canHoverPoints || canHoverClipping) {
            if (this.selectionBox.hoveredTarget == null && !this.selectionBox.isDragging && !this.selectionBox.isOverHandle()) {
                SelectionHitPriority pathHitPriority;
                SelectionHitPriority boneFallbackPriority;
                if (canHoverBones) {
                    pathHitPriority = this.selectionBox.activeTarget == null ? SelectionHitPriority.pathOrOtherNoSelection : SelectionHitPriority.pathOrOther;
                    boneFallbackPriority = this.selectionBox.activeTarget == null ? SelectionHitPriority.boneOrOtherNoSelection : SelectionHitPriority.boneOrOther;
                } else {
                    pathHitPriority = this.selectionBox.activeTarget == null ? SelectionHitPriority.pathOnlyNoSelection : SelectionHitPriority.pathOnly;
                    boneFallbackPriority = this.selectionBox.activeTarget == null ? SelectionHitPriority.boneOnlyNoSelection : SelectionHitPriority.boneOnly;
                }
                this.selectionBox.hoveredTarget = this.pickAttachment(position, scale, canHoverRegions, canHoverMeshes, canHoverBoundingBoxes, canHoverPaths, canHoverPoints, canHoverClipping, pathHitPriority, boneFallbackPriority);
            }
            if ((this.selected.isEmpty() || this.isSelectionOfType(AttachmentModel.class)) && this.selectionBox.activeTarget instanceof RegionAttachmentModel && position.dst(((RegionAttachmentModel)this.selectionBox.activeTarget).getWorldPosition(EditorGlobals.tempVec2A)) < 25.0f * scale) {
                this.selectionBox.hoveredTarget = null;
                canHoverBones = false;
            }
        }
        boolean noActiveTarget = this.selectionBox.activeTarget == null && this.selectionBox != this.createTool;
        if (noActiveTarget && this.selectionBox.hoveredTarget == null && canHoverBones && !this.selectionBox.isOverHandle()) {
            AttachmentModel attachment = this.pickAttachment(position, scale, EditorGlobals.prefs.showRegions, EditorGlobals.prefs.showRegions, EditorGlobals.prefs.showOthers, EditorGlobals.prefs.showOthers, EditorGlobals.prefs.showOthers, false, SelectionHitPriority.pathOrOther, SelectionHitPriority.boneOrOther);
            if (attachment != null && attachment.slot.bone.visible && this.selectionBox != this.weightsTool) {
                this.hoveredAttachment = attachment;
                this.selectionBox.hoveredTarget = attachment.slot.bone;
            }
        }
        if (this.selectionBox.hoveredTarget == null) {
            ItemTreeNode overNode = (ItemTreeNode)EditorGlobals.selectionHistory.getOverNode();
            Object value = null;
            if (overNode != null) {
                value = overNode.getValue();
            }
            if (value == null) {
                value = this.labelHoverTarget;
            }
            if (value != null) {
                Object pickTarget = SelectionBox.resolvePickTarget(value, false);
                if (pickTarget instanceof BoneModel) {
                    this.selectionBox.hoveredTarget = pickTarget;
                } else if (pickTarget instanceof RegionAttachmentModel && !EditorGlobals.editor.animateMode) {
                    this.selectionBox.hoveredTarget = pickTarget;
                } else if (pickTarget instanceof PointAttachmentModel && !EditorGlobals.editor.animateMode) {
                    this.selectionBox.hoveredTarget = pickTarget;
                } else if (pickTarget instanceof MeshAttachmentModel) {
                    this.selectionBox.hoveredTarget = pickTarget;
                } else if (pickTarget instanceof PathAttachmentModel) {
                    this.selectionBox.hoveredTarget = pickTarget;
                } else if (pickTarget instanceof ClippingAttachmentModel) {
                    this.selectionBox.hoveredTarget = pickTarget;
                } else if (pickTarget instanceof BoundingBoxAttachmentModel) {
                    this.selectionBox.hoveredTarget = pickTarget;
                }
                if (this.selectionBox.hoveredTarget != null && this.selectionBox.supportsType(this.selectionBox.hoveredTarget.getClass())) {
                    this.selectionBox.hoveredTarget = null;
                }
            }
        }
        EditorGlobals.ui.topBar.updateStatusLabel();
    }

    public boolean supportsTarget(SelectionBox tool, Object target) {
        if (tool.supportsType(target.getClass())) {
            return true;
        }
        if (tool.toolType == TransformToolType.ROTATE) {
            return true;
        }
        if (tool.toolType == TransformToolType.SCALE) {
            return true;
        }
        return tool.toolType == TransformToolType.TRANSLATE;
    }

    private SelectionBox getToolForTarget(SelectionBox tool, Object target) {
        if (tool.supportsType(target.getClass())) {
            return tool;
        }
        if (target instanceof RegionAttachmentModel) {
            if (tool.toolType == TransformToolType.ROTATE) {
                return this.regionRotateTool;
            }
            if (tool.toolType == TransformToolType.SCALE) {
                return this.regionScaleTool;
            }
            if (tool.toolType == TransformToolType.TRANSLATE) {
                return this.regionTranslateTool;
            }
            return this.regionRotateTool;
        }
        if (target instanceof PathAttachmentModel) {
            if (tool.toolType == TransformToolType.ROTATE) {
                return this.pathRotateTool;
            }
            if (tool.toolType == TransformToolType.SCALE) {
                return this.pathScaleTool;
            }
            if (tool.toolType == TransformToolType.TRANSLATE) {
                return this.pathTranslateTool;
            }
            return this.pathRotateTool;
        }
        if (target instanceof PointAttachmentModel) {
            if (tool.toolType == TransformToolType.ROTATE) {
                return this.pointRotateTool;
            }
            if (tool.toolType == TransformToolType.TRANSLATE) {
                return this.pointTranslateTool;
            }
            return this.pointRotateTool;
        }
        if (target instanceof MeshAttachmentModel || target instanceof BoundingBoxAttachmentModel || target instanceof ClippingAttachmentModel) {
            if (tool.toolType == TransformToolType.ROTATE) {
                return this.meshRotateTool;
            }
            if (tool.toolType == TransformToolType.SCALE) {
                return this.meshScaleTool;
            }
            if (tool.toolType == TransformToolType.TRANSLATE) {
                return this.meshTranslateTool;
            }
            return this.meshRotateTool;
        }
        if (target instanceof BoneModel) {
            if (tool.toolType == TransformToolType.ROTATE) {
                return this.rotateTool;
            }
            if (tool.toolType == TransformToolType.SCALE) {
                return this.scaleTool;
            }
            if (tool.toolType == TransformToolType.TRANSLATE) {
                return this.translateTool;
            }
            return this.rotateTool;
        }
        throw new RuntimeException("No tool for: " + target.getClass());
    }

    @Override
    public void onSelectionChanged() {
        if (this.selected.notEmpty()) {
            Object value = this.selected.orderedItems().first();
            this.selectionBox = this.getToolForTarget(this.selectionBox, value);
            this.currentTool = this.getToolForTarget(this.currentTool, value);
            if (this.selectionBox.activeTarget != null && !EditorGlobals.editor.isSelected(this.selectionBox.activeTarget)) {
                this.selectionBox.setActiveTarget(value);
            }
            if (this.selectionBox.activeTarget != null && this.selectionBox.hoveredTarget != null && this.selectionBox.activeTarget.getClass() != this.selectionBox.hoveredTarget.getClass()) {
                this.selectionBox.hoveredTarget = null;
            }
            if (this.currentTool.activeTarget != null && !EditorGlobals.editor.isSelected(this.currentTool.activeTarget)) {
                this.currentTool.setActiveTarget(value);
            }
            if (this.currentTool.activeTarget != null && this.currentTool.hoveredTarget != null && this.currentTool.activeTarget.getClass() != this.currentTool.hoveredTarget.getClass()) {
                this.currentTool.hoveredTarget = null;
            }
        }
        this.pruneSelection(false);
        if (this.selected.notEmpty()) {
            EditorGlobals.ui.updateToolbar();
            Object first = this.selected.orderedItems().first();
            if (first instanceof BoneModel) {
                BoneModel topSelected = (BoneModel)first;
                for (BoneModel bone = topSelected; bone != null; bone = bone.parent) {
                    if (EditorGlobals.editor.isSelected(bone)) {
                        topSelected = bone;
                    }
                }
                this.selected.add(topSelected, 0);
            }
        } else if (this.selectionBox.activeTarget != null) {
            this.selectionBox.setActiveTarget(null);
            if (this.selectionBox == this.poseSelectionBox) {
                this.currentTool.setActiveTarget(null);
            }
        }
        super.onSelectionChanged();
    }

    public void pruneSelection(boolean autoSelectAttachment) {
        boolean needsReselect = false;
        Object[] selectedItems = this.selected.orderedItems().items;
        for (int j = this.selected.size - 1; j >= 0; --j) {
            Object item = selectedItems[j];
            boolean shouldRemove = false;
            if (item instanceof BoneModel) {
                BoneModel bone = (BoneModel)item;
                if (!(bone.active && bone.skeleton.visible && bone.skeleton.project.skeletons.contains(bone.skeleton, true))) {
                    shouldRemove = true;
                }
            } else if (item instanceof AttachmentModel) {
                AttachmentModel attachment = (AttachmentModel)item;
                shouldRemove = !attachment.isViewportVisible(false, EditorGlobals.editor.animateMode) || !attachment.getActiveSkeleton().project.skeletons.contains(attachment.getActiveSkeleton(), true);
                if (!shouldRemove && attachment.hasSkinPlaceholder()) {
                    SkinModel activeSkin = attachment.getActiveSkeleton().skin;
                    if (activeSkin == null || attachment.skin != activeSkin || !attachment.skinPlaceholder.isCurrentAttachment()) {
                        shouldRemove = true;
                    }
                }
            }
            if (!shouldRemove) continue;
            if (this.selectionBox.activeTarget == item) {
                needsReselect = true;
                break;
            }
            this.selected.remove(item);
            needsReselect = false;
        }
        if (autoSelectAttachment && EditorGlobals.editor.animateMode && EditorGlobals.tree.uiSelection.items().size == 1) {
            ItemTreeNode itemTreeNode = EditorGlobals.tree.uiSelection.first();
            Object treeObject = itemTreeNode.getValue();
            if (treeObject instanceof AttachmentModel && (this.selected.isEmpty() || needsReselect) && (this.selectionBox.activeTarget == null || this.selectionBox.activeTarget == treeObject)) {
                SlotModel slotModel = ((AttachmentModel)treeObject).slot;
                if (slotModel.bone.active && slotModel.bone.visible) {
                    AttachmentModel attachment = slotModel.getResolvedAttachment();
                    if (attachment != null && attachment.isViewportVisible(false, EditorGlobals.editor.animateMode) && this.selectionBox.supportsType(attachment.getClass())) {
                        needsReselect = false;
                        this.selectOnly(attachment);
                        if (this.selected.size == 1 && this.selected.first() == attachment) {
                            EditorGlobals.tree.selectOnly(null);
                        }
                    }
                }
            }
        }
        if (needsReselect) {
            this.clearSelection();
        }
    }

    private void restoreCurrentTool() {
        if (this.selectionBox == this.currentTool) {
            return;
        }
        this.setSelectionBox(this.currentTool, true, false);
    }

    public void setTool(SelectionBox tool) {
        if (this.selectionBox == tool) {
            return;
        }
        if (this.selected.notEmpty()) {
            if (!this.supportsTarget(tool, this.selected.orderedItems().first())) {
                this.selected.clear(64);
            }
        }
        if (this.selectionBox != this.poseSelectionBox) {
            this.previousTool = this.selectionBox;
            if (this.previousTool == tool) {
                this.previousTool = this.currentTool;
            }
        }
        this.currentTool = tool;
        this.setSelectionBox(tool, true, true);
    }

    @Override
    public void selectVertex(VertexAttachmentModel vertexAttachment, int vertexIndex, float weight, boolean applySoftSelection) {
        if (this.currentTool == this.weightsTool && vertexAttachment instanceof VertexAttachmentModel && !vertexAttachment.weighted) {
            return;
        }
        super.selectVertex(vertexAttachment, vertexIndex, weight, applySoftSelection);
    }

    @Override
    public boolean canSelectBones(SelectionBox tool, boolean ctrlDown) {
        return super.canSelectBones(tool, ctrlDown) || this.currentTool == this.weightsTool;
    }

    @Override
    public boolean canSelectRegions(SelectionBox tool, boolean ctrlDown) {
        if (ctrlDown && (tool == this.createTool || tool == this.poseSelectionBox && this.currentTool == this.createTool) && this.createTool.activeTarget != null) {
            return EditorGlobals.prefs.selectRegions;
        }
        return super.canSelectRegions(tool, ctrlDown) && tool != this.weightsTool && tool != this.poseTool && tool != this.createTool && tool != this.shearTool;
    }

    @Override
    public boolean canSelectMeshes(SelectionBox tool, boolean ctrlDown) {
        if (ctrlDown && (tool == this.createTool || tool == this.poseSelectionBox && this.currentTool == this.createTool) && this.createTool.activeTarget != null) {
            return EditorGlobals.prefs.selectRegions;
        }
        return super.canSelectMeshes(tool, ctrlDown) && tool != this.poseTool && tool != this.createTool && tool != this.shearTool;
    }

    @Override
    public boolean canSelectOthers(SelectionBox tool, boolean ctrlDown, Class<?> attachmentType) {
        if (ctrlDown && (tool == this.createTool || tool == this.poseSelectionBox && this.currentTool == this.createTool) && this.createTool.activeTarget != null) {
            return EditorGlobals.prefs.selectOthers;
        }
        return super.canSelectOthers(tool, ctrlDown, attachmentType) && tool != this.poseTool && tool != this.createTool && tool != this.shearTool;
    }
}

