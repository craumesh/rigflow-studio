package org.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import org.rigflow.editor.mesh.WeightedVertexData;
import org.rigflow.editor.runtime.Bone;
import org.rigflow.editor.runtime.BoneData;
import org.rigflow.editor.runtime.Skeleton;
import org.rigflow.editor.runtime.SkeletonData;
import org.rigflow.editor.runtime.constraint.TransformMode;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * World matrices of model bones and the world vertices of the attachments on them, without touching the
 * model's runtime skeleton. The matrices come from {@link Bone#updateWorldTransform}, so transform modes,
 * shear, and reflection match the editor viewport. IK, transform, and path constraints are not applied.
 *
 * <p>Results are cached per instance: create a new one after the pose changes.
 */
public final class BoneWorldMatrix {
    public enum Pose {
        /** The {@code setup*} fields. */
        SETUP,
        /** The {@code animate*} fields, which are absolute local values (not offsets from the setup pose). */
        ANIMATE
    }

    private final Pose pose;
    private final Skeleton skeleton = new Skeleton(new SkeletonData());
    private final Map<BoneModel, Bone> bones = new IdentityHashMap<>();

    public BoneWorldMatrix(Pose pose) {
        this.pose = pose;
    }

    /** {@code {a, b, c, d, worldX, worldY}} with {@code x' = a*x + b*y + worldX}, {@code y' = c*x + d*y + worldY}. */
    public float[] of(BoneModel bone) {
        if (bone == null) {
            return new float[] { 1.0f, 0.0f, 0.0f, 1.0f, 0.0f, 0.0f };
        }
        Bone b = this.resolve(bone);
        return new float[] { b.a, b.b, b.c, b.d, b.worldX, b.worldY };
    }

    /** World corners of a region as {@code x, y} pairs: bottom left, bottom right, top right, top left. */
    public float[] regionCorners(SlotModel slot, RegionAttachmentModel region) {
        float hw = Math.max(1.0f, region.width) * 0.5f * region.scaleX;
        float hh = Math.max(1.0f, region.height) * 0.5f * region.scaleY;
        double rad = Math.toRadians(region.rotation);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        float[] corners = { -hw, -hh, hw, -hh, hw, hh, -hw, hh };
        for (int i = 0; i < corners.length; i += 2) {
            double x = corners[i];
            double y = corners[i + 1];
            corners[i] = (float) (x * cos - y * sin) + region.x;
            corners[i + 1] = (float) (x * sin + y * cos) + region.y;
        }
        transform(this.of(slot.bone), corners);
        return corners;
    }

    /**
     * World positions of the mesh vertices as {@code x, y} pairs. Weighted positions are used when the mesh has
     * them for every vertex; otherwise {@code vertices}, which are local to the slot's bone. The current deform
     * offsets are part of the {@link Pose#ANIMATE} pose only.
     */
    public float[] meshVertices(SlotModel slot, VertexAttachmentModel mesh) {
        int count = mesh.vertices.size / 2;
        float[] world = new float[count * 2];
        WeightVertex weights = mesh.weights;
        if (!hasBoundPositions(weights, count)) {
            System.arraycopy(mesh.vertices.items, 0, world, 0, world.length);
            transform(this.of(slot.bone), world);
            return world;
        }
        int boneCount = weights.bones.size;
        float[][] matrices = new float[boneCount][];
        for (int b = 0; b < boneCount; b++) {
            matrices[b] = this.of(weights.bones.get(b));
        }
        FloatArray deform = weights.floatItems;
        boolean deformed = this.pose == Pose.ANIMATE && deform != null && deform.size == count * boneCount * 2;
        for (int v = 0; v < count; v++) {
            WeightedVertexData data = weights.weights.get(v);
            float wx = 0.0f;
            float wy = 0.0f;
            for (int b = 0; b < boneCount; b++) {
                float x = data.boneLocalPositions.get(b * 2);
                float y = data.boneLocalPositions.get(b * 2 + 1);
                if (deformed) {
                    x += deform.get((v * boneCount + b) * 2);
                    y += deform.get((v * boneCount + b) * 2 + 1);
                }
                float weight = data.floatItems.get(b);
                float[] m = matrices[b];
                wx += (m[0] * x + m[1] * y + m[4]) * weight;
                wy += (m[2] * x + m[3] * y + m[5]) * weight;
            }
            world[v * 2] = wx;
            world[v * 2 + 1] = wy;
        }
        return world;
    }

    /**
     * Turns per-vertex deform offsets (one {@code x, y} pair per vertex and bound bone, or one per vertex in the
     * space of the slot's bone) into world space offsets, one {@code x, y} pair per vertex.
     */
    public float[] deformOffsets(SlotModel slot, VertexAttachmentModel mesh, float[] offsets) {
        int count = mesh.vertices.size / 2;
        float[] world = new float[count * 2];
        WeightVertex weights = mesh.weights;
        if (!hasBoundPositions(weights, count) || offsets.length < count * weights.bones.size * 2) {
            float[] m = this.of(slot.bone);
            for (int i = 0; i < world.length; i += 2) {
                world[i] = m[0] * offsets[i] + m[1] * offsets[i + 1];
                world[i + 1] = m[2] * offsets[i] + m[3] * offsets[i + 1];
            }
            return world;
        }
        int boneCount = weights.bones.size;
        for (int b = 0; b < boneCount; b++) {
            float[] m = this.of(weights.bones.get(b));
            for (int v = 0; v < count; v++) {
                float x = offsets[(v * boneCount + b) * 2];
                float y = offsets[(v * boneCount + b) * 2 + 1];
                float weight = weights.weights.get(v).floatItems.get(b);
                world[v * 2] += (m[0] * x + m[1] * y) * weight;
                world[v * 2 + 1] += (m[2] * x + m[3] * y) * weight;
            }
        }
        return world;
    }

