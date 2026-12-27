package org.rigflow.editor.puppet;

import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.mesh.WeightedVertexData;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.BoneWorldMatrix;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Where the art of a skeleton's slots is in the current animate pose: bones and mesh weights first, then mesh
 * keyforms, then warp deformers. Previews and exporters both take their vertices from here, so that they agree.
 *
 * <p>Bone matrices are cached: create a new one after the pose changes.
 */
public final class PosedSlot {
    private final SkeletonModel skeleton;
    private final BoneWorldMatrix world = new BoneWorldMatrix(BoneWorldMatrix.Pose.ANIMATE);
    private final BoneWorldMatrix setup = new BoneWorldMatrix(BoneWorldMatrix.Pose.SETUP);

    public PosedSlot(SkeletonModel skeleton) {
        this.skeleton = skeleton;
    }

    /** The bones in the animate pose. */
    public BoneWorldMatrix bones() {
        return this.world;
    }

    /** The world matrix of a bone by name, for the anchors of warp deformers. */
    public float[] worldOf(String boneName) {
        BoneModel bone = this.skeleton.findBone(boneName);
        return bone == null ? null : this.world.of(bone);
    }

    /** World {@code x, y} pairs of the mesh vertices. */
    public float[] mesh(SlotModel slot, MeshAttachmentModel mesh) {
        float[] vertices = this.world.meshVertices(slot, mesh);
        this.addKeyforms(slot, mesh, vertices);
        return this.warp(slot, vertices);
    }

    /**
     * World {@code x, y} pairs of a grid of {@code segments} x {@code segments} cells over a region, row by row from the
     * top left. A region that a warp deformer bends needs more than one cell.
     */
    public float[] region(SlotModel slot, RegionAttachmentModel region, int segments) {
        float[] c = this.world.regionCorners(slot, region); // bottom left, bottom right, top right, top left
        float[] vertices = new float[(segments + 1) * (segments + 1) * 2];
        int i = 0;
        for (int row = 0; row <= segments; row++) {
            float v = row / (float) segments;
            for (int col = 0; col <= segments; col++) {
                float u = col / (float) segments;
                vertices[i++] = c[6] + (c[4] - c[6]) * u + (c[0] - c[6]) * v;
                vertices[i++] = c[7] + (c[5] - c[7]) * u + (c[1] - c[7]) * v;
            }
        }
        return this.warp(slot, vertices);
    }

    /** Texture coordinates of the grid of {@link #region}, with 0, 0 at the top left of the image. */
    public static float[] gridUvs(int segments) {
        float[] uvs = new float[(segments + 1) * (segments + 1) * 2];
        int i = 0;
        for (int row = 0; row <= segments; row++) {
            for (int col = 0; col <= segments; col++) {
                uvs[i++] = col / (float) segments;
                uvs[i++] = row / (float) segments;
            }
        }
        return uvs;
    }

    /** Triangles of the grid of {@link #region}. */
    public static short[] gridTriangles(int segments) {
        short[] triangles = new short[segments * segments * 6];
        int i = 0;
        for (int row = 0; row < segments; row++) {
            for (int col = 0; col < segments; col++) {
                int topLeft = row * (segments + 1) + col;
                int bottomLeft = topLeft + segments + 1;
                for (int corner : new int[] { topLeft, topLeft + 1, bottomLeft + 1, topLeft, bottomLeft + 1, bottomLeft }) {
                    triangles[i++] = (short) corner;
                }
            }
        }
        return triangles;
    }

    /** True when an enabled warp deformer bends the slot. */
    public static boolean isWarped(SlotModel slot) {
        return !warpsOf(slot).isEmpty();
    }

    /** The bone that carries the innermost anchored warp deformer of the slot, or null when there is none. */
    public static BoneModel anchorOf(SlotModel slot) {
        for (WarpDeformer d : warpsOf(slot)) {
            BoneModel bone = d.anchorBone == null ? null : slot.skeleton.findBone(d.anchorBone);
            if (bone != null) return bone;
        }
        return null;
    }

    /** The slots back to front, moved by the current draw order keyforms. */
    public static List<SlotModel> backToFront(SkeletonModel skeleton) {
        List<SlotModel> slots = new ArrayList<>();
        Map<SlotModel, Float> places = new IdentityHashMap<>();
        for (SlotModel slot : BoneWorldMatrix.slotsBackToFront(skeleton)) {
            if (slot == null) continue;
            places.put(slot, slots.size() + PuppetRigManager.getSlotDrawOrderOffset(slot.name));
            slots.add(slot);
        }
        slots.sort(Comparator.comparing(places::get));
        return slots;
    }

    private static List<WarpDeformer> warpsOf(SlotModel slot) {
        return WarpDeformerManager.resolveChainForSlot(slot.skeleton == null ? null : slot.skeleton.name, slot.name);
    }

    private float[] warp(SlotModel slot, float[] vertices) {
        WarpDeformerManager.applyToSlotVertices(this.skeleton.name, slot.name, vertices, 0, vertices.length / 2, 2, this::worldOf);
        return vertices;
    }

    /**
     * Adds the mesh keyforms, which are offsets in the setup pose. They turn with the anchor of the slot's warp
     * deformer, which bends them next; without one, with the bones that move the vertices.
     */
    private void addKeyforms(SlotModel slot, MeshAttachmentModel mesh, float[] vertices) {
        float[] offsets = PuppetRigManager.getMeshVertexDeltas(slot.name);
        if (offsets == null) return;
        int count = Math.min(vertices.length, offsets.length) / 2;
        BoneModel anchor = anchorOf(slot);
        if (anchor != null || !BoneWorldMatrix.hasBoundPositions(mesh.weights, vertices.length / 2)) {
            float[] turn = this.turnOf(anchor != null ? anchor : slot.bone);
            for (int v = 0; v < count; v++) addTurned(vertices, offsets, v, turn, 1.0f);
            return;
        }
        for (int b = 0; b < mesh.weights.bones.size; b++) {
            float[] turn = this.turnOf(mesh.weights.bones.get(b));
            for (int v = 0; v < count; v++) {
                WeightedVertexData weights = mesh.weights.weights.get(v);
                addTurned(vertices, offsets, v, turn, weights.floatItems.get(b));
            }
        }
    }

    private static void addTurned(float[] vertices, float[] offsets, int vertex, float[] turn, float weight) {
        float x = offsets[vertex * 2];
        float y = offsets[vertex * 2 + 1];
        vertices[vertex * 2] += (turn[0] * x + turn[1] * y) * weight;
        vertices[vertex * 2 + 1] += (turn[2] * x + turn[3] * y) * weight;
    }

    /** How the bone has turned and stretched since the setup pose, as {@code {a, b, c, d}}. */
    private float[] turnOf(BoneModel bone) {
        float[] rest = this.setup.of(bone);
        if (BoneWorldMatrix.isFlat(rest)) return new float[] { 1.0f, 0.0f, 0.0f, 1.0f };
        float[] now = this.world.of(bone);
        float det = rest[0] * rest[3] - rest[1] * rest[2];
        return new float[] {
                (now[0] * rest[3] - now[1] * rest[2]) / det, (now[1] * rest[0] - now[0] * rest[1]) / det,
                (now[2] * rest[3] - now[3] * rest[2]) / det, (now[3] * rest[0] - now[2] * rest[1]) / det };
    }
}
