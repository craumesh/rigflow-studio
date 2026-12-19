package com.ownProject.rigflow.editor.format;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.PerformanceProfiler;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.EventKeyTimeComparator;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.ModelComparator;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkeletonSlotLookup;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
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
import com.ownProject.rigflow.editor.tool.RedundantKeyCleaner;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.IndexedMultiMap;

/**
 * Makes the {@link SkeletonExportPlan} of one export: what to write and in which order. This is the one place that decides
 * that for the JSON and the binary (.rfb) export.
 * <p>
 * Planning changes the model, as the exports always did: the skeleton is put in its setup pose, the bones are sorted parent
 * first with BoneModel.index renumbered (the weighted vertices write that index), the IK, transform and path constraint
 * arrays are sorted by name, and every draw order key's offsets are applied. With key clean-up, each exported animation is
 * copied and the copy cleaned (the copy does not record undo steps). All of this happens once per plan.
 */
final class SkeletonExportPlanner {
    private SkeletonExportPlanner() {
    }

    static SkeletonExportPlan plan(SkeletonModel skeleton, boolean nonessential, boolean cleanUp) {
        SkeletonExportPlan plan = new SkeletonExportPlan(skeleton, nonessential, cleanUp);
        skeleton.setToSetupPose();
        for (SkinModel skin : skeleton.skins) {
            if (skin.exportEnabled && skin.attachments.isEmpty()) {
                plan.warnings.append("Skin has no attachments: ").append(EditorGlobals.describeSkin(skin)).append("\n");
            }
        }

        ModelComparator.sortBonesParentFirst(skeleton.bones);
        for (int i = 0; i < skeleton.bones.size; ++i) {
            skeleton.bones.get(i).index = i;
        }
        plan.bones = skeleton.bones;
        plan.slots = skeleton.slots;
        PerformanceProfiler.sort.sort(skeleton.ikConstraints, ModelComparator.naturalNameComparator);
        PerformanceProfiler.sort.sort(skeleton.transformConstraints, ModelComparator.naturalNameComparator);
        PerformanceProfiler.sort.sort(skeleton.pathConstraints, ModelComparator.naturalNameComparator);
        plan.ikConstraints = skeleton.ikConstraints;
        plan.transformConstraints = skeleton.transformConstraints;
        plan.pathConstraints = skeleton.pathConstraints;
        for (int i = 0; i < skeleton.ikConstraints.size; ++i) plan.putIndex(skeleton.ikConstraints.get(i), i);
        for (int i = 0; i < skeleton.transformConstraints.size; ++i) plan.putIndex(skeleton.transformConstraints.get(i), i);
        for (int i = 0; i < skeleton.pathConstraints.size; ++i) plan.putIndex(skeleton.pathConstraints.get(i), i);

        plan.hasAttachments = skeleton.attachments.notEmpty();
        planDefaultSkin(plan, skeleton);
        planSkins(plan, skeleton);

        plan.events = skeleton.events;
        for (int i = 0; i < skeleton.events.size; ++i) plan.putIndex(skeleton.events.get(i), i);

        // The exported animations are listed first: a clean-up copy renames itself into the skeleton, which sorts
        // skeleton.animations in place.
        Array<AnimationModel> exported = new Array<>();
        for (AnimationModel animation : skeleton.animations) {
            if (animation.exportEnabled) exported.add(animation);
        }
        for (AnimationModel animation : exported) {
            if (cleanUp) {
                UndoManager.pauseRecording();
                try {
                    animation = new AnimationModel(animation, skeleton);
                    animation.folder.removeItem(animation);
                    new RedundantKeyCleaner(false).cleanUp(animation);
                } finally {
                    UndoManager.resumeRecording();
                }
            }
            plan.animations.add(planAnimation(plan, animation));
        }
        return plan;
    }