    /** True when every vertex has a bone-local position and a weight for every bound bone. */
    public static boolean hasBoundPositions(WeightVertex weights, int vertexCount) {
        if (weights == null || weights.bones == null || weights.bones.isEmpty()
                || weights.weights == null || weights.weights.size != vertexCount) {
            return false;
        }
        int boneCount = weights.bones.size;
        for (WeightedVertexData data : weights.weights) {
            if (data == null || data.floatItems.size < boneCount || data.boneLocalPositions.size < boneCount * 2) {
                return false;
            }
        }
        return true;
    }

    /** The slots back to front: {@code drawOrder} when it lists every slot, else {@code slots}. */
    public static Array<SlotModel> slotsBackToFront(SkeletonModel skeleton) {
        return skeleton.drawOrder != null && skeleton.drawOrder.size == skeleton.slots.size
                ? skeleton.drawOrder : skeleton.slots;
    }

    /** Applies a {@code {a, b, c, d, worldX, worldY}} matrix to {@code x, y} pairs in place. */
    public static void transform(float[] m, float[] points) {
        for (int i = 0; i + 1 < points.length; i += 2) {
            float x = points[i];
            float y = points[i + 1];
            points[i] = m[0] * x + m[1] * y + m[4];
            points[i + 1] = m[2] * x + m[3] * y + m[5];
        }
    }

    /** True for a matrix that squeezes the plane onto a line or a point: no place can be given relative to it. */
    public static boolean isFlat(float[] m) {
        return Math.abs(m[0] * m[3] - m[1] * m[2]) < 1.0E-9f;
    }

    /** The point that the matrix, which must not be {@link #isFlat flat}, moves to {@code x, y}. */
    public static float[] toLocal(float[] m, float x, float y) {
        float det = m[0] * m[3] - m[1] * m[2];
        float dx = x - m[4];
        float dy = y - m[5];
        return new float[] { (dx * m[3] - dy * m[1]) / det, (dy * m[0] - dx * m[2]) / det };
    }

    /**
     * Stores in {@code data} where the world point {@code x, y} is relative to each bone of the weights. The editor
     * and the runtime draw weighted meshes from these positions.
     */
    public void bindPosition(WeightVertex weights, WeightedVertexData data, float x, float y) {
        data.boneLocalPositions.clear();
        for (BoneModel bone : weights.bones) {
            float[] m = this.of(bone);
            // A bone scaled to nothing puts every position in the same place.
            float[] local = isFlat(m) ? new float[2] : toLocal(m, x, y);
            data.boneLocalPositions.add(local[0], local[1]);
        }
    }

    /**
     * Stores where the vertices of the mesh are relative to its bones, after {@code mesh.vertices} has changed. Meant for
     * {@link Pose#SETUP}.
     */
    public void bindPositions(MeshAttachmentModel mesh) {
        this.bindPositions(mesh, false);
    }

    /**
     * Fills in the bone-relative positions of weighted meshes that were saved without them, which automatic weights
     * once left out. Without them the editor cannot open the project. Meant for {@link Pose#SETUP}.
     */
    public void bindMissingPositions(SkeletonModel skeleton) {
        for (AttachmentModel attachment : skeleton.attachments) {
            if (attachment instanceof MeshAttachmentModel mesh && mesh.weighted) this.bindPositions(mesh, true);
        }
    }

    private void bindPositions(MeshAttachmentModel mesh, boolean missingOnly) {
        WeightVertex weights = mesh.weights;
        if (weights == null || weights.bones.isEmpty() || weights.weights.size != mesh.vertices.size / 2) return;
        float[] world = mesh.vertices.toArray();
        transform(this.of(mesh.slot.bone), world);
        for (int v = 0; v < weights.weights.size; v++) {
            WeightedVertexData data = weights.weights.get(v);
            if (missingOnly && data.boneLocalPositions.size >= weights.bones.size * 2) continue;
            this.bindPosition(weights, data, world[v * 2], world[v * 2 + 1]);
        }
    }

    private Bone resolve(BoneModel bone) {
        // Walk up to the nearest resolved ancestor. A parent cycle (reported by RigValidator) ends the chain.
        List<BoneModel> chain = new ArrayList<>();
        BoneModel cur = bone;
        while (cur != null && !this.bones.containsKey(cur) && !containsIdentity(chain, cur)) {
            chain.add(cur);
            cur = cur.parent;
        }
        Bone parent = this.bones.get(cur);
        for (int i = chain.size() - 1; i >= 0; i--) {
            parent = this.create(chain.get(i), parent);
            this.bones.put(chain.get(i), parent);
        }
        return this.bones.get(bone);
    }

    private Bone create(BoneModel model, Bone parent) {
        BoneData data = new BoneData(0, model.name == null ? "" : model.name, null);
        data.transformMode = model.transformMode == null ? TransformMode.normal : model.transformMode;
        Bone bone = new Bone(data, this.skeleton, parent);
        if (this.pose == Pose.SETUP) {
            bone.updateWorldTransform(model.setupX, model.setupY, model.setupRotation,
                    model.setupScaleX, model.setupScaleY, model.setupShearX, model.setupShearY);
        } else {
            bone.updateWorldTransform(model.animateX, model.animateY, model.animateRotation,
                    model.animateScaleX, model.animateScaleY, model.animateShearX, model.animateShearY);
        }
        return bone;
    }

    private static boolean containsIdentity(List<BoneModel> list, BoneModel bone) {
        for (BoneModel b : list) {
            if (b == bone) return true;
        }
        return false;
    }
}
