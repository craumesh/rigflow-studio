package org.rigflow.editor.puppet;

import org.rigflow.editor.app.EditorGlobals;

import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.runtime.constraint.TransformMode;
import org.rigflow.editor.undo.UndoManager;
import java.util.ArrayList;
import java.util.List;

/**
 * The bone a head turns and tilts on. {@link #plan} decides without changing anything, {@link #apply} moves bones
 * and slots with the editor's own {@code changeParent} and {@code changeBone}, which keep the art where it is.
 */
final class HeadBone {
    static final String PIVOT_NAME = "head_pivot";

    /**
     * @param existing  a bone that already sits in the right place, or null to make {@link #PIVOT_NAME}
     * @param parent    parent of the new bone; null with {@code existing}
     * @param folders   head folder bones that belong under the bone
     */
    record Plan(BoneModel existing, BoneModel parent, float worldX, float worldY, List<BoneModel> folders) {}

    /** @param movedOut names of slots that were on the bone and are no part of the head */
    record Applied(BoneModel bone, boolean created, int slotsMoved, List<String> movedOut) {}

    private HeadBone() {
    }

    static Plan plan(SkeletonModel skeleton, HeadParts parts) {
        List<SlotModel> others = parts.slots(true);
        others.addAll(parts.still());
        List<BoneModel> folders = new ArrayList<>();
        BoneModel parent = null;
        for (SlotModel slot : parts.slots(false)) {
            BoneModel top = topHeadFolder(slot.bone, others);
            if (top == null) continue;
            if (!folders.contains(top)) folders.add(top);
            if (slot == parts.face()) parent = top.parent;
        }

        HeadParts.Box face = parts.faceBox();
        BoneModel existing = boneOfTheLastHeadTurn(skeleton);
        if (existing == null) existing = skeleton.findBone(PIVOT_NAME);
        BoneModel head = skeleton.findBone("head");
        if (existing == null && head != null) {
            float[] m = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).of(head);
            boolean centered = Math.abs(m[4] - face.centerX()) <= 0.25f * face.width();
            boolean atNeck = m[5] <= face.centerY() && m[5] >= face.minY() - 0.25f * face.height();
            if (centered && atNeck) existing = head;
        }
        if (existing != null) return new Plan(existing, null, 0.0f, 0.0f, folders);
        if (parent == null) parent = firstBone(skeleton, "neck", "torso");
        return new Plan(null, parent, face.centerX(), face.minY() - 0.05f * face.height(), folders);
    }

    /** The bone may have been renamed since; the tilt binding follows its name. */
    private static BoneModel boneOfTheLastHeadTurn(SkeletonModel skeleton) {
        for (ParameterBinding b : PuppetRigManager.allBindings()) {
            if (skeleton.name.equals(HeadTurnRigBuilder.skeletonOfTilt(b))) return skeleton.findBone(b.targetId);
        }
        return null;
    }

    static Applied apply(SkeletonModel skeleton, HeadParts parts, Plan plan) {
        BoneModel bone = plan.existing() != null ? plan.existing() : create(skeleton, plan);
        for (BoneModel folder : plan.folders()) {
            // A folder that holds the bone cannot hang under it.
            if (!bone.isAncestorOf(folder) && !folder.isAncestorOf(bone)) folder.changeParent(bone);
        }
        int moved = 0;
        for (SlotModel slot : parts.slots(false)) {
            if (bone.isAncestorOf(slot.bone)) continue;
            slot.changeBone(bone);
            moved++;
        }
        // The neck and clothes in a folder of the head would tilt with it.
        List<SlotModel> others = parts.slots(true);
        others.addAll(parts.still());
        List<String> movedOut = new ArrayList<>();
        for (SlotModel slot : others) {
            if (bone.parent == null || !bone.isAncestorOf(slot.bone)) continue;
            slot.changeBone(bone.parent);
            movedOut.add(slot.name);
            moved++;
        }
        skeleton.updateWorldTransform();
        for (BoneModel b : skeleton.bones) {
            if (b == bone && plan.existing() == null || plan.folders().contains(b)) matchAnimatePose(b);
        }
        return new Applied(bone, plan.existing() == null, moved, movedOut);
    }

    private static BoneModel create(SkeletonModel skeleton, Plan plan) {
        BoneModel parent = plan.parent();
        BoneModel bone = new BoneModel();
        bone.skeleton = skeleton;
        bone.name = PIVOT_NAME;
        bone.parent = parent;
        bone.color.set(parent.color);
        bone.transformMode = TransformMode.normal;
        float[] m = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP).of(parent);
        float det = m[0] * m[3] - m[1] * m[2];
        float dx = plan.worldX() - m[4];
        float dy = plan.worldY() - m[5];
        bone.setupX = (dx * m[3] - dy * m[1]) / det;
        bone.setupY = (dy * m[0] - dx * m[2]) / det;
        // Upright in the world, whatever the parent does.
        bone.setupRotation = EditorGlobals.normalizeAngle(-(float) Math.toDegrees(Math.atan2(m[2], m[0])));
        UndoManager.record(skeleton.bones);
        skeleton.addBone(bone);
        skeleton.updateWorldTransform();
        return bone;
    }

    static void matchAnimatePose(BoneModel b) {
        b.animateX = b.setupX;
        b.animateY = b.setupY;
        b.animateRotation = b.setupRotation;
        b.animateScaleX = b.setupScaleX;
        b.animateScaleY = b.setupScaleY;
        b.animateShearX = b.setupShearX;
        b.animateShearY = b.setupShearY;
    }

    /**
     * The outermost folder that is named after a part of the head or has nothing but head art in it. Folders move as a
     * whole: their names say what is in them when the head turn is made again, and their animation keeps working.
     */
    private static BoneModel topHeadFolder(BoneModel bone, List<SlotModel> others) {
        BoneModel top = null;
        int guard = 0;
        for (BoneModel b = bone; b != null && b.parent != null && guard++ < 256; b = b.parent) {
            if (HeadParts.isHeadFolder(b.name) || !HeadParts.isBodyFolder(b.name) && !holdsAny(b, others)) top = b;
        }
        return top;
    }

    private static boolean holdsAny(BoneModel folder, List<SlotModel> slots) {
        for (SlotModel slot : slots) {
            if (folder.isAncestorOf(slot.bone)) return true;
        }
        return false;
    }

    private static BoneModel firstBone(SkeletonModel skeleton, String... names) {
        for (String name : names) {
            BoneModel b = skeleton.findBone(name);
            if (b != null) return b;
        }
        return skeleton.bones.first();
    }
}
