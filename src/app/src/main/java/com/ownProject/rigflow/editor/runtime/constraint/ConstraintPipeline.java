package com.ownProject.rigflow.editor.runtime.constraint;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap.Keys;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.Skin;
import com.ownProject.rigflow.editor.runtime.SkinEntry;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.runtime.attachment.PathAttachment;
import java.util.Arrays;
import java.util.Comparator;

/**
 * Unified priority-ordered constraint dependency compiler and batch executor.
 *
 * Replaces duplicated per-constraint-type O(N^2) loops in {@link Skeleton} with a single
 * polymorphic pipeline operating over {@link ConstraintSolver} instances.
 */
public final class ConstraintPipeline {
    private static final Comparator<ConstraintSolver> ORDER_COMPARATOR = new Comparator<ConstraintSolver>() {
        @Override
        public int compare(ConstraintSolver a, ConstraintSolver b) {
            return Integer.compare(a.getOrder(), b.getOrder());
        }
    };

    private final Skeleton skeleton;

    private ConstraintPipeline(Skeleton skeleton) {
        this.skeleton = skeleton;
    }

    /**
     * Rebuilds {@code skeleton.updateCache} and {@code skeleton.updateCacheReset}
     * by topologically sorting all bones and active {@link ConstraintSolver}s in priority order.
     */
    public static void rebuildCache(Skeleton skeleton) {
        ConstraintPipeline pipeline = new ConstraintPipeline(skeleton);
        pipeline.compile();
    }

    /** Resets all constraints in the skeleton back to their setup-pose parameters. */
    public static void resetAllToSetupPose(Skeleton skeleton) {
        resetGroup(skeleton.ikConstraints);
        resetGroup(skeleton.transformConstraints);
        resetGroup(skeleton.pathConstraints);
        resetGroup(skeleton.physicsConstraints);
    }

    private static void resetGroup(Array<ConstraintSolver> group) {
        int size = group.size;
        for (int i = 0; i < size; ++i) {
            group.get(i).resetToSetupPose();
        }
    }

    private void compile() {
        this.skeleton.updateCache.clear();
        this.skeleton.getUpdateCacheReset().clear();

        int boneCount = this.skeleton.bones.size;
        Object[] bones = this.skeleton.bones.items;
        for (int i = 0; i < boneCount; ++i) {
            Bone bone = (Bone)bones[i];
            bone.sorted = bone.boneData.skinRequired;
            bone.active = !bone.sorted;
        }

        Skin activeSkin = this.skeleton.getActiveSkin();
        if (activeSkin != null) {
            Object[] skinBones = activeSkin.bones.items;
            int skinBoneCount = activeSkin.bones.size;
            for (int i = 0; i < skinBoneCount; ++i) {
                Bone bone = (Bone)bones[((BoneData)skinBones[i]).index];
                do {
                    bone.sorted = false;
                    bone.active = true;
                } while ((bone = bone.parent) != null);
            }
        }

        int totalConstraints = this.skeleton.ikConstraints.size
            + this.skeleton.transformConstraints.size
            + this.skeleton.pathConstraints.size
            + this.skeleton.physicsConstraints.size;
        if (totalConstraints > 0) {
            ConstraintSolver[] ordered = new ConstraintSolver[totalConstraints];
            int cursor = 0;
            for (int i = 0; i < this.skeleton.ikConstraints.size; ++i) {
                ordered[cursor++] = this.skeleton.ikConstraints.get(i);
            }
            for (int i = 0; i < this.skeleton.transformConstraints.size; ++i) {
                ordered[cursor++] = this.skeleton.transformConstraints.get(i);
            }
            for (int i = 0; i < this.skeleton.pathConstraints.size; ++i) {
                ordered[cursor++] = this.skeleton.pathConstraints.get(i);
            }
            for (int i = 0; i < this.skeleton.physicsConstraints.size; ++i) {
                ordered[cursor++] = this.skeleton.physicsConstraints.get(i);
            }
            Arrays.sort(ordered, ORDER_COMPARATOR);

            for (int i = 0; i < ordered.length; ++i) {
                ConstraintSolver solver = ordered[i];
                boolean active = solver.isTargetActive()
                    && (!solver.isSkinRequired() || (activeSkin != null && activeSkin.constraints.contains(solver.getData(), true)));
                solver.setActive(active);
                if (!active) {
                    continue;
                }
                solver.registerDependencies(this.skeleton, this);
            }
        }

        for (int i = 0; i < boneCount; ++i) {
            this.sortBone((Bone)bones[i]);
        }
    }

    public void sortBone(Bone bone) {
        if (bone == null || bone.sorted) {
            return;
        }
        Bone parent = bone.parent;
        if (parent != null) {
            this.sortBone(parent);
        }
        bone.sorted = true;
        this.skeleton.updateCache.add(bone);
    }

    public void markResetIfNotCached(Bone bone) {
        if (!this.skeleton.updateCache.contains(bone, true)) {
            this.skeleton.getUpdateCacheReset().add(bone);
        }
    }

    public void enqueueSolver(ConstraintSolver solver) {
        this.skeleton.updateCache.add(solver);
    }

    public void resetBoneChildren(Array<Bone> children) {
        int size = children.size;
        for (int i = 0; i < size; ++i) {
            Bone child = children.get(i);
            if (!child.active) {
                continue;
            }
            if (child.sorted) {
                this.resetBoneChildren(child.children);
            }
            child.sorted = false;
        }
    }

    public void sortSkinPathAttachments(Skin skin, int slotIndex, Bone slotBone) {
        Keys<SkinEntry> keys = skin.attachmentMap.keys();
        while (keys.hasNext()) {
            SkinEntry entry = keys.next();
            if (entry.slotIndex != slotIndex) {
                continue;
            }
            this.sortPathAttachment(entry.attachment, slotBone);
        }
    }

    public void sortPathAttachment(Attachment attachment, Bone slotBone) {
        if (!(attachment instanceof PathAttachment)) {
            return;
        }
        PathAttachment path = (PathAttachment)attachment;
        int[] boneIndices = path.bones;
        if (boneIndices == null) {
            this.sortBone(slotBone);
            return;
        }
        Array<Bone> allBones = this.skeleton.bones;
        int cursor = 0;
        int len = boneIndices.length;
        while (cursor < len) {
            int count = boneIndices[cursor++];
            int end = cursor + count;
            while (cursor < end) {
                this.sortBone(allBones.get(boneIndices[cursor++]));
            }
        }
    }
}
