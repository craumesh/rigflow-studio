package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;

/**
 * Facade delegating animation key state evaluation, key writing, auto-key coordination, and Bezier curve splitting to
 * focused collaborators while preserving existing static entry points and {@code STATE_*} constants.
 */
public final class AnimationKeyStateManager {
    public static final int STATE_UNCHANGED = 1;
    public static final int STATE_KEYED = 2;
    public static final int STATE_MODIFIED = 3;
    public static final int STATE_NONE = 4;
    private static final int[] ALL_STATES = new int[]{STATE_UNCHANGED, STATE_KEYED, STATE_MODIFIED, STATE_NONE};

    public static int[] getAllStates() {
        return ALL_STATES.clone();
    }

    public static void refreshKeyStates() {
        KeyStateEvaluator.refreshKeyStates();
    }

    public static void clearKeyStates() {
        KeyStateEvaluator.clearKeyStates();
    }

    public static void refreshSlotPanel() {
        KeyStateEvaluator.refreshSlotPanel();
    }

    public static int getSlotColorState(SlotModel slotModel, AnimationModel animationModel) {
        return KeyStateEvaluator.getSlotColorState(slotModel, animationModel);
    }

    public static int getSelectedBonesState(Class<?> timelineClass) {
        return KeyStateEvaluator.getSelectedBonesState(timelineClass);
    }

    public static FloatArray computeDeformedVertices(VertexAttachmentModel vertexAttachmentModel, AnimationModel animationModel, float frame) {
        return KeyStateEvaluator.computeDeformedVertices(vertexAttachmentModel, animationModel, frame);
    }

    public static void refreshDrawOrderState(SkeletonModel skeletonModel) {
        KeyStateEvaluator.refreshDrawOrderState(skeletonModel);
    }

    public static void refreshKeyStatesRecursive(ItemTreeNode itemTreeNode) {
        KeyStateEvaluator.refreshKeyStatesRecursive(itemTreeNode);
    }

    public static void refreshKeyState(Object model) {
        KeyStateEvaluator.refreshKeyState(model);
    }

    public static void refreshNodeKeyState(ItemTreeNode itemTreeNode) {
        KeyStateEvaluator.refreshNodeKeyState(itemTreeNode);
    }

    public static int getPathPositionState(PathConstraintModel pathConstraint, float frame) {
        return KeyStateEvaluator.getPathPositionState(pathConstraint, frame);
    }

    public static int getPathSpacingState(PathConstraintModel pathConstraint, float frame) {
        return KeyStateEvaluator.getPathSpacingState(pathConstraint, frame);
    }

    public static int getPathMixState(PathConstraintModel pathConstraint, float frame) {
        return KeyStateEvaluator.getPathMixState(pathConstraint, frame);
    }

    public static void commitChanges() {
        AutoKeyCoordinator.commitChanges();
    }

    public static void scheduleAutoKey(boolean deferred) {
        AutoKeyCoordinator.scheduleAutoKey(deferred);
    }

    public static void keyVisibleTimelines() {
        AutoKeyCoordinator.keyVisibleTimelines();
    }

    public static void keyChangedNodes(Array<ItemTreeNode> nodes) {
        AutoKeyCoordinator.keyChangedNodes(nodes);
    }

    public static void autoKeyChanges() {
        AutoKeyCoordinator.autoKeyChanges();
    }

    public static void keySelectedBones(Class<?> timelineClass) {
        AutoKeyCoordinator.keySelectedBones(timelineClass);
    }

    public static void keySelection() {
        AutoKeyCoordinator.keySelection();
    }

    public static void keyBoneScale(BoneModel boneModel) {
        AnimationKeyWriter.keyBoneScale(boneModel);
    }

    public static void keyBoneTranslate(BoneModel boneModel) {
        AnimationKeyWriter.keyBoneTranslate(boneModel);
    }

    public static void keyBoneRotate(BoneModel boneModel) {
        AnimationKeyWriter.keyBoneRotate(boneModel);
    }

    public static void keyBoneShear(BoneModel boneModel) {
        AnimationKeyWriter.keyBoneShear(boneModel);
    }

    public static void keyDeform(VertexAttachmentModel vertexAttachmentModel) {
        AnimationKeyWriter.keyDeform(vertexAttachmentModel);
    }

    public static void keyPathPosition(PathConstraintModel pathConstraintModel) {
        AnimationKeyWriter.keyPathPosition(pathConstraintModel);
    }

    public static void keyPathSpacing(PathConstraintModel pathConstraintModel) {
        AnimationKeyWriter.keyPathSpacing(pathConstraintModel);
    }

    public static void keyPathMix(PathConstraintModel pathConstraintModel) {
        AnimationKeyWriter.keyPathMix(pathConstraintModel);
    }

    public static void keySlotColor(SlotModel slotModel) {
        AnimationKeyWriter.keySlotColor(slotModel);
    }

    public static void keySlotAttachments(Array<? extends EditorModelBase> slots) {
        AnimationKeyWriter.keySlotAttachments(slots);
    }

    public static void splitNeighborCurve(TimelineModel timelineModel, AnimationKey newKey) {
        BezierCurveSplitter.splitNeighborCurve(timelineModel, newKey);
    }
}
