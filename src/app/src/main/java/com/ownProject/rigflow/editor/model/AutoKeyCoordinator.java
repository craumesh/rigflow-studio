package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.playback.AutoKeyChangesTask;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DrawOrderTimeline;
import com.ownProject.rigflow.editor.runtime.animation.IkConstraintTimeline;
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
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.undo.UndoManager;

import static com.ownProject.rigflow.editor.model.AnimationKeyStateManager.STATE_MODIFIED;

/**
 * Coordinates auto-key scheduling, undo commit of modified state, and batch keyframing across selection and timelines.
 */
public final class AutoKeyCoordinator {
    private static final Runnable autoKeyTask = new AutoKeyChangesTask();

    private AutoKeyCoordinator() {
    }

    public static void commitChanges() {
        float frame = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        int skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(j);
            AnimationModel animation = skeletonModel.getSelectedAnimation(true);
            if (animation == null) continue;
            for (BoneModel boneModel : skeletonModel.bones) {
                if (KeyStateEvaluator.getBoneState(boneModel, RotateTimeline.class, frame) != STATE_MODIFIED && KeyStateEvaluator.getBoneState(boneModel, TranslateTimeline.class, frame) != STATE_MODIFIED && KeyStateEvaluator.getBoneState(boneModel, ScaleTimeline.class, frame) != STATE_MODIFIED && KeyStateEvaluator.getBoneState(boneModel, ShearTimeline.class, frame) != STATE_MODIFIED) continue;
                UndoManager.record(boneModel);
            }
            for (SlotModel slotModel : skeletonModel.slots) {
                if (KeyStateEvaluator.getSlotColorState(slotModel, animation) != STATE_MODIFIED) continue;
                UndoManager.record(slotModel);
            }
            if (skeletonModel.drawOrder.equals(skeletonModel.slots)) continue;
            UndoManager.record(skeletonModel.drawOrder);
        }
    }

    public static void scheduleAutoKey(boolean deferred) {
        if (!EditorGlobals.editor.animateMode) {
            return;
        }
        if (!EditorGlobals.prefs.autoKey) {
            return;
        }
        if (deferred) {
            Gdx.app.postRunnable(autoKeyTask);
        } else {
            autoKeyTask.run();
        }
    }

    public static void keyVisibleTimelines() {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        try (ModelChangeScope scope = ModelChangeScope.begin()) {
            Array<TimelineGroupModel> groups = new Array<>(EditorGlobals.ui.dopesheet.dopesheet.itemList.timelineGroups);
            int groupCount = groups.size;
            for (int j = 0; j < groupCount; ++j) {
                TimelineGroupModel group = groups.get(j);
                int timelineCount = group.timelines.size;
                for (int k = 0; k < timelineCount; ++k) {
                    TimelineModel timeline = group.timelines.get(k);
                    if (timeline.timelineClass == TranslateTimeline.class) {
                        AnimationKeyWriter.keyBoneTranslate(group.bone);
                        continue;
                    }
                    if (timeline.timelineClass == RotateTimeline.class) {
                        AnimationKeyWriter.keyBoneRotate(group.bone);
                        continue;
                    }
                    if (timeline.timelineClass == ShearTimeline.class) {
                        AnimationKeyWriter.keyBoneShear(group.bone);
                        continue;
                    }
                    if (timeline.timelineClass == ScaleTimeline.class) {
                        AnimationKeyWriter.keyBoneScale(group.bone);
                        continue;
                    }
                    if (timeline.timelineClass == AttachmentTimeline.class) {
                        AnimationKeyWriter.keySlotAttachments(Array.with(timeline.slot));
                        continue;
                    }
                    if (timeline.timelineClass == TwoColorTimeline.class) {
                        AnimationKeyWriter.keySlotColor(timeline.slot);
                        continue;
                    }
                    if (timeline.timelineClass == DrawOrderTimeline.class) {
                        AnimationKeyWriter.keyDrawOrder(group.animation.skeleton);
                        continue;
                    }
                    if (timeline.timelineClass == DeformTimeline.class) {
                        AnimationKeyWriter.keyDeform(timeline.targetAttachment);
                        continue;
                    }
                    if (timeline.timelineClass == IkConstraintTimeline.class) {
                        AnimationKeyWriter.keyIkConstraint(timeline.ikConstraint);
                        continue;
                    }
                    if (timeline.timelineClass == TransformConstraintTimeline.class) {
                        AnimationKeyWriter.keyTransformConstraint(timeline.transformConstraint);
                        continue;
                    }
                    if (timeline.timelineClass == PathConstraintPositionTimeline.class) {
                        AnimationKeyWriter.keyPathPosition(timeline.pathConstraint);
                        continue;
                    }
                    if (timeline.timelineClass == PathConstraintSpacingTimeline.class) {
                        AnimationKeyWriter.keyPathSpacing(timeline.pathConstraint);
                        continue;
                    }
                    if (timeline.timelineClass != PathConstraintMixTimeline.class) continue;
                    AnimationKeyWriter.keyPathMix(timeline.pathConstraint);
                }
            }
        }
    }

    public static void keyChangedNodes(Array<ItemTreeNode> nodes) {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        try (ModelChangeScope scope = ModelChangeScope.begin()) {
            float frame = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
            Array<SlotModel> target = new Array<>();
            for (int index = nodes.size - 1; index >= 0; --index) {
                Object value = nodes.get(index).getValue();
                if (value instanceof DrawOrderEntryModel) {
                    value = ((DrawOrderEntryModel)value).slotModel;
                }
                if (!(value instanceof SlotModel)) continue;
                nodes.removeIndex(index);
                target.add((SlotModel)value);
            }
            if (target.notEmpty()) {
                AnimationKeyWriter.keySlotAttachments(target);
            }
            int nodeCount = nodes.size;
            for (int index = 0; index < nodeCount; ++index) {
                ItemTreeNode itemTreeNode = nodes.get(index);
                Object value = itemTreeNode.getValue();
                if (value instanceof BoneModel) {
                    BoneModel boneModel = (BoneModel)value;
                    if (KeyStateEvaluator.getBoneState(boneModel, RotateTimeline.class, frame) == STATE_MODIFIED) {
                        AnimationKeyWriter.keyBoneRotate(boneModel);
                    }
                    if (KeyStateEvaluator.getBoneState(boneModel, TranslateTimeline.class, frame) == STATE_MODIFIED) {
                        AnimationKeyWriter.keyBoneTranslate(boneModel);
                    }
                    if (KeyStateEvaluator.getBoneState(boneModel, ScaleTimeline.class, frame) == STATE_MODIFIED) {
                        AnimationKeyWriter.keyBoneScale(boneModel);
                    }
                    if (KeyStateEvaluator.getBoneState(boneModel, ShearTimeline.class, frame) != STATE_MODIFIED) continue;
                    AnimationKeyWriter.keyBoneShear(boneModel);
                    continue;
                }
                if (value instanceof EventModel) {
                    AnimationKeyWriter.keyEvent((EventModel)value);
                    continue;
                }
                if (value instanceof VertexAttachmentModel) {
                    AnimationKeyWriter.keyDeform((VertexAttachmentModel)value);
                    continue;
                }
                if (value instanceof IkConstraintModel) {
                    AnimationKeyWriter.keyIkConstraint((IkConstraintModel)value);
                    continue;
                }
                if (value instanceof TransformConstraintModel) {
                    AnimationKeyWriter.keyTransformConstraint((TransformConstraintModel)value);
                    continue;
                }
                if (value instanceof PathConstraintModel) {
                    PathConstraintModel pathConstraintModel = (PathConstraintModel)value;
                    if (KeyStateEvaluator.getPathPositionState(pathConstraintModel, frame) == STATE_MODIFIED) {
                        AnimationKeyWriter.keyPathPosition(pathConstraintModel);
                    }
                    if (KeyStateEvaluator.getPathSpacingState(pathConstraintModel, frame) == STATE_MODIFIED) {
                        AnimationKeyWriter.keyPathSpacing(pathConstraintModel);
                    }
                    if (KeyStateEvaluator.getPathMixState(pathConstraintModel, frame) != STATE_MODIFIED) continue;
                    AnimationKeyWriter.keyPathMix(pathConstraintModel);
                    continue;
                }
                SkeletonModel skeletonModel = EditorGlobals.findParentSkeleton(itemTreeNode);
                if (value != skeletonModel.drawOrderNode && value != skeletonModel.slotsNode) continue;
                AnimationKeyWriter.keyDrawOrder(skeletonModel);
            }
        }
    }

    public static void autoKeyChanges() {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        try (ModelChangeScope scope = ModelChangeScope.begin()) {
            boolean hasKeyed = false;
            float frame = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
            int skeletonCount = EditorGlobals.editor.project.skeletons.size;
            for (int j = 0; j < skeletonCount; ++j) {
                SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(j);
                if (!skeletonModel.visible) continue;
                if (KeyStateEvaluator.getDrawOrderState(skeletonModel, frame) == STATE_MODIFIED) {
                    AnimationKeyWriter.keyDrawOrder(skeletonModel);
                    hasKeyed = true;
                }
                for (EventModel event : skeletonModel.events) {
                    if (KeyStateEvaluator.getEventState(event, frame) != STATE_MODIFIED) continue;
                    AnimationKeyWriter.keyEvent(event);
                    hasKeyed = true;
                }
                int ikCount = skeletonModel.ikConstraints.size;
                for (int constraintIndex = 0; constraintIndex < ikCount; ++constraintIndex) {
                    IkConstraintModel ikConstraintModel = skeletonModel.ikConstraints.get(constraintIndex);
                    if (KeyStateEvaluator.getIkConstraintState(ikConstraintModel, frame) != STATE_MODIFIED) continue;
                    AnimationKeyWriter.keyIkConstraint(ikConstraintModel);
                    hasKeyed = true;
                }
                int transformCount = skeletonModel.transformConstraints.size;
                for (int constraintIndex = 0; constraintIndex < transformCount; ++constraintIndex) {
                    TransformConstraintModel transformConstraintModel = skeletonModel.transformConstraints.get(constraintIndex);
                    if (KeyStateEvaluator.getTransformConstraintState(transformConstraintModel, frame) != STATE_MODIFIED) continue;
                    AnimationKeyWriter.keyTransformConstraint(transformConstraintModel);
                    hasKeyed = true;
                }
                int pathCount = skeletonModel.pathConstraints.size;
                for (int constraintIndex = 0; constraintIndex < pathCount; ++constraintIndex) {
                    PathConstraintModel pathConstraintModel = skeletonModel.pathConstraints.get(constraintIndex);
                    if (KeyStateEvaluator.getPathPositionState(pathConstraintModel, frame) == STATE_MODIFIED) {
                        AnimationKeyWriter.keyPathPosition(pathConstraintModel);
                        hasKeyed = true;
                    }
                    if (KeyStateEvaluator.getPathSpacingState(pathConstraintModel, frame) == STATE_MODIFIED) {
                        AnimationKeyWriter.keyPathSpacing(pathConstraintModel);
                        hasKeyed = true;
                    }
                    if (KeyStateEvaluator.getPathMixState(pathConstraintModel, frame) != STATE_MODIFIED) continue;
                    AnimationKeyWriter.keyPathMix(pathConstraintModel);
                    hasKeyed = true;
                }
                for (BoneModel boneModel : skeletonModel.bones) {
                    if (KeyStateEvaluator.getBoneState(boneModel, RotateTimeline.class, frame) == STATE_MODIFIED) {
                        AnimationKeyWriter.keyBoneRotate(boneModel);
                        hasKeyed = true;
                    }
                    if (KeyStateEvaluator.getBoneState(boneModel, ShearTimeline.class, frame) == STATE_MODIFIED) {
                        AnimationKeyWriter.keyBoneShear(boneModel);
                        hasKeyed = true;
                    }
                    if (KeyStateEvaluator.getBoneState(boneModel, TranslateTimeline.class, frame) == STATE_MODIFIED) {
                        AnimationKeyWriter.keyBoneTranslate(boneModel);
                        hasKeyed = true;
                    }
                    if (KeyStateEvaluator.getBoneState(boneModel, ScaleTimeline.class, frame) != STATE_MODIFIED) continue;
                    AnimationKeyWriter.keyBoneScale(boneModel);
                    hasKeyed = true;
                }
                int slotCount = skeletonModel.slots.size;
                for (int k = 0; k < slotCount; ++k) {
                    SlotModel slotModel = skeletonModel.slots.get(k);
                    AnimationModel animation = skeletonModel.getSelectedAnimation(true);
                    if (animation == null) continue;
                    if (KeyStateEvaluator.getSlotColorState(slotModel, animation, frame) == STATE_MODIFIED) {
                        AnimationKeyWriter.keySlotColor(slotModel);
                        hasKeyed = true;
                    }
                    if (KeyStateEvaluator.getSlotAttachmentState(slotModel, frame) == STATE_MODIFIED) {
                        AnimationKeyWriter.keySlotAttachments(Array.with(slotModel));
                        hasKeyed = true;
                    }
                    AttachmentModel attachmentModel = slotModel.getResolvedAttachment();
                    if (!(attachmentModel instanceof VertexAttachmentModel)) continue;
                    VertexAttachmentModel vertexAttachment = (VertexAttachmentModel)attachmentModel;
                    if (KeyStateEvaluator.getDeformState(vertexAttachment, frame) != STATE_MODIFIED) continue;
                    AnimationKeyWriter.keyDeform(vertexAttachment);
                    hasKeyed = true;
                }
            }
            if (hasKeyed) {
                ModelUiBridge.rebuildDopesheetRows();
                EditorUi.autoKeyFlashTime = 0.1f;
            }
            ModelUiBridge.updateToolbar();
        }
    }

    public static void keySelectedBones(Class<?> timelineClass) {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
        int selectedCount = EditorGlobals.editor.selectionMgr.selected.size;
        for (int j = 0; j < selectedCount; ++j) {
            Object selected = selectedItems[j];
            if (!(selected instanceof BoneModel)) continue;
            BoneModel boneModel = (BoneModel)selected;
            if (timelineClass == RotateTimeline.class) {
                AnimationKeyWriter.keyBoneRotate(boneModel);
                continue;
            }
            if (timelineClass == TranslateTimeline.class) {
                AnimationKeyWriter.keyBoneTranslate(boneModel);
                continue;
            }
            if (timelineClass == ScaleTimeline.class) {
                AnimationKeyWriter.keyBoneScale(boneModel);
                continue;
            }
            if (timelineClass != ShearTimeline.class) continue;
            AnimationKeyWriter.keyBoneShear(boneModel);
        }
    }

    public static void keySelection() {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return;
        }
        try (ModelChangeScope scope = ModelChangeScope.begin()) {
            Array<Object> selection;
            if (EditorGlobals.editor.treeFocused) {
                selection = new Array<>();
                EditorGlobals.tree.getSelectedItems(selection);
            } else {
                selection = EditorGlobals.actions.selected.orderedItems();
            }
            Array.ArrayIterator<Object> selectionIterator = selection.iterator();
            while (selectionIterator.hasNext()) {
                Object selected = selectionIterator.next();
                if (selected instanceof BoneModel) {
                    BoneModel boneModel = (BoneModel)selected;
                    if (!boneModel.active) continue;
                    AnimationKeyWriter.keyBoneRotate(boneModel);
                    AnimationKeyWriter.keyBoneTranslate(boneModel);
                    AnimationKeyWriter.keyBoneScale(boneModel);
                    AnimationKeyWriter.keyBoneShear(boneModel);
                    continue;
                }
                if (selected instanceof EventModel) {
                    AnimationKeyWriter.keyEvent((EventModel)selected);
                    continue;
                }
                if (selected instanceof SlotModel) {
                    AnimationKeyWriter.keySlotColor((SlotModel)selected);
                    continue;
                }
                if (selected instanceof IkConstraintModel) {
                    IkConstraintModel ikConstraint = (IkConstraintModel)selected;
                    if (!ikConstraint.active) continue;
                    AnimationKeyWriter.keyIkConstraint(ikConstraint);
                    continue;
                }
                if (selected instanceof TransformConstraintModel) {
                    TransformConstraintModel transformConstraint = (TransformConstraintModel)selected;
                    if (!transformConstraint.active) continue;
                    AnimationKeyWriter.keyTransformConstraint(transformConstraint);
                    continue;
                }
                if (selected instanceof PathConstraintModel) {
                    PathConstraintModel pathConstraint = (PathConstraintModel)selected;
                    if (!pathConstraint.active) continue;
                    AnimationKeyWriter.keyPathPosition(pathConstraint);
                    AnimationKeyWriter.keyPathSpacing(pathConstraint);
                    AnimationKeyWriter.keyPathMix(pathConstraint);
                    continue;
                }
                if (selected instanceof AttachmentModel) {
                    if (EditorGlobals.editor.treeFocused) {
                        AnimationKeyWriter.keySlotAttachments(Array.with(((AttachmentModel)selected).slot));
                        continue;
                    }
                    if (!(selected instanceof VertexAttachmentModel)) continue;
                    AnimationKeyWriter.keyDeform((VertexAttachmentModel)selected);
                    continue;
                }
                if (!(selected instanceof TreeFolderNodeModel)) continue;
                ItemTreeNode folderNode = ((TreeFolderNodeModel)selected).getItemTreeNode(true);
                if (folderNode == null) continue;
                SkeletonModel skeletonModel = EditorGlobals.findParentSkeleton(folderNode);
                if (skeletonModel == null || selected != skeletonModel.drawOrderNode) continue;
                AnimationKeyWriter.keyDrawOrder(skeletonModel);
            }
        }
    }
}
