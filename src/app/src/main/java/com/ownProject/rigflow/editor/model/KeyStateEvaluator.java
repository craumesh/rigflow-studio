package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.properties.constraint.PathConstraintEditPanel;
import com.ownProject.rigflow.editor.properties.slot.MultiSlotEditPanel;
import com.ownProject.rigflow.editor.properties.slot.SlotEditPanel;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.SkeletonData;
import com.ownProject.rigflow.editor.runtime.Slot;
import com.ownProject.rigflow.editor.runtime.SlotData;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CachedBezierCurveTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CurveTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DrawOrderTimeline;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
import com.ownProject.rigflow.editor.runtime.animation.IkConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.MixBlend;
import com.ownProject.rigflow.editor.runtime.animation.MixDirection;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintMixTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintPositionTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintSpacingTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TransformConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.SkeletonImagesTreeNode;
import com.ownProject.rigflow.editor.tree.TreePanel;
import java.util.Arrays;

import static com.ownProject.rigflow.editor.model.AnimationKeyStateManager.STATE_KEYED;
import static com.ownProject.rigflow.editor.model.AnimationKeyStateManager.STATE_MODIFIED;
import static com.ownProject.rigflow.editor.model.AnimationKeyStateManager.STATE_NONE;
import static com.ownProject.rigflow.editor.model.AnimationKeyStateManager.STATE_UNCHANGED;

/**
 * Evaluates animation keyframe states (unchanged/keyed/modified/none) and refreshes tree/panel key state badges.
 */
public final class KeyStateEvaluator {
    private static final SkeletonData skeletonData;
    private static final Skeleton skeleton;
    private static final BoneData boneData;
    private static final SlotData slotData;
    private static final Slot slot;
    private static final Bone bone;
    private static CurveTimeline curveTimeline;

    private KeyStateEvaluator() {
    }