    /**
     * The default skin: per slot, the attachments that are neither skin placeholders nor under one. An attachment whose
     * export is unchecked is kept (with a warning) when an animation keys it, or when it is a mesh with an exported linked
     * mesh.
     */
    private static void planDefaultSkin(SkeletonExportPlan plan, SkeletonModel skeleton) {
        for (SlotModel slot : skeleton.slots) {
            for (AttachmentModel attachment : skeleton.attachments) {
                if (attachment.slot != slot || attachment.hasSkinPlaceholder() || attachment.isSkinPlaceholder()) continue;
                if (!attachment.exportEnabled) {
                    if (attachment.findKeyingAnimation() != null) {
                        plan.warnings.append("Attachment has \"export\" unchecked but is keyed: ").append(EditorGlobals.describeAttachment(attachment)).append("\n");
                        plan.defaultSkin.add(slot, attachment);
                        continue;
                    }
                    if (!(attachment instanceof MeshAttachmentModel)) continue;
                    for (MeshAttachmentModel linked : ((MeshAttachmentModel)attachment).linkedMeshes) {
                        if (!linked.exportEnabled) continue;
                        plan.warnings.append("Mesh has \"export\" unchecked but has linked meshes: ").append(EditorGlobals.describeAttachment(attachment)).append("\n");
                        plan.defaultSkin.add(slot, attachment);
                        break;
                    }
                    continue;
                }
                plan.defaultSkin.add(slot, attachment);
            }
        }
        sortSkinAttachments(plan.defaultSkin);
    }

    /** The exported skins and their attachments; an attachment whose export is unchecked is kept (with a warning) when keyed. */
    private static void planSkins(SkeletonExportPlan plan, SkeletonModel skeleton) {
        for (SkinModel skin : skeleton.skins) {
            if (skin.exportEnabled) plan.exportedSkins.add(skin);
        }
        for (SkinModel skin : plan.exportedSkins) {
            IndexedMultiMap<SlotModel, AttachmentModel> attachments = new IndexedMultiMap<>();
            for (AttachmentModel attachment : skin.attachments) {
                if (!attachment.exportEnabled) {
                    if (attachment.findKeyingAnimation() == null) continue;
                    plan.warnings.append("Attachment has \"export\" unchecked but is keyed: ").append(EditorGlobals.describeAttachment(attachment)).append("\n");
                }
                attachments.add(attachment.slot, attachment);
            }
            sortSkinAttachments(attachments);
            plan.skinAttachments.add(attachments);
        }
    }

    private static void sortSkinAttachments(IndexedMultiMap<SlotModel, AttachmentModel> map) {
        PerformanceProfiler.sort.sort(map.orderedKeys(), (a, b) -> {
            int cmp = a.name.trim().compareTo(b.name.trim());
            return cmp != 0 ? cmp : Integer.compare(a.skeleton.getSlotIndex(a), b.skeleton.getSlotIndex(b));
        });
        for (ObjectMap.Entry<SlotModel, Array<AttachmentModel>> entry : map) {
            PerformanceProfiler.sort.sort(entry.value, (a, b) -> {
                String ka = a.hasSkinPlaceholder() ? a.skinPlaceholder.name.trim() : a.name.trim();
                String kb = b.hasSkinPlaceholder() ? b.skinPlaceholder.name.trim() : b.name.trim();
                int cmp = ModelComparator.naturalComparator.compare(ka, kb);
                return cmp != 0 ? cmp : ModelComparator.naturalComparator.compare(a.name.trim(), b.name.trim());
            });
        }
    }

