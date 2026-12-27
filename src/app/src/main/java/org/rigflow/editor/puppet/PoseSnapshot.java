package org.rigflow.editor.puppet;

import com.badlogic.gdx.graphics.Color;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.model.AnimationModel;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.IkConstraintModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.model.TimelineGroupModel;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * The pose of a skeleton and all that puppet parameters did to it. Previews and exporters pose the rig to look at it;
 * closing the snapshot they took before puts back what the user had:
 * <pre>{@code try (PoseSnapshot before = PoseSnapshot.of(skeleton)) { ... } }</pre>
 */
public final class PoseSnapshot implements AutoCloseable {
    private final Map<BoneModel, float[]> bones = new IdentityHashMap<>();
    private final Map<SlotModel, Color> colors = new IdentityHashMap<>();
    private final Map<WarpDeformer, float[]> warps = new IdentityHashMap<>();
    private final PuppetRigManager.Evaluated evaluated = PuppetRigManager.evaluated();

    private PoseSnapshot(SkeletonModel skeleton) {
        for (BoneModel b : skeleton.bones) this.keep(b);
        // A bone that the bone.delete tool took out of the list can still have keys and be part of an IK chain.
        for (AnimationModel animation : skeleton.animations) {
            for (TimelineGroupModel group : animation.timelineGroups) {
                if (group != null) this.keep(group.bone);
            }
        }
        for (IkConstraintModel ik : skeleton.ikConstraints) {
            if (ik == null || ik.bones == null) continue;
            for (BoneModel b : ik.bones) this.keep(b);
        }
        for (SlotModel s : skeleton.slots) {
            if (s != null && s.animateColor != null) this.colors.put(s, new Color(s.animateColor));
        }
        // Parameters bend the warp deformers of all skeletons.
        for (WarpDeformer d : WarpDeformerManager.all()) this.warps.put(d, d.controlPoints.clone());
    }

    private void keep(BoneModel b) {
        if (b == null) return;
        this.bones.putIfAbsent(b, new float[] { b.animateX, b.animateY, b.animateRotation, b.animateScaleX, b.animateScaleY,
                b.animateShearX, b.animateShearY });
    }

    public static PoseSnapshot of(SkeletonModel skeleton) {
        return new PoseSnapshot(skeleton);
    }

    /** The bones that parameters, animations and IK can pose, with deleted ones that still have keys or an IK chain. */
    public Set<BoneModel> bones() {
        return Collections.unmodifiableSet(this.bones.keySet());
    }

    /** Puts everything back. */
    @Override
    public void close() {
        this.restore();
    }

    /** Puts everything back, as often as needed: a loop can start each round at the same pose. */
    public void restore() {
        this.restoreBones();
        this.colors.forEach((s, color) -> s.animateColor.set(color));
        this.warps.forEach((d, points) -> d.controlPoints = points.clone());
        PuppetRigManager.restore(this.evaluated);
    }

    /** Puts only the bones back. */
    public void restoreBones() {
        this.bones.forEach((b, v) -> {
            b.animateX = v[0];
            b.animateY = v[1];
            b.animateRotation = v[2];
            b.animateScaleX = v[3];
            b.animateScaleY = v[4];
            b.animateShearX = v[5];
            b.animateShearY = v[6];
        });
    }
}
