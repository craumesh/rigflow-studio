package com.ownProject.rigflow.editor.format;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.ObjectIntMap;
import com.badlogic.gdx.utils.OrderedMap;
import com.ownProject.rigflow.editor.app.PerformanceProfiler;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.ConstraintModel;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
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
import com.ownProject.rigflow.editor.utils.IndexedMultiMap;

/**
 * What one export of a skeleton writes and in which order, decided once for both formats by {@link SkeletonExportPlanner}:
 * the JSON exporter and the binary (.rfb) exporter both write this single canonical plan. The plan refers to the model objects
 * and does not copy their values (vertices, key values); the exporters read those from the model.
 * <p>
 * Note: a deform timeline whose skin is not exported intentionally fails the export in the planner for both formats.
 */
final class SkeletonExportPlan {
    final SkeletonModel skeleton;
    final boolean nonessential;
    final boolean cleanUp;
    /** The warnings of this export, one per line, in the order they were found. */
    final StringBuilder warnings = new StringBuilder();

    /** The bones, parent first: the model's array, sorted by the planner, whose BoneModel.index is the position. */
    Array<BoneModel> bones;
    Array<SlotModel> slots;
    /** The constraints of each kind, sorted by name: the model's arrays, sorted in place by the planner. */
    Array<IkConstraintModel> ikConstraints;
    Array<TransformConstraintModel> transformConstraints;
    Array<PathConstraintModel> pathConstraints;
    Array<EventModel> events;
    /** Whether the skeleton has attachments (of any kind): the JSON export writes "skins" when it has or a skin is exported. */
    boolean hasAttachments;

    /** The attachments of the default skin grouped by slot, with slots sorted by trimmed name and each slot's attachments in natural name order. */
    final IndexedMultiMap<SlotModel, AttachmentModel> defaultSkin = new IndexedMultiMap<>();
    /** The exported skins, in the skeleton's order. */
    final Array<SkinModel> exportedSkins = new Array<>();
    /** For each exported skin, its exported attachments grouped by slot in the same canonical order as the default skin. */
    final Array<IndexedMultiMap<SlotModel, AttachmentModel>> skinAttachments = new Array<>();

    /** The exported animations; with key clean-up, cleaned copies. */
    final Array<AnimationPlan> animations = new Array<>();

    private final ObjectIntMap<Object> indexes = new ObjectIntMap<>();

    SkeletonExportPlan(SkeletonModel skeleton, boolean nonessential, boolean cleanUp) {
        this.skeleton = skeleton;
        this.nonessential = nonessential;
        this.cleanUp = cleanUp;
    }

    /** What the plan writes of one animation. */
    static final class AnimationPlan {
        final AnimationModel animation;
        /** Color and attachment timelines by slot; slots sorted by name, each slot's timelines sorted by timeline kind. */
        final IndexedMultiMap<SlotModel, TimelineModel> slotTimelines = new IndexedMultiMap<>();
        /** The groups with bone timelines, sorted by name. */
        final Array<TimelineGroupModel> boneGroups = new Array<>();
        /** For each of boneGroups, its rotate, translate, scale and shear timelines in the group's order. */
        final Array<Array<TimelineModel>> boneTimelines = new Array<>();
        /** IK and transform constraint timelines by the trimmed constraint name, sorted. */
        final OrderedMap<String, TimelineModel> ikTimelines = new OrderedMap<>();
        final OrderedMap<String, TimelineModel> transformTimelines = new OrderedMap<>();
        /** Path constraint timelines by the trimmed constraint name, sorted. */
        final IndexedMultiMap<String, TimelineModel> pathTimelines = new IndexedMultiMap<>();
        /** Deform timelines by skin name ("default" or the skin's path), sorted, then by slot, sorted by name. */
        final OrderedMap<String, IndexedMultiMap<SlotModel, TimelineModel>> deformTimelines = new OrderedMap<>();
        /** The binary format's number of each skin in deformTimelines (0 is the default skin). */
        final ObjectIntMap<String> deformSkinIndex = new ObjectIntMap<>();
        /** The draw order keys, their offsets applied; null when the animation has no draw order timeline. */
        Array<AnimationKey> drawOrderKeys;
        /** The event keys of all event timelines, sorted by time, then event name. */
        final Array<AnimationKey> eventKeys = new Array<>();

        AnimationPlan(AnimationModel animation) {
            this.animation = animation;
        }
    }

    // ------------------------------------------------------------------ numbers

    void putIndex(Object item, int index) {
        this.indexes.put(item, index);
    }

    /** The number the binary format writes for a slot: its position in the skeleton's slots (it fails for another slot). */
    int slotIndex(SlotModel slot) {
        return this.skeleton.getSlotIndex(slot);
    }

    /** The number the binary format writes for a constraint or event: its position in the plan's array, or -1. */
    int indexOf(Object item) {
        return this.indexes.get(item, -1);
    }

    /** The position of the constraint in the skeleton's constraint order ("order"). */
    int orderOf(ConstraintModel constraint) {
        return this.skeleton.constraints.indexOf(constraint, true);
    }

