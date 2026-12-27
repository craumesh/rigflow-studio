package org.rigflow.editor.deform;

import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Chooses the bone that carries a warp lattice when nobody names one, and gives the lattices of earlier files theirs.
 *
 * <p>For a while files had the key {@code anchorBoneName} instead of {@code anchorBone} and {@code anchorRest}: the name
 * of the bone, or an empty string for a lattice that went along with the bone of each slot it bends. A lattice has one
 * anchor now, so the second kind goes to the closest bone that carries all of its slots. Files without the key keep
 * their lattices fixed in the world, as they were made.
 */
public final class WarpAnchors {
    private static final int MAX_DEPTH = 256;
    private static final Set<String> WARNED = new HashSet<>();

    private WarpAnchors() {
    }

    /** Lets the bone, in its setup pose, carry the lattice. Returns false for a bone that is scaled to nothing. */
    public static boolean anchorTo(WarpDeformer warp, BoneModel bone) {
        float[] rest = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).of(bone);
        if (BoneWorldMatrix.isFlat(rest)) return false;
        warp.setAnchor(bone.name, rest);
        return true;
    }

    /**
     * The bone for a lattice that nobody gave one: the anchor of the closest enclosing lattice, else the anchor of an
     * enclosed one, else the closest bone that carries all slots of the lattice and of the ones in it. Null when there
     * is none of these.
     */
    public static BoneModel defaultBone(SkeletonModel skeleton, WarpDeformer warp) {
        WarpDeformer parent = WarpDeformerManager.get(warp.parentDeformerId);
        for (int depth = 0; parent != null && depth < MAX_DEPTH; depth++) {
            BoneModel bone = anchorOf(skeleton, parent);
            if (bone != null) return bone;
            parent = WarpDeformerManager.get(parent.parentDeformerId);
        }
        List<WarpDeformer> family = withEnclosed(warp);
        for (WarpDeformer d : family) {
            BoneModel bone = d == warp ? null : anchorOf(skeleton, d);
            if (bone != null) return bone;
        }
        BoneModel common = null;
        for (BoneModel bone : slotBones(skeleton, family)) {
            common = common == null ? bone : commonAncestor(common, bone);
            if (common == null) return null;
        }
        return common;
    }

    /** Gives the lattices that came from an earlier file, and belong to one of the skeletons, their anchors. */
    public static void resolve(Iterable<SkeletonModel> skeletons) {
        synchronized (WarpDeformerManager.class) {
            List<WarpDeformer> pending = new ArrayList<>();
            for (WarpDeformer d : WarpDeformerManager.all()) {
                if (d.unresolvedAnchor != null) pending.add(d);
            }
            if (pending.isEmpty()) return;
            for (WarpDeformer d : pending) {
                if (d.unresolvedAnchor.isBlank()) continue;
                String wanted = d.unresolvedAnchor;
                boolean known = false;
                for (SkeletonModel skeleton : skeletons) {
                    if (d.unresolvedAnchor == null || !belongsTo(d, skeleton)) continue;
                    known = true;
                    BoneModel bone = skeleton.findBone(wanted);
                    if (bone != null) anchorTo(d, bone);
                }
                if (known && d.unresolvedAnchor != null) {
                    warn(d, "is anchored to bone '" + wanted + "', which does not exist or is scaled to nothing. It stays in place.");
                }
            }
            // All of these are chosen before the first is set: one must not count as the named anchor of the next.
            Map<WarpDeformer, BoneModel> chosen = new IdentityHashMap<>();
            for (WarpDeformer d : pending) {
                if (d.unresolvedAnchor == null || !d.unresolvedAnchor.isBlank()) continue;
                for (SkeletonModel skeleton : skeletons) {
                    if (chosen.containsKey(d) || !belongsTo(d, skeleton)) continue;
                    BoneModel bone = defaultBone(skeleton, d);
                    if (bone == null) continue;
                    chosen.put(d, bone);
                    if (slotBones(skeleton, withEnclosed(d)).size() > 1) {
                        warn(d, "used to go along with each of its slots, which are on several bones. It goes along with bone '"
                                + bone.name + "' now.");
                    }
                }
            }
            chosen.forEach((d, bone) -> {
                if (!anchorTo(d, bone)) warn(d, "goes along with bone '" + bone.name + "', which is scaled to nothing. It stays in place.");
            });
        }
    }

    private static boolean belongsTo(WarpDeformer warp, SkeletonModel skeleton) {
        return warp.skeletonName.isEmpty() || warp.skeletonName.equals(skeleton.name);
    }

    private static BoneModel anchorOf(SkeletonModel skeleton, WarpDeformer warp) {
        return warp.anchorBone == null ? null : skeleton.findBone(warp.anchorBone);
    }

    /** The lattice and all lattices in it, outer ones first. */
    private static List<WarpDeformer> withEnclosed(WarpDeformer warp) {
        List<WarpDeformer> family = new ArrayList<>();
        family.add(warp);
        List<WarpDeformer> all = WarpDeformerManager.all();
        for (int i = 0; i < family.size(); i++) {
            for (WarpDeformer d : all) {
                if (family.get(i).id.equals(d.parentDeformerId) && !family.contains(d)) family.add(d);
            }
        }
        return family;
    }

    private static Set<BoneModel> slotBones(SkeletonModel skeleton, List<WarpDeformer> warps) {
        Set<BoneModel> bones = new LinkedHashSet<>(); // bones compare by identity
        for (WarpDeformer d : warps) {
            for (String name : d.targetSlotNames) {
                SlotModel slot = skeleton.findSlot(name);
                if (slot != null && slot.bone != null) bones.add(slot.bone);
            }
        }
        return bones;
    }

    private static BoneModel commonAncestor(BoneModel a, BoneModel b) {
        Set<BoneModel> above = new HashSet<>();
        for (BoneModel cur = a; cur != null && above.add(cur); ) cur = cur.parent;
        BoneModel cur = b;
        for (int depth = 0; cur != null && depth < MAX_DEPTH; depth++) {
            if (above.contains(cur)) return cur;
            cur = cur.parent;
        }
        return null;
    }

    private static void warn(WarpDeformer warp, String what) {
        // This class is part of the runtime SDK, which has no editor log.
        if (WARNED.add(warp.skeletonName + "/" + warp.id + "/" + what)) {
            System.out.println("WARNING: Warp deformer '" + warp.name + "' " + what);
        }
    }
}