    public static void refreshKeyStates() {
        refreshSlotPanel();
        refreshPathConstraintPanel();
        int skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeletonNode = EditorGlobals.editor.project.skeletons.get(j);
            ItemTreeNode itemTreeNode = EditorGlobals.selectionHistory.findNode(skeletonNode);
            if (itemTreeNode == null) continue;
            refreshKeyStatesRecursive(itemTreeNode);
        }
    }

    public static void clearKeyStates() {
        refreshSlotPanel();
        refreshPathConstraintPanel();
        int skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            ItemTreeNode skeletonNode = EditorGlobals.selectionHistory.findNode(EditorGlobals.editor.project.skeletons.get(j));
            if (skeletonNode == null) continue;
            clearKeyStatesRecursive(skeletonNode);
        }
    }

    private static void clearKeyStatesRecursive(ItemTreeNode itemTreeNode) {
        if (!itemTreeNode.keyButton.isKeyDisabled) {
            itemTreeNode.keyButton.keyState = STATE_NONE;
        }
        int childCount = itemTreeNode.getChildren().size;
        for (int j = 0; j < childCount; ++j) {
            clearKeyStatesRecursive((ItemTreeNode)itemTreeNode.getChildren().get(j));
        }
    }

    public static void refreshSlotPanel() {
        Table propertyPanel = EditorGlobals.tree;
        TreePropertyContainer treePropertyContainer = ((TreePanel)propertyPanel).treePropertyContainer;
        if (treePropertyContainer instanceof SlotEditPanel) {
            SlotEditPanel slotEditPanel = (SlotEditPanel)treePropertyContainer;
            slotEditPanel.updateKeyNoneButton();
        } else if (treePropertyContainer instanceof MultiSlotEditPanel) {
            MultiSlotEditPanel multiSlotEditPanel = (MultiSlotEditPanel)treePropertyContainer;
            multiSlotEditPanel.updateKeyButtonState();
        }
    }

    public static int getSlotColorState(SlotModel slotModel, AnimationModel animationModel) {
        return getSlotColorState(slotModel, animationModel, EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame);
    }

    public static int getSlotColorState(SlotModel slotModel, AnimationModel animationModel, float frame) {
        Array.ArrayIterator groupIterator = animationModel.timelineGroups.iterator();
        while (groupIterator.hasNext()) {
            TimelineGroupModel group = (TimelineGroupModel)groupIterator.next();
            if (group.bone != slotModel.bone) continue;
            for (TimelineModel timeline : group.timelines) {
                if (timeline.slot != slotModel || timeline.timelineClass != TwoColorTimeline.class) continue;
                AnimationKey prevKey = null;
                AnimationKey nextKey = null;
                for (AnimationKey key : timeline.keys) {
                    nextKey = key;
                    if (key.time > frame) break;
                    prevKey = key;
                }
                if (prevKey == null) continue;
                Color tempColorMain = EditorGlobals.tempColorMain;
                Color tempColorAlt = EditorGlobals.tempColorAlt;
                float fps = slotModel.skeleton.project.fps;
                if (prevKey == nextKey) {
                    tempColorMain.set(nextKey.color);
                    tempColorAlt.set(nextKey.darkColor);
                } else {
                    float time = frame / fps;
                    float nextTime = nextKey.time / fps;
                    float prevTime = prevKey.time / fps;
                    float percent = 1.0f - (time - nextTime) / (prevTime - nextTime);
                    prevKey.applyCurve(curveTimeline, 0);
                    percent = curveTimeline.getCurvePercent(0, percent);
                    Color fromColor = prevKey.color;
                    Color toColor = nextKey.color;
                    tempColorMain.r = fromColor.r + (toColor.r - fromColor.r) * percent;
                    tempColorMain.g = fromColor.g + (toColor.g - fromColor.g) * percent;
                    tempColorMain.b = fromColor.b + (toColor.b - fromColor.b) * percent;
                    tempColorMain.a = fromColor.a + (toColor.a - fromColor.a) * percent;
                    fromColor = prevKey.darkColor;
                    toColor = nextKey.darkColor;
                    tempColorAlt.r = fromColor.r + (toColor.r - fromColor.r) * percent;
                    tempColorAlt.g = fromColor.g + (toColor.g - fromColor.g) * percent;
                    tempColorAlt.b = fromColor.b + (toColor.b - fromColor.b) * percent;
                    tempColorAlt.a = 1.0f;
                }
                int state = !slotModel.animateColor.equals(tempColorMain) ? STATE_MODIFIED : (slotModel.hasDarkColor && Color.rgb888(slotModel.animatedDarkColor) != Color.rgb888(tempColorAlt) ? STATE_MODIFIED : (prevKey.time == frame ? STATE_KEYED : STATE_UNCHANGED));
                return state;
            }
        }
        if (!slotModel.animateColor.equals(slotModel.setupColor)) {
            return STATE_MODIFIED;
        }
        if (slotModel.hasDarkColor && Color.rgb888(slotModel.animatedDarkColor) != Color.rgb888(slotModel.setupDarkColor)) {
            return STATE_MODIFIED;
        }
        return STATE_UNCHANGED;
    }

    public static float interpolateKeyValue(AnimationKey prevKey, AnimationKey nextKey, float prevValue, float nextValue, float frame, float fps) {
        if (prevKey == nextKey) {
            return nextValue;
        }
        float time = frame / fps;
        float nextTime = nextKey.time / fps;
        float prevTime = prevKey.time / fps;
        float percent = 1.0f - (nextTime - time) / (nextTime - prevTime);
        prevKey.applyCurve(curveTimeline, 0);
        percent = curveTimeline.getCurvePercent(0, percent);
        return prevValue + (nextValue - prevValue) * percent;
    }

    public static int getSelectedBonesState(Class<?> timelineClass) {
        float frame = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        boolean hasKey = false;
        Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
        int selectedCount = EditorGlobals.editor.selectionMgr.selected.size;
        for (int j = 0; j < selectedCount; ++j) {
            Object selected = selectedItems[j];
            if (!(selected instanceof BoneModel)) continue;
            int state = getBoneState((BoneModel)selected, timelineClass, frame);
            if (state == STATE_NONE) continue;
            if (state == STATE_MODIFIED) {
                return STATE_MODIFIED;
            }
            if (state != STATE_KEYED) continue;
            hasKey = true;
        }
        return hasKey ? STATE_KEYED : STATE_UNCHANGED;
    }

    public static int getBoneState(BoneModel boneModel, Class<?> timelineClass, float frame) {
        if (!EditorGlobals.editor.animateMode) {
            return STATE_NONE;
        }
        if (!boneModel.skeleton.visible) {
            return STATE_NONE;
        }
        if (!boneModel.active) {
            return STATE_NONE;
        }
        AnimationModel animation = boneModel.skeleton.getSelectedAnimation(true);
        if (animation == null) {
            return STATE_NONE;
        }
        int boneIndex = boneModel.index;
        boneData.rotation = boneModel.setupRotation;
        boneData.scaleX = boneModel.setupScaleX;
        boneData.scaleY = boneModel.setupScaleY;
        boneData.x = boneModel.setupX;
        boneData.y = boneModel.setupY;
        boneData.shearX = boneModel.setupShearX;
        boneData.shearY = boneModel.setupShearY;
        bone.setToSetupPose();
        Object[] groups = animation.timelineGroups.items;
        int groupCount = animation.timelineGroups.size;
        for (int j = 0; j < groupCount; ++j) {
            TimelineGroupModel group = (TimelineGroupModel)groups[j];
            if (group.bone == boneModel) {
                Object[] timelines = group.timelines.items;
                int timelineCount = group.timelines.size;
                for (int k = 0; k < timelineCount; ++k) {
                    TimelineModel timeline = (TimelineModel)timelines[k];
                    if (timelineClass != null ? timeline.timelineClass != timelineClass : timeline.timelineClass != ScaleTimeline.class && timeline.timelineClass != RotateTimeline.class && timeline.timelineClass != TranslateTimeline.class && timeline.timelineClass != ShearTimeline.class) continue;
                    timeline.buildTimeline(boneModel.skeleton.project.fps, 0);
                    timeline.runtimeTimeline.apply(skeleton, Integer.MAX_VALUE, frame / boneModel.skeleton.project.fps, null, 1.0f, MixBlend.first, MixDirection.in);
                    timeline.buildTimeline(boneModel.skeleton.project.fps, boneIndex);
                }
                break;
            }
        }
        if ((timelineClass == RotateTimeline.class || timelineClass == null) && !EditorGlobals.isEqual(EditorGlobals.normalizeAngle(bone.rotation), EditorGlobals.normalizeAngle(boneModel.animateRotation), 0.001f)) {
            return STATE_MODIFIED;
        }
        if ((timelineClass == TranslateTimeline.class || timelineClass == null) && (!EditorGlobals.isEqual(bone.x, boneModel.animateX, 1.0E-4f) || !EditorGlobals.isEqual(bone.y, boneModel.animateY, 1.0E-4f))) {
            return STATE_MODIFIED;
        }
        if ((timelineClass == ScaleTimeline.class || timelineClass == null) && (!EditorGlobals.isEqual(bone.scaleX, boneModel.animateScaleX, 1.0E-4f) || !EditorGlobals.isEqual(bone.scaleY, boneModel.animateScaleY, 1.0E-4f))) {
            return STATE_MODIFIED;
        }
        if ((timelineClass == ShearTimeline.class || timelineClass == null) && (!EditorGlobals.isEqual(EditorGlobals.normalizeAngle(bone.shearX), EditorGlobals.normalizeAngle(boneModel.animateShearX), 0.001f) || !EditorGlobals.isEqual(EditorGlobals.normalizeAngle(bone.shearY), EditorGlobals.normalizeAngle(boneModel.animateShearY), 0.001f))) {
            return STATE_MODIFIED;
        }
        if (timelineClass == null) {
            return STATE_UNCHANGED;
        }
        return animation.hasKeyAt(frame, timelineClass, boneModel, null) ? STATE_KEYED : STATE_UNCHANGED;
    }

    public static FloatArray computeDeformedVertices(VertexAttachmentModel vertexAttachmentModel, AnimationModel animationModel, float frame) {
        BoneModel slotBone = vertexAttachmentModel.slot.bone;
        int boneIndex = slotBone.index;
        float setupValue = 0.0f;
        boneData.rotation = setupValue;
        setupValue = 1.0f;
        boneData.scaleX = setupValue;
        setupValue = 1.0f;
        boneData.scaleY = setupValue;
        setupValue = 0.0f;
        boneData.x = setupValue;
        setupValue = 0.0f;
        boneData.y = setupValue;
        setupValue = 0.0f;
        boneData.shearX = setupValue;
        setupValue = 0.0f;
        boneData.shearY = setupValue;
        bone.setToSetupPose();
        slot.setAttachment(null);
        VertexAttachmentModel deformSource = vertexAttachmentModel;
        if (vertexAttachmentModel instanceof MeshAttachmentModel) {
            MeshAttachmentModel mesh = (MeshAttachmentModel)vertexAttachmentModel;
            if (mesh.inheritDeform) {
                deformSource = mesh.parentMesh;
            }
        }
        boolean hasDeform = false;
        Array.ArrayIterator groupIterator = animationModel.timelineGroups.iterator();
        while (groupIterator.hasNext()) {
            TimelineGroupModel group = (TimelineGroupModel)groupIterator.next();
            if (group.bone != slotBone) continue;
            for (TimelineModel timeline : group.timelines) {
                if (timeline.targetAttachment != deformSource) continue;
                timeline.buildTimeline(slotBone.skeleton.project.fps, 0);
                ((DeformTimeline)timeline.runtimeTimeline).setSlotIndex(0);
                slot.setAttachment(vertexAttachmentModel.getAttachment());
                timeline.runtimeTimeline.apply(skeleton, Integer.MAX_VALUE, frame / slotBone.skeleton.project.fps, null, 1.0f, MixBlend.first, MixDirection.in);
                timeline.buildTimeline(slotBone.skeleton.project.fps, boneIndex);
                hasDeform = true;
            }
        }
        Slot scratchSlot = slot;
        FloatArray deform = scratchSlot.deform;
        if (!hasDeform || deform.isEmpty()) {
            int vertexCount = vertexAttachmentModel.getDeformArraySize();
            float[] zeroedVertices = deform.setSize(vertexCount);
            Arrays.fill(zeroedVertices, 0, vertexCount, 0.0f);
        }
        return deform;
    }

    public static int getDeformState(VertexAttachmentModel vertexAttachmentModel, float frame) {
        if (!EditorGlobals.editor.animateMode) {
            return STATE_NONE;
        }
        if (!vertexAttachmentModel.slot.isResolvedAttachmentActive()) {
            return STATE_NONE;
        }
        boolean isVisible = vertexAttachmentModel.hasSkinPlaceholder() ? vertexAttachmentModel.skinPlaceholder.isCurrentAttachment() : vertexAttachmentModel.isCurrentAttachment();
        if (!isVisible) {
            return STATE_NONE;
        }
        BoneModel slotBone = vertexAttachmentModel.slot.bone;
        if (!slotBone.skeleton.visible) {
            return STATE_NONE;
        }
        AnimationModel animation = slotBone.skeleton.getSelectedAnimation(true);
        if (animation == null) {
            return STATE_NONE;
        }
        if (isVisible) {
            float[] deformedVertices = computeDeformedVertices(vertexAttachmentModel, animation, frame).items;
            float[] setupVertices = vertexAttachmentModel.weights.floatItems.items;
            int vertexValueCount = vertexAttachmentModel.weights.floatItems.size;
            for (int j = 0; j < vertexValueCount; ++j) {
                if (EditorGlobals.isEqual(setupVertices[j], deformedVertices[j], 1.0E-4f)) continue;
                return STATE_MODIFIED;
            }
        }
        VertexAttachmentModel deformTarget = vertexAttachmentModel;
        if (vertexAttachmentModel instanceof MeshAttachmentModel) {
            MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)vertexAttachmentModel;
            if (meshAttachmentModel.inheritDeform) {
                deformTarget = meshAttachmentModel.parentMesh;
            }
        }
        return animation.hasKeyAt(frame, DeformTimeline.class, slotBone, deformTarget) ? STATE_KEYED : STATE_UNCHANGED;
    }

    public static void refreshDrawOrderState(SkeletonModel skeletonModel) {
        ItemTreeNode skeletonNode = EditorGlobals.selectionHistory.findNode(skeletonModel);
        if (skeletonNode == null) {
            return;
        }
        ItemTreeNode drawOrderNode = skeletonNode.findNode(skeletonModel.drawOrderNode);
        if (drawOrderNode == null) {
            drawOrderNode = skeletonNode.findNode(skeletonModel.slotsNode);
            if (drawOrderNode == null) {
                return;
            }
        }
        refreshNodeKeyState(drawOrderNode);
    }

    public static void refreshKeyStatesRecursive(ItemTreeNode itemTreeNode) {
        if (itemTreeNode == null) {
            return;
        }
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        if (itemTreeNode instanceof SkeletonImagesTreeNode) {
            return;
        }
        if (!itemTreeNode.keyButton.isKeyDisabled) {
            refreshNodeKeyState(itemTreeNode);
        }
        int childCount = itemTreeNode.getChildren().size;
        for (int j = 0; j < childCount; ++j) {
            refreshKeyStatesRecursive((ItemTreeNode)itemTreeNode.getChildren().get(j));
        }
    }

    public static void refreshKeyState(Object model) {
        ItemTreeNode itemTreeNode = EditorGlobals.selectionHistory.findNode(model);
        if (itemTreeNode != null) {
            refreshNodeKeyState(itemTreeNode);
        }
    }

    public static void refreshNodeKeyState(ItemTreeNode itemTreeNode) {
        itemTreeNode.keyButton.keyState = EditorGlobals.editor.animateMode ? computeKeyState(itemTreeNode, itemTreeNode.getValue()) : STATE_NONE;
    }

    private static int computeKeyState(ItemTreeNode itemTreeNode, Object model) {
        float frame = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        SkeletonModel parentSkeleton = EditorGlobals.findParentSkeleton(itemTreeNode);
        if (model == parentSkeleton.drawOrderNode || model == parentSkeleton.slotsNode) {
            ItemTreeNode parent = (ItemTreeNode)itemTreeNode.getParent();
            return getDrawOrderState((SkeletonModel)parent.getValue(), frame);
        }
        if (model instanceof DrawOrderEntryModel) {
            model = ((DrawOrderEntryModel)model).slotModel;
        }
        if (model instanceof SlotModel) {
            return getSlotAttachmentState((SlotModel)model, frame);
        }
        if (model instanceof BoneModel) {
            return getBoneState((BoneModel)model, null, frame) == STATE_MODIFIED ? STATE_MODIFIED : STATE_NONE;
        }
        if (model instanceof EventModel) {
            return getEventState((EventModel)model, frame);
        }
        if (model instanceof VertexAttachmentModel) {
            return getDeformState((VertexAttachmentModel)model, frame);
        }
        if (model instanceof IkConstraintModel) {
            return getIkConstraintState((IkConstraintModel)model, frame);
        }
        if (model instanceof TransformConstraintModel) {
            return getTransformConstraintState((TransformConstraintModel)model, frame);
        }
        if (model instanceof PathConstraintModel) {
            PathConstraintModel pathConstraintModel = (PathConstraintModel)model;
            if (getPathPositionState(pathConstraintModel, frame) == STATE_MODIFIED) {
                return STATE_MODIFIED;
            }
            if (getPathSpacingState(pathConstraintModel, frame) == STATE_MODIFIED) {
                return STATE_MODIFIED;
            }
            if (getPathMixState(pathConstraintModel, frame) == STATE_MODIFIED) {
                return STATE_MODIFIED;
            }
            return STATE_NONE;
        }
        return STATE_NONE;
    }

    public static int getIkConstraintState(IkConstraintModel ikConstraint, float frame) {
        AnimationModel animation = ikConstraint.skeleton.getSelectedAnimation(true);
        if (animation == null || !EditorGlobals.editor.animateMode) {
            return STATE_NONE;
        }
        for (TimelineGroupModel group : animation.timelineGroups) {
            for (TimelineModel timeline : group.timelines) {
                if (timeline.ikConstraint != ikConstraint || timeline.timelineClass != IkConstraintTimeline.class) continue;
                AnimationKey prevKey = null;
                AnimationKey nextKey = null;
                Array.ArrayIterator<AnimationKey> keyIterator = timeline.keys.iterator();
                while (keyIterator.hasNext()) {
                    AnimationKey key = keyIterator.next();
                    nextKey = key;
                    if (key.time > frame) break;
                    prevKey = key;
                }
                if (prevKey == null) continue;
                float mix = interpolateKeyValue(prevKey, nextKey, prevKey.getMix(), nextKey.getMix(), frame, ikConstraint.skeleton.project.fps);
                float softness = interpolateKeyValue(prevKey, nextKey, prevKey.getSoftness(), nextKey.getSoftness(), frame, ikConstraint.skeleton.project.fps);
                int state = !EditorGlobals.isEqual(ikConstraint.animateMix, mix, 1.0E-4f) || !EditorGlobals.isEqual(ikConstraint.animateSoftness, softness, 1.0E-4f) || prevKey.getBendDirection() != ikConstraint.animateBendDirection || prevKey.isStretch() != ikConstraint.animateStretch || prevKey.isCompress() != ikConstraint.animateCompress ? STATE_MODIFIED : (prevKey.time == frame ? STATE_KEYED : STATE_UNCHANGED);
                return state;
            }
        }
        boolean isModified = !EditorGlobals.isEqual(ikConstraint.animateMix, ikConstraint.setupMix, 1.0E-4f) || !EditorGlobals.isEqual(ikConstraint.animateSoftness, ikConstraint.setupSoftness, 1.0E-4f) || ikConstraint.animateBendDirection != ikConstraint.setupBendDirection || ikConstraint.animateStretch != ikConstraint.setupStretch || ikConstraint.animateCompress != ikConstraint.setupCompress;
        return isModified ? STATE_MODIFIED : STATE_UNCHANGED;
    }

    public static int getTransformConstraintState(TransformConstraintModel transformConstraintModel, float frame) {
        AnimationModel animation = transformConstraintModel.skeleton.getSelectedAnimation(true);
        if (animation == null || !EditorGlobals.editor.animateMode) {
            return STATE_NONE;
        }
        for (TimelineGroupModel group : animation.timelineGroups) {
            for (TimelineModel timeline : group.timelines) {
                if (timeline.transformConstraint != transformConstraintModel || timeline.timelineClass != TransformConstraintTimeline.class) continue;
                AnimationKey prevKey = null;
                AnimationKey nextKey = null;
                Array.ArrayIterator<AnimationKey> keyIterator = timeline.keys.iterator();
                while (keyIterator.hasNext()) {
                    AnimationKey key = keyIterator.next();
                    nextKey = key;
                    if (key.time > frame) break;
                    prevKey = key;
                }
                if (prevKey == null) continue;
                float rotateMix = interpolateKeyValue(prevKey, nextKey, prevKey.getRotateMix(), nextKey.getRotateMix(), frame, transformConstraintModel.skeleton.project.fps);
                float translateMix = interpolateKeyValue(prevKey, nextKey, prevKey.getTranslateMix(), nextKey.getTranslateMix(), frame, transformConstraintModel.skeleton.project.fps);
                float scaleMix = interpolateKeyValue(prevKey, nextKey, prevKey.getScaleMix(), nextKey.getScaleMix(), frame, transformConstraintModel.skeleton.project.fps);
                float shearMix = interpolateKeyValue(prevKey, nextKey, prevKey.getShearMix(), nextKey.getShearMix(), frame, transformConstraintModel.skeleton.project.fps);
                int state = !EditorGlobals.isEqual(transformConstraintModel.animateRotateMix, rotateMix, 1.0E-4f) || !EditorGlobals.isEqual(transformConstraintModel.animateTranslateMix, translateMix, 1.0E-4f) || !EditorGlobals.isEqual(transformConstraintModel.animateScaleMix, scaleMix, 1.0E-4f) || !EditorGlobals.isEqual(transformConstraintModel.animateShearMix, shearMix, 1.0E-4f) ? STATE_MODIFIED : (prevKey.time == frame ? STATE_KEYED : STATE_UNCHANGED);
                return state;
            }
        }
        boolean isModified = !EditorGlobals.isEqual(transformConstraintModel.animateRotateMix, transformConstraintModel.setupRotateMix, 1.0E-4f) || !EditorGlobals.isEqual(transformConstraintModel.animateTranslateMix, transformConstraintModel.setupTranslateMix, 1.0E-4f) || !EditorGlobals.isEqual(transformConstraintModel.animateScaleMix, transformConstraintModel.setupScaleMix, 1.0E-4f) || !EditorGlobals.isEqual(transformConstraintModel.animateShearMix, transformConstraintModel.setupShearMix, 1.0E-4f);
        return isModified ? STATE_MODIFIED : STATE_UNCHANGED;
    }

    public static int getPathPositionState(PathConstraintModel pathConstraint, float frame) {
        AnimationModel animation = pathConstraint.skeleton.getSelectedAnimation(true);
        if (animation == null || !EditorGlobals.editor.animateMode) {
            return STATE_NONE;
        }
        for (TimelineGroupModel group : animation.timelineGroups) {
            for (TimelineModel timeline : group.timelines) {
                if (timeline.pathConstraint != pathConstraint || timeline.timelineClass != PathConstraintPositionTimeline.class) continue;
                AnimationKey prevKey = null;
                AnimationKey nextKey = null;
                Array.ArrayIterator<AnimationKey> keyIterator = timeline.keys.iterator();
                while (keyIterator.hasNext()) {
                    AnimationKey key = keyIterator.next();
                    nextKey = key;
                    if (key.time > frame) break;
                    prevKey = key;
                }
                if (prevKey == null) continue;
                float position = interpolateKeyValue(prevKey, nextKey, prevKey.getPathValue(), nextKey.getPathValue(), frame, pathConstraint.skeleton.project.fps);
                int state = !EditorGlobals.isEqual(pathConstraint.animatePosition, position, 1.0E-4f) ? STATE_MODIFIED : (prevKey.time == frame ? STATE_KEYED : STATE_UNCHANGED);
                return state;
            }
        }
        boolean isModified = !EditorGlobals.isEqual(pathConstraint.animatePosition, pathConstraint.setupPosition, 1.0E-4f);
        return isModified ? STATE_MODIFIED : STATE_UNCHANGED;
    }

    public static int getPathSpacingState(PathConstraintModel pathConstraint, float frame) {
        AnimationModel animation = pathConstraint.skeleton.getSelectedAnimation(true);
        if (animation == null || !EditorGlobals.editor.animateMode) {
            return STATE_NONE;
        }
        for (TimelineGroupModel group : animation.timelineGroups) {
            for (TimelineModel timeline : group.timelines) {
                if (timeline.pathConstraint != pathConstraint || timeline.timelineClass != PathConstraintSpacingTimeline.class) continue;
                AnimationKey prevKey = null;
                AnimationKey nextKey = null;
                Array.ArrayIterator<AnimationKey> keyIterator = timeline.keys.iterator();
                while (keyIterator.hasNext()) {
                    AnimationKey key = keyIterator.next();
                    nextKey = key;
                    if (key.time > frame) break;
                    prevKey = key;
                }
                if (prevKey == null) continue;
                float spacing = interpolateKeyValue(prevKey, nextKey, prevKey.getPathValue(), nextKey.getPathValue(), frame, pathConstraint.skeleton.project.fps);
                int state = !EditorGlobals.isEqual(pathConstraint.animateSpacing, spacing, 1.0E-4f) ? STATE_MODIFIED : (prevKey.time == frame ? STATE_KEYED : STATE_UNCHANGED);
                return state;
            }
        }
        boolean isModified = !EditorGlobals.isEqual(pathConstraint.animateSpacing, pathConstraint.setupSpacing, 1.0E-4f);
        return isModified ? STATE_MODIFIED : STATE_UNCHANGED;
    }

    public static int getPathMixState(PathConstraintModel pathConstraint, float frame) {
        AnimationModel animation = pathConstraint.skeleton.getSelectedAnimation(true);
        if (animation == null || !EditorGlobals.editor.animateMode) {
            return STATE_NONE;
        }
        for (TimelineGroupModel group : animation.timelineGroups) {
            for (TimelineModel timeline : group.timelines) {
                if (timeline.pathConstraint != pathConstraint || timeline.timelineClass != PathConstraintMixTimeline.class) continue;
                AnimationKey prevKey = null;
                AnimationKey nextKey = null;
                Array.ArrayIterator<AnimationKey> keyIterator = timeline.keys.iterator();
                while (keyIterator.hasNext()) {
                    AnimationKey key = keyIterator.next();
                    nextKey = key;
                    if (key.time > frame) break;
                    prevKey = key;
                }
                if (prevKey == null) continue;
                float rotateMix = interpolateKeyValue(prevKey, nextKey, prevKey.getRotateMix(), nextKey.getRotateMix(), frame, pathConstraint.skeleton.project.fps);
                float translateMix = interpolateKeyValue(prevKey, nextKey, prevKey.getTranslateMix(), nextKey.getTranslateMix(), frame, pathConstraint.skeleton.project.fps);
                int state = !EditorGlobals.isEqual(pathConstraint.animateRotateMix, rotateMix, 1.0E-4f) || !EditorGlobals.isEqual(pathConstraint.animateTranslateMix, translateMix, 1.0E-4f) ? STATE_MODIFIED : (prevKey.time == frame ? STATE_KEYED : STATE_UNCHANGED);
                return state;
            }
        }
        boolean isModified = !EditorGlobals.isEqual(pathConstraint.animateRotateMix, pathConstraint.setupRotateMix, 1.0E-4f) || !EditorGlobals.isEqual(pathConstraint.animateTranslateMix, pathConstraint.setupTranslateMix, 1.0E-4f);
        return isModified ? STATE_MODIFIED : STATE_UNCHANGED;
    }

    public static void refreshPathConstraintPanel() {
        Table propertyPanel = EditorGlobals.tree;
        TreePropertyContainer treePropertyContainer = ((TreePanel)propertyPanel).treePropertyContainer;
        if (treePropertyContainer instanceof PathConstraintEditPanel) {
            PathConstraintEditPanel pathConstraintEditPanel = (PathConstraintEditPanel)treePropertyContainer;
            pathConstraintEditPanel.updateKeyButtons();
        }
    }

    public static int getEventState(EventModel event, float frame) {
        AnimationModel animation = event.skeleton.getSelectedAnimation(true);
        if (animation == null || !EditorGlobals.editor.animateMode) {
            return STATE_NONE;
        }
        EventModel editedEvent = EditorGlobals.tree.eventModel;
        EventKey editedEventKey = EditorGlobals.tree.eventKey;
        EventModel selectedEvent = EditorGlobals.tree.selectedEventModel;
        Array.ArrayIterator groupIterator = animation.timelineGroups.iterator();
        while (groupIterator.hasNext()) {
            TimelineGroupModel group = (TimelineGroupModel)groupIterator.next();
            for (TimelineModel timeline : group.timelines) {
                if (timeline.timelineClass != EventTimeline.class || timeline.event != event) continue;
                AnimationKey prevKey = null;
                for (AnimationKey key : timeline.keys) {
                    if (key.time > frame) break;
                    prevKey = key;
                }
                if (prevKey == null || prevKey.time != frame) {
                    if (selectedEvent != event) {
                        return STATE_UNCHANGED;
                    }
                    return editedEvent.matchesEventModel(selectedEvent) ? STATE_UNCHANGED : STATE_MODIFIED;
                }
                if (editedEventKey != prevKey.eventKey) {
                    return STATE_KEYED;
                }
                return editedEventKey.matchesEventModel(editedEvent) ? STATE_KEYED : STATE_MODIFIED;
            }
        }
        if (editedEvent == null) {
            return STATE_UNCHANGED;
        }
        if (!editedEvent.name.equals(event.name)) {
            return STATE_UNCHANGED;
        }
        return editedEvent.matchesEventModel(selectedEvent) ? STATE_UNCHANGED : STATE_MODIFIED;
    }

    public static int getSlotAttachmentState(SlotModel slotModel) {
        return getSlotAttachmentState(slotModel, EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame);
    }

    public static int getSlotAttachmentState(SlotModel slotModel, float frame) {
        AnimationModel animation = slotModel.bone.skeleton.getSelectedAnimation(true);
        if (animation == null || !EditorGlobals.editor.animateMode) {
            return STATE_NONE;
        }
        Object[] groups = animation.timelineGroups.items;
        int groupCount = animation.timelineGroups.size;
        for (int j = 0; j < groupCount; ++j) {
            TimelineGroupModel group = (TimelineGroupModel)groups[j];
            if (group.bone != slotModel.bone) continue;
            Object[] timelines = group.timelines.items;
            int timelineCount = group.timelines.size;
            for (int k = 0; k < timelineCount; ++k) {
                TimelineModel timeline = (TimelineModel)timelines[k];
                if (timeline.slot != slotModel || timeline.timelineClass != AttachmentTimeline.class) continue;
                AnimationKey prevKey = null;
                Object[] keys = timeline.keys.items;
                int keyCount = timeline.keys.size;
                for (int keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                    AnimationKey key = (AnimationKey)keys[keyIndex];
                    if (key.time > frame) break;
                    prevKey = key;
                }
                if (prevKey == null) continue;
                if (slotModel.animateAttachment != prevKey.attachmentModel) {
                    return STATE_MODIFIED;
                }
                return prevKey.time == frame ? STATE_KEYED : STATE_UNCHANGED;
            }
        }
        return slotModel.animateAttachment != slotModel.activeAttachment ? STATE_MODIFIED : STATE_UNCHANGED;
    }

    public static int getDrawOrderState(SkeletonModel skeletonModel) {
        return getDrawOrderState(skeletonModel, EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame);
    }

    public static int getDrawOrderState(SkeletonModel skeletonModel, float frame) {
        AnimationModel animation = skeletonModel.getSelectedAnimation(true);
        if (animation == null || !EditorGlobals.editor.animateMode) {
            return STATE_NONE;
        }
        TimelineGroupModel drawOrderGroup = null;
        for (TimelineGroupModel group : animation.timelineGroups) {
            if (group.isTimelineType(DrawOrderTimeline.class)) {
                drawOrderGroup = group;
                break;
            }
        }
        AnimationKey prevKey = null;
        if (drawOrderGroup != null) {
            TimelineModel drawOrderTimeline = drawOrderGroup.timelines.first();
            for (AnimationKey key : drawOrderTimeline.keys) {
                if (key.time > frame) break;
                prevKey = key;
            }
        }
        if (prevKey == null) {
            return skeletonModel.drawOrder.equals(skeletonModel.slots) ? STATE_UNCHANGED : STATE_MODIFIED;
        }
        Array<SlotModel> keyedDrawOrder = SkeletonSlotLookup.applyOffsets(prevKey.drawOrderOffsets, skeletonModel.slots);
        if (!skeletonModel.getActiveDrawOrder().equals(keyedDrawOrder)) {
            return STATE_MODIFIED;
        }
        return prevKey.time == frame ? STATE_KEYED : STATE_UNCHANGED;
    }

    static {
        skeletonData = new SkeletonData();
        boneData = new BoneData(0, "test", null);
        skeletonData.bones.add(boneData);
        slotData = new SlotData(0, "test", boneData);
        skeletonData.slots.add(slotData);
        skeleton = new Skeleton(skeletonData);
        bone = skeleton.bones.first();
        slot = (Slot)skeleton.slots.first();
        curveTimeline = new CachedBezierCurveTimeline(2);
    }
}
