package com.ownProject.rigflow.editor.deform;

import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.Slot;
import com.ownProject.rigflow.editor.runtime.attachment.MeshAttachment;

/**
 * Structure-of-Arrays (SoA) contiguous batch deformation kernel for top-4 affine
 * linear blend skinning (LBS) and Free-Form Warp Deformer evaluation.
 * Performs zero heap allocations inside vertex loops so large character rigs can
 * be evaluated with predictable cache locality.
 */
public final class SoaDeformBatch {
    private static final float EXTRAPOLATION_EPS = 1.0E-3f;

    private SoaDeformBatch() {
    }

    /**
     * Evaluates 2D affine top-4 Linear Blend Skinning over contiguous SoA vertex arrays.
     * Negative bone indices and zero weights are skipped.
     */
    public static void evaluateLbs4(
            int vertexCount,
            float[] restX,
            float[] restY,
            int[] b0,
            int[] b1,
            int[] b2,
            int[] b3,
            float[] w0,
            float[] w1,
            float[] w2,
            float[] w3,
            float[] boneA,
            float[] boneB,
            float[] boneC,
            float[] boneD,
            float[] boneWorldX,
            float[] boneWorldY,
            float[] outX,
            float[] outY) {
        if (vertexCount <= 0) {
            return;
        }
        int boneCount = boneWorldX.length;
        for (int i = 0; i < vertexCount; i++) {
            float rx = restX[i];
            float ry = restY[i];
            float sumX = 0.0f;
            float sumY = 0.0f;

            int idx0 = b0[i];
            float wt0 = w0[i];
            if (idx0 >= 0 && idx0 < boneCount && wt0 != 0.0f) {
                sumX += (boneA[idx0] * rx + boneB[idx0] * ry + boneWorldX[idx0]) * wt0;
                sumY += (boneC[idx0] * rx + boneD[idx0] * ry + boneWorldY[idx0]) * wt0;
            }

            int idx1 = b1[i];
            float wt1 = w1[i];
            if (idx1 >= 0 && idx1 < boneCount && wt1 != 0.0f) {
                sumX += (boneA[idx1] * rx + boneB[idx1] * ry + boneWorldX[idx1]) * wt1;
                sumY += (boneC[idx1] * rx + boneD[idx1] * ry + boneWorldY[idx1]) * wt1;
            }

            int idx2 = b2[i];
            float wt2 = w2[i];
            if (idx2 >= 0 && idx2 < boneCount && wt2 != 0.0f) {
                sumX += (boneA[idx2] * rx + boneB[idx2] * ry + boneWorldX[idx2]) * wt2;
                sumY += (boneC[idx2] * rx + boneD[idx2] * ry + boneWorldY[idx2]) * wt2;
            }

            int idx3 = b3[i];
            float wt3 = w3[i];
            if (idx3 >= 0 && idx3 < boneCount && wt3 != 0.0f) {
                sumX += (boneA[idx3] * rx + boneB[idx3] * ry + boneWorldX[idx3]) * wt3;
                sumY += (boneC[idx3] * rx + boneD[idx3] * ry + boneWorldY[idx3]) * wt3;
            }

            outX[i] = sumX;
            outY[i] = sumY;
        }
    }

