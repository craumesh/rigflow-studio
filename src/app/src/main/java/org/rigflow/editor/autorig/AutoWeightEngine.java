package org.rigflow.editor.autorig;

import org.rigflow.editor.mesh.WeightedVertexData;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.MeshWeights;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Automatic mesh skinning engine computing capsule segment distance with inverse-power heat diffusion
 * falloff, keeping at most top-4 bone influences normalized to sum == 1.0 per vertex.
 */
public final class AutoWeightEngine {
    public record BoneSegment(BoneModel bone, float x0, float y0, float x1, float y1) {}

    private AutoWeightEngine() {}

    public static int bindAutomaticWeights(
            MeshAttachmentModel mesh, List<BoneModel> bones, float falloffPower, int maxBonesPerVertex) {
        if (mesh == null || bones == null || bones.isEmpty() || mesh.vertices == null || mesh.vertices.size < 2) {
            return 0;
        }
        float power = Math.max(0.5f, Math.min(8.0f, Float.isFinite(falloffPower) ? falloffPower : 2.5f));
        int maxInfluences = Math.max(1, Math.min(4, maxBonesPerVertex));

        List<BoneSegment> segments = new ArrayList<>(bones.size());
        boolean hasSizedBone = false;
        for (BoneModel b : bones) {
            if (b != null && b.length > 0.5f) {
                hasSizedBone = true;
                break;
            }
        }
        for (BoneModel b : bones) {
            if (b == null) continue;
            if (hasSizedBone && b.length <= 0.5f && b.parent == null) {
                // Skip zero-length root origin bone when real anatomical limb/body bones exist
                continue;
            }
            AutoRigTemplateEngine.BoneWorldTransform tf = AutoRigTemplateEngine.computeWorldTransform(b, false);
            float rad = (float) Math.toRadians(tf.worldRotation());
            float len = Math.max(1.0f, b.length * Math.abs(tf.worldScaleX()));
            segments.add(new BoneSegment(b, tf.worldX(), tf.worldY(),
                    tf.worldX() + (float) Math.cos(rad) * len,
                    tf.worldY() + (float) Math.sin(rad) * len));
        }
        if (segments.isEmpty()) return 0;

        AutoRigTemplateEngine.BoneWorldTransform slotBindTf = (mesh.slot != null && mesh.slot.bone != null)
                ? AutoRigTemplateEngine.computeWorldTransform(mesh.slot.bone, false)
                : AutoRigTemplateEngine.BoneWorldTransform.IDENTITY;

        MeshWeights mw = new MeshWeights();
        mw.vertexAttachmentModel = mesh;
        for (BoneSegment s : segments) {
            mw.bones.add(s.bone());
        }

        int vertCount = mesh.vertices.size / 2;
        int boneCount = segments.size();
        for (int v = 0; v < vertCount; v++) {
            float lx = mesh.vertices.get(v * 2);
            float ly = mesh.vertices.get(v * 2 + 1);
            float vx = slotBindTf.localToWorldX(lx, ly);
            float vy = slotBindTf.localToWorldY(lx, ly);
            List<int[]> ranked = new ArrayList<>(boneCount);
            float[] raw = new float[boneCount];
            for (int b = 0; b < boneCount; b++) {
                BoneSegment s = segments.get(b);
                float dist = pointToSegmentDist(vx, vy, s.x0(), s.y0(), s.x1(), s.y1());
                raw[b] = (float) (1.0 / Math.pow(Math.max(0.5f, dist), power));
                ranked.add(new int[] { b });
            }
            ranked.sort(Comparator.comparingDouble((int[] idx) -> raw[idx[0]]).reversed());

            float[] out = new float[boneCount];
            int keep = Math.min(maxInfluences, boneCount);
            float sum = 0.0f;
            for (int k = 0; k < keep; k++) {
                sum += raw[ranked.get(k)[0]];
            }
            if (sum <= 1.0E-7f) {
                out[ranked.get(0)[0]] = 1.0f;
            } else {
                for (int k = 0; k < keep; k++) {
                    int bIdx = ranked.get(k)[0];
                    out[bIdx] = raw[bIdx] / sum;
                }
            }
            WeightedVertexData wd = new WeightedVertexData();
            for (int b = 0; b < boneCount; b++) {
                wd.floatItems.add(out[b]);
            }
            mw.weights.add(wd);
        }

        mesh.weights = mw;
        mesh.weighted = true;
        return vertCount;
    }

    public static float pointToSegmentDist(float px, float py, float x0, float y0, float x1, float y1) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float lenSq = dx * dx + dy * dy;
        if (lenSq <= 1.0E-6f) {
            return (float) Math.hypot(px - x0, py - y0);
        }
        float t = Math.max(0.0f, Math.min(1.0f, ((px - x0) * dx + (py - y0) * dy) / lenSq));
        float cx = x0 + t * dx;
        float cy = y0 + t * dy;
        return (float) Math.hypot(px - cx, py - cy);
    }

    private static float[] worldOrigin(BoneModel b) {
        float x = 0.0f, y = 0.0f;
        BoneModel cur = b;
        int guard = 0;
        while (cur != null && guard++ < 256) {
            x += cur.setupX;
            y += cur.setupY;
            cur = cur.parent;
        }
        return new float[] { x, y };
    }

    private static float worldRotation(BoneModel b) {
        float rot = 0.0f;
        BoneModel cur = b;
        int guard = 0;
        while (cur != null && guard++ < 256) {
            rot += cur.setupRotation;
            cur = cur.parent;
        }
        return rot;
    }
}