    private static SkeletonExportPlan.AnimationPlan planAnimation(SkeletonExportPlan plan, AnimationModel animation) {
        SkeletonExportPlan.AnimationPlan result = new SkeletonExportPlan.AnimationPlan(animation);
        Array<TimelineGroupModel> groups = animation.timelineGroups;

        for (TimelineGroupModel group : groups) {
            for (TimelineModel timeline : group.timelines) {
                if (timeline.timelineClass == TwoColorTimeline.class || timeline.timelineClass == AttachmentTimeline.class) {
                    result.slotTimelines.add(timeline.slot, timeline);
                }
            }
        }
        PerformanceProfiler.sort.sort(result.slotTimelines.orderedKeys(), ModelComparator.naturalNameComparator);
        for (ObjectMap.Entry<SlotModel, Array<TimelineModel>> entry : result.slotTimelines) {
            PerformanceProfiler.sort.sort(entry.value, ModelComparator.timelineComparator);
        }

        for (TimelineGroupModel group : groups) {
            for (TimelineModel timeline : group.timelines) {
                if (isBoneTimeline(timeline.timelineClass)) {
                    result.boneGroups.add(group);
                    break;
                }
            }
        }
        PerformanceProfiler.sort.sort(result.boneGroups, ModelComparator.naturalNameComparator);
        for (TimelineGroupModel group : result.boneGroups) {
            Array<TimelineModel> timelines = new Array<>();
            for (TimelineModel timeline : group.timelines) {
                if (isBoneTimeline(timeline.timelineClass)) timelines.add(timeline);
            }
            result.boneTimelines.add(timelines);
        }

        for (TimelineGroupModel group : groups) {
            for (TimelineModel timeline : group.timelines) {
                if (timeline.timelineClass == IkConstraintTimeline.class) result.ikTimelines.put(timeline.ikConstraint.name.trim(), timeline);
            }
        }
        result.ikTimelines.orderedKeys().sort();
        for (TimelineGroupModel group : groups) {
            for (TimelineModel timeline : group.timelines) {
                if (timeline.timelineClass == TransformConstraintTimeline.class) result.transformTimelines.put(timeline.transformConstraint.name.trim(), timeline);
            }
        }
        result.transformTimelines.orderedKeys().sort();
        for (TimelineGroupModel group : groups) {
            for (TimelineModel timeline : group.timelines) {
                Class<?> c = timeline.timelineClass;
                if (c == PathConstraintPositionTimeline.class || c == PathConstraintSpacingTimeline.class || c == PathConstraintMixTimeline.class) {
                    result.pathTimelines.add(timeline.pathConstraint.name.trim(), timeline);
                }
            }
        }
        result.pathTimelines.orderedKeys().sort();

        planDeform(plan, animation, result);

        TimelineGroupModel drawOrderGroup = animation.getDrawOrderTimelineGroup();
        if (drawOrderGroup != null) {
            result.drawOrderKeys = drawOrderGroup.timelines.first().keys;
            for (AnimationKey key : result.drawOrderKeys) {
                SkeletonSlotLookup.sortBySetupIndex(key.timelineGroupModel.animation.skeleton.slots, key.drawOrderOffsets);
                SkeletonSlotLookup.applyOffsets(key.drawOrderOffsets, key.timelineGroupModel.animation.skeleton.slots);
            }
        }

        for (TimelineGroupModel group : groups) {
            if (!group.isTimelineType(EventTimeline.class)) continue;
            for (TimelineModel timeline : group.timelines) {
                result.eventKeys.addAll(timeline.keys);
            }
        }
        PerformanceProfiler.sort.sort(result.eventKeys, new EventKeyTimeComparator());
        return result;
    }

    /**
     * Deform timelines by skin ("default" for an attachment that is not under a skin placeholder) and slot. A skin that is not
     * exported cannot be numbered, which fails the export, as it always did.
     */
    private static void planDeform(SkeletonExportPlan plan, AnimationModel animation, SkeletonExportPlan.AnimationPlan result) {
        for (TimelineGroupModel group : animation.timelineGroups) {
            for (TimelineModel timeline : group.timelines) {
                if (timeline.timelineClass != DeformTimeline.class) continue;
                String skinName = timeline.targetAttachment.hasSkinPlaceholder() ? timeline.targetAttachment.skin.getFullPath() : "default";
                IndexedMultiMap<SlotModel, TimelineModel> slotDeforms = result.deformTimelines.get(skinName);
                if (slotDeforms == null) {
                    slotDeforms = new IndexedMultiMap<>();
                    result.deformTimelines.put(skinName, slotDeforms);
                }
                slotDeforms.add(timeline.slot, timeline);
            }
        }
        PerformanceProfiler.sort.sort(result.deformTimelines.orderedKeys(), ModelComparator.naturalComparator);
        boolean hasDefaultSkin = plan.defaultSkin.entryMap.notEmpty();
        for (String skinName : result.deformTimelines.orderedKeys()) {
            int skinIndex;
            if (skinName.equals("default")) {
                skinIndex = 0;
            } else {
                Object skin = animation.skeleton.skinsRoot.findItemByPath(skinName);
                skinIndex = -1;
                for (int i = 0; i < plan.exportedSkins.size; ++i) {
                    if (plan.exportedSkins.get(i) == skin) {
                        skinIndex = i;
                        break;
                    }
                }
                if (skinIndex == -1) {
                    throw new RuntimeException("Skin not found in skeleton: " + skinName);
                }
                if (hasDefaultSkin) ++skinIndex;
            }
            result.deformSkinIndex.put(skinName, skinIndex);
            PerformanceProfiler.sort.sort(result.deformTimelines.get(skinName).orderedKeys(), ModelComparator.naturalNameComparator);
        }
    }

    static boolean isBoneTimeline(Class<?> c) {
        return c == RotateTimeline.class || c == TranslateTimeline.class || c == ScaleTimeline.class || c == ShearTimeline.class;
    }
}