    /**
     * Evaluates a {@link WarpDeformer} directly on contiguous SoA arrays without
     * allocating per-vertex vector objects. Supports both bilinear and Catmull-Rom
     * bicubic interpolation plus tangent extrapolation matching {@link WarpDeformer#deformVertices}.
     */
    public static void evaluateWarpBatch(
            WarpDeformer deformer,
            float[] inX,
            float[] inY,
            float[] outX,
            float[] outY,
            int vertexCount) {
        if (vertexCount <= 0 || inX == null || inY == null || outX == null || outY == null) {
            return;
        }
        if (deformer == null || !deformer.enabled || deformer.mix <= 0.0f) {
            System.arraycopy(inX, 0, outX, 0, vertexCount);
            System.arraycopy(inY, 0, outY, 0, vertexCount);
            return;
        }

        float alpha = Math.max(0.0f, Math.min(1.0f, deformer.mix));
        float restX = deformer.restX;
        float restY = deformer.restY;
        float invW = 1.0f / deformer.restWidth;
        float invH = 1.0f / deformer.restHeight;
        int cols = deformer.cols;
        int rows = deformer.rows;
        float[] cp = deformer.controlPoints;
        boolean bilinear = deformer.mode == WarpDeformer.InterpolationMode.BILINEAR;

        for (int i = 0; i < vertexCount; i++) {
            float vx = inX[i];
            float vy = inY[i];
            float u = (vx - restX) * invW;
            float v = (vy - restY) * invH;
            float cu = u < 0.0f ? 0.0f : (u > 1.0f ? 1.0f : u);
            float cv = v < 0.0f ? 0.0f : (v > 1.0f ? 1.0f : v);

            float bx = evalCore(cp, cols, rows, cu, cv, 0, bilinear);
            float by = evalCore(cp, cols, rows, cu, cv, 1, bilinear);

            if (u < 0.0f) {
                float duX = (evalCore(cp, cols, rows, EXTRAPOLATION_EPS, cv, 0, bilinear)
                        - evalCore(cp, cols, rows, 0.0f, cv, 0, bilinear)) / EXTRAPOLATION_EPS;
                float duY = (evalCore(cp, cols, rows, EXTRAPOLATION_EPS, cv, 1, bilinear)
                        - evalCore(cp, cols, rows, 0.0f, cv, 1, bilinear)) / EXTRAPOLATION_EPS;
                bx += duX * u;
                by += duY * u;
            } else if (u > 1.0f) {
                float duX = (evalCore(cp, cols, rows, 1.0f, cv, 0, bilinear)
                        - evalCore(cp, cols, rows, 1.0f - EXTRAPOLATION_EPS, cv, 0, bilinear)) / EXTRAPOLATION_EPS;
                float duY = (evalCore(cp, cols, rows, 1.0f, cv, 1, bilinear)
                        - evalCore(cp, cols, rows, 1.0f - EXTRAPOLATION_EPS, cv, 1, bilinear)) / EXTRAPOLATION_EPS;
                bx += duX * (u - 1.0f);
                by += duY * (u - 1.0f);
            }

            if (v < 0.0f) {
                float dvX = (evalCore(cp, cols, rows, cu, EXTRAPOLATION_EPS, 0, bilinear)
                        - evalCore(cp, cols, rows, cu, 0.0f, 0, bilinear)) / EXTRAPOLATION_EPS;
                float dvY = (evalCore(cp, cols, rows, cu, EXTRAPOLATION_EPS, 1, bilinear)
                        - evalCore(cp, cols, rows, cu, 0.0f, 1, bilinear)) / EXTRAPOLATION_EPS;
                bx += dvX * v;
                by += dvY * v;
            } else if (v > 1.0f) {
                float dvX = (evalCore(cp, cols, rows, cu, 1.0f, 0, bilinear)
                        - evalCore(cp, cols, rows, cu, 1.0f - EXTRAPOLATION_EPS, 0, bilinear)) / EXTRAPOLATION_EPS;
                float dvY = (evalCore(cp, cols, rows, cu, 1.0f, 1, bilinear)
                        - evalCore(cp, cols, rows, cu, 1.0f - EXTRAPOLATION_EPS, 1, bilinear)) / EXTRAPOLATION_EPS;
                bx += dvX * (v - 1.0f);
                by += dvY * (v - 1.0f);
            }

            outX[i] = vx + (bx - vx) * alpha;
            outY[i] = vy + (by - vy) * alpha;
        }
    }

    /** Packs interleaved vertex coordinates ({@code [x0, y0, ...]}) into separate SoA arrays. */
    public static void packInterleavedToSoa(
            float[] interleaved, int offset, int stride, int vertexCount, float[] outX, float[] outY) {
        int idx = offset;
        for (int i = 0; i < vertexCount; i++) {
            outX[i] = interleaved[idx];
            outY[i] = interleaved[idx + 1];
            idx += stride;
        }
    }

    /** Writes SoA coordinates back into an interleaved vertex buffer. */
    public static void unpackSoaToInterleaved(
            float[] inX, float[] inY, int vertexCount, float[] interleaved, int offset, int stride) {
        int idx = offset;
        for (int i = 0; i < vertexCount; i++) {
            interleaved[idx] = inX[i];
            interleaved[idx + 1] = inY[i];
            idx += stride;
        }
    }

    private static float evalCore(
            float[] cp, int cols, int rows, float u, float v, int comp, boolean bilinear) {
        float fu = u * (cols - 1);
        float fv = v * (rows - 1);
        int ci = (int) Math.floor(fu);
        if (ci < 0) ci = 0;
        else if (ci > cols - 2) ci = cols - 2;
        int ri = (int) Math.floor(fv);
        if (ri < 0) ri = 0;
        else if (ri > rows - 2) ri = rows - 2;
        float tu = fu - ci;
        float tv = fv - ri;

        if (bilinear) {
            float p00 = sampleCp(cp, cols, rows, ci, ri, comp);
            float p10 = sampleCp(cp, cols, rows, ci + 1, ri, comp);
            float p01 = sampleCp(cp, cols, rows, ci, ri + 1, comp);
            float p11 = sampleCp(cp, cols, rows, ci + 1, ri + 1, comp);
            float top = p00 + (p10 - p00) * tu;
            float bot = p01 + (p11 - p01) * tu;
            return top + (bot - top) * tv;
        }

        float row0 = catmullRom(
                sampleCp(cp, cols, rows, ci - 1, ri - 1, comp),
                sampleCp(cp, cols, rows, ci, ri - 1, comp),
                sampleCp(cp, cols, rows, ci + 1, ri - 1, comp),
                sampleCp(cp, cols, rows, ci + 2, ri - 1, comp), tu);
        float row1 = catmullRom(
                sampleCp(cp, cols, rows, ci - 1, ri, comp),
                sampleCp(cp, cols, rows, ci, ri, comp),
                sampleCp(cp, cols, rows, ci + 1, ri, comp),
                sampleCp(cp, cols, rows, ci + 2, ri, comp), tu);
        float row2 = catmullRom(
                sampleCp(cp, cols, rows, ci - 1, ri + 1, comp),
                sampleCp(cp, cols, rows, ci, ri + 1, comp),
                sampleCp(cp, cols, rows, ci + 1, ri + 1, comp),
                sampleCp(cp, cols, rows, ci + 2, ri + 1, comp), tu);
        float row3 = catmullRom(
                sampleCp(cp, cols, rows, ci - 1, ri + 2, comp),
                sampleCp(cp, cols, rows, ci, ri + 2, comp),
                sampleCp(cp, cols, rows, ci + 1, ri + 2, comp),
                sampleCp(cp, cols, rows, ci + 2, ri + 2, comp), tu);
        return catmullRom(row0, row1, row2, row3, tv);
    }