    /** The setup attachment of the slot when it is exported, else null. */
    static AttachmentModel exportedSetupAttachment(SlotModel slot) {
        AttachmentModel attachment = slot.activeAttachment;
        return attachment == null || !attachment.isExported() ? null : attachment;
    }

    /** The skin's constraints of one kind, in the skin's order. */
    static Array<ConstraintModel> skinConstraints(SkinModel skin, Class<? extends ConstraintModel> type) {
        Array<ConstraintModel> constraints = new Array<>();
        for (ConstraintModel constraint : skin.constraints) {
            if (type.isInstance(constraint)) constraints.add(constraint);
        }
        return constraints;
    }

    // ------------------------------------------------------------------ shared helpers

    static boolean ikCompress(IkConstraintModel ik, boolean compress) {
        return compress && ik.bones.size == 1;
    }

    /** Slice of deform offsets with leading and trailing exact zeros trimmed. */
    static final class DeformSlice {
        final FloatArray vertices;
        final int start;
        final int end;

        DeformSlice(FloatArray vertices, int start, int end) {
            this.vertices = vertices;
            this.start = start;
            this.end = end;
        }

        int length() {
            return this.end - this.start;
        }
    }

    static DeformSlice deformSlice(TimelineModel timeline, AnimationKey key) {
        FloatArray vertices = timeline.targetAttachment.weighted
                ? timeline.targetAttachment.weights.exportDeformVertices(key.deformOffsets)
                : key.deformOffsets.toFloatArray();
        int end = vertices.size;
        while (end > 0 && vertices.get(end - 1) == 0.0f) {
            --end;
        }
        int start = 0;
        while (start < end && vertices.get(start) == 0.0f) {
            ++start;
        }
        return new DeformSlice(vertices, start, end);
    }

    // ------------------------------------------------------------------ curves

    /**
     * The curve the key at index k of the timeline is written with: stepped when it is the last key, when the key is stepped,
     * or when the next key has the same value; linear when linear or its handles are (0,0,1,1); else bezier.
     */
    static CurveType curveOf(TimelineModel timeline, int k) {
        Array<AnimationKey> keys = timeline.keys;
        AnimationKey key = keys.get(k);
        AnimationKey next = k < keys.size - 1 ? keys.get(k + 1) : null;
        if (next == null || key.curveType == CurveType.stepped || !changes(timeline, key, next)) return CurveType.stepped;
        if (key.curveType == CurveType.linear || (key.cx1 == 0.0f && key.cy1 == 0.0f && key.cx2 == 1.0f && key.cy2 == 1.0f)) return CurveType.linear;
        return CurveType.curve;
    }

    private static boolean changes(TimelineModel timeline, AnimationKey key, AnimationKey next) {
        Class<?> c = timeline.timelineClass;
        if (c == TwoColorTimeline.class) {
            Color a = key.color, b = next.color;
            boolean changed = !PerformanceProfiler.isNearlyEqual(a.r, b.r) || !PerformanceProfiler.isNearlyEqual(a.g, b.g)
                    || !PerformanceProfiler.isNearlyEqual(a.b, b.b) || !PerformanceProfiler.isNearlyEqual(a.a, b.a);
            if (!changed && timeline.slot.hasDarkColor) {
                Color d = key.darkColor, e = next.darkColor;
                changed = !PerformanceProfiler.isNearlyEqual(d.r, e.r) || !PerformanceProfiler.isNearlyEqual(d.g, e.g) || !PerformanceProfiler.isNearlyEqual(d.b, e.b);
            }
            return changed;
        }
        if (c == RotateTimeline.class) return !PerformanceProfiler.isNearlyEqual(next.getValueX(), key.getValueX());
        if (c == TranslateTimeline.class || c == ScaleTimeline.class || c == ShearTimeline.class) {
            return !PerformanceProfiler.isNearlyEqual(next.getValueX(), key.getValueX()) || !PerformanceProfiler.isNearlyEqual(next.getValueY(), key.getValueY());
        }
        if (c == IkConstraintTimeline.class) return !PerformanceProfiler.isNearlyEqual(key.getMix(), next.getMix())
                || !PerformanceProfiler.isNearlyEqual(key.getSoftness(), next.getSoftness());
        if (c == TransformConstraintTimeline.class) {
            return key.getRotateMix() != next.getRotateMix() || key.getTranslateMix() != next.getTranslateMix()
                    || key.getScaleMix() != next.getScaleMix() || key.getShearMix() != next.getShearMix();
        }
        if (c == PathConstraintPositionTimeline.class || c == PathConstraintSpacingTimeline.class) return key.getPathValue() != next.getPathValue();
        if (c == PathConstraintMixTimeline.class) return key.getRotateMix() != next.getRotateMix() || key.getTranslateMix() != next.getTranslateMix();
        if (c == DeformTimeline.class) return !key.deformOffsets.nearlyEquals(next.deformOffsets);
        throw new IllegalArgumentException("No curve for " + c.getSimpleName());
    }
}