    private static float sampleCp(float[] cp, int cols, int rows, int col, int row, int comp) {
        if (col < 0) {
            return 2.0f * sampleCp(cp, cols, rows, 0, row, comp) - sampleCp(cp, cols, rows, 1, row, comp);
        }
        if (col >= cols) {
            return 2.0f * sampleCp(cp, cols, rows, cols - 1, row, comp) - sampleCp(cp, cols, rows, cols - 2, row, comp);
        }
        if (row < 0) {
            return 2.0f * sampleCp(cp, cols, rows, col, 0, comp) - sampleCp(cp, cols, rows, col, 1, comp);
        }
        if (row >= rows) {
            return 2.0f * sampleCp(cp, cols, rows, col, rows - 1, comp) - sampleCp(cp, cols, rows, col, rows - 2, comp);
        }
        return cp[(row * cols + col) * 2 + comp];
    }

    /**
     * Evaluates a runtime {@link MeshAttachment} (unweighted or up to 4 bone influences per vertex,
     * with no active {@code slot.deform}) using contiguous SoA affine transforms.
     * Returns {@code false} if the attachment should fall back to {@code VertexAttachment.computeWorldVertices}.
     */
    public static boolean evaluateRuntimeMeshAttachment(
            MeshAttachment attachment, Slot slot, float[] worldVertices, int offset, int stride) {
        if (attachment == null || slot == null || slot.bone == null || slot.bone.skeleton == null
                || worldVertices == null || stride < 2) {
            return false;
        }
        if (slot.deform != null && slot.deform.size > 0) {
            return false;
        }
        int vertexCount = attachment.worldVerticesLength >> 1;
        if (vertexCount <= 0) {
            return true;
        }
        float[] srcVerts = attachment.vertices;
        int[] bonesArray = attachment.bones;
        if (srcVerts == null) {
            return false;
        }
        if (bonesArray == null) {
            Bone b = slot.bone;
            float a = b.a, bb = b.b, c = b.c, d = b.d, wx = b.worldX, wy = b.worldY;
            int outIdx = offset;
            for (int i = 0; i < vertexCount; i++) {
                float vx = srcVerts[i * 2];
                float vy = srcVerts[i * 2 + 1];
                worldVertices[outIdx] = vx * a + vy * bb + wx;
                worldVertices[outIdx + 1] = vx * c + vy * d + wy;
                outIdx += stride;
            }
            return true;
        }
        // Check if every vertex has at most 4 bone influences.
        int scan = 0;
        for (int i = 0; i < vertexCount; i++) {
            if (scan >= bonesArray.length) return false;
            int inf = bonesArray[scan++];
            if (inf > 4 || inf < 0 || scan + inf > bonesArray.length) {
                return false;
            }
            scan += inf;
        }
        Object[] skelBones = slot.bone.skeleton.bones.items;
        int bo = 0;
        int wi = 0;
        int outIdx = offset;
        for (int i = 0; i < vertexCount; i++) {
            int inf = bonesArray[bo++];
            float sx = 0.0f;
            float sy = 0.0f;
            for (int k = 0; k < inf; k++) {
                Bone bone = (Bone) skelBones[bonesArray[bo++]];
                float vx = srcVerts[wi];
                float vy = srcVerts[wi + 1];
                float wt = srcVerts[wi + 2];
                wi += 3;
                sx += (vx * bone.a + vy * bone.b + bone.worldX) * wt;
                sy += (vx * bone.c + vy * bone.d + bone.worldY) * wt;
            }
            worldVertices[outIdx] = sx;
            worldVertices[outIdx + 1] = sy;
            outIdx += stride;
        }
        return true;
    }

    private static float catmullRom(float p0, float p1, float p2, float p3, float t) {
        float t2 = t * t;
        float t3 = t2 * t;
        return 0.5f * ((2.0f * p1)
                + (-p0 + p2) * t
                + (2.0f * p0 - 5.0f * p1 + 4.0f * p2 - p3) * t2
                + (-p0 + 3.0f * p1 - 3.0f * p2 + p3) * t3);
    }
}
