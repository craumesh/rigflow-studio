package com.ownProject.rigflow.editor.runtime.constraint;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.RigMath;

/**
 * Deterministic 2D FABRIK (Forward And Backward Reaching Inverse Kinematics) solver for multi-bone chains.
 *
 * <p>Supports collinear bend-direction seeding, per-joint angular limits during the backward pass,
 * softness falloff, mix blending, and optional volume-preserving squash-and-stretch on unreachable targets.</p>
 */
public final class FabrikIkSolver {
    private static final int MAX_ITERATIONS = 16;
    private static final float CONVERGENCE_EPS = 0.01f;
    private static final float MIN_SEGMENT_LEN = 1.0E-3f;

    private FabrikIkSolver() {
    }

    public static void solve(
            Array<Bone> bones,
            float targetX,
            float targetY,
            int bendDirection,
            boolean compress,
            boolean stretch,
            boolean uniform,
            float mix,
            float squashStretch,
            float minJointAngleDeg,
            float maxJointAngleDeg) {
        if (bones == null || bones.size < 2) {
            return;
        }
        int n = bones.size;
        for (int i = 0; i < n; ++i) {
            Bone bone = bones.get(i);
            if (!bone.appliedValid) {
                bone.updateAppliedTransform();
            }
            // Refresh kinematic FK world positions because IkConstraint marks non-root chain bones sorted.
            if (i > 0) {
                bone.updateWorldTransform(bone.ax, bone.ay, bone.arotation, bone.ascaleX, bone.ascaleY, bone.ashearX, bone.ashearY);
            }
        }
        if (mix <= 0.0f) {
            for (int i = 0; i < n; ++i) {
                bones.get(i).update();
            }
            return;
        }
        float alpha = Math.max(0.0f, Math.min(1.0f, mix));
        int dir = bendDirection >= 0 ? 1 : -1;
        float minAng = Math.max(-180.0f, Math.min(180.0f, minJointAngleDeg));
        float maxAng = Math.max(-180.0f, Math.min(180.0f, maxJointAngleDeg));
        if (minAng > maxAng) {
            float mid = 0.5f * (minAng + maxAng);
            minAng = mid;
            maxAng = mid;
        }
        boolean hasLimits = minAng > -179.999f || maxAng < 179.999f;

        float[] px = new float[n + 1];
        float[] py = new float[n + 1];
        float[] lengths = new float[n];
        float[] origScaleX = new float[n];
        float[] origScaleY = new float[n];

        float totalLength = 0.0f;
        for (int i = 0; i < n; ++i) {
            Bone b = bones.get(i);
            px[i] = b.worldX;
            py[i] = b.worldY;
            origScaleX[i] = b.ascaleX;
            origScaleY[i] = b.ascaleY;
            float segLen;
            if (i < n - 1) {
                Bone next = bones.get(i + 1);
                segLen = (float)Math.hypot(next.worldX - b.worldX, next.worldY - b.worldY);
                if (segLen < MIN_SEGMENT_LEN) {
                    segLen = Math.abs(b.boneData.length * b.ascaleX);
                }
            } else {
                segLen = Math.abs(b.boneData.length * b.ascaleX);
            }
            segLen = Math.max(segLen, MIN_SEGMENT_LEN);
            lengths[i] = segLen;
            totalLength += segLen;
        }

        Bone last = bones.get(n - 1);
        float lastDirLen = (float)Math.hypot(last.a, last.c);
        float lastUx = lastDirLen > 1.0E-5f ? last.a / lastDirLen : 1.0f;
        float lastUy = lastDirLen > 1.0E-5f ? last.c / lastDirLen : 0.0f;
        px[n] = px[n - 1] + lastUx * lengths[n - 1];
        py[n] = py[n - 1] + lastUy * lengths[n - 1];

        float originX = px[0];
        float originY = py[0];
        float toTargetX = targetX - originX;
        float toTargetY = targetY - originY;
        float targetDist = (float)Math.hypot(toTargetX, toTargetY);

        float stretchMul = 1.0f;
        if (targetDist >= totalLength - 1.0E-4f) {
            float rayAngle = targetDist > 1.0E-5f ? RigMath.atan2(toTargetY, toTargetX) : RigMath.atan2(lastUy, lastUx);
            float segAngle = rayAngle;
            for (int i = 0; i < n; ++i) {
                if (i > 0 && hasLimits) {
                    float prevAngle = RigMath.atan2(py[i] - py[i - 1], px[i] - px[i - 1]);
                    float relDeg = normalizeAngleDeg((rayAngle - prevAngle) * MathUtils.radiansToDegrees);
                    float clampedRel = Math.max(minAng, Math.min(maxAng, relDeg));
                    segAngle = prevAngle + clampedRel * MathUtils.degreesToRadians;
                } else {
                    segAngle = rayAngle;
                }
                px[i + 1] = px[i] + (float)Math.cos(segAngle) * lengths[i];
                py[i + 1] = py[i] + (float)Math.sin(segAngle) * lengths[i];
            }
            if (stretch && totalLength > MIN_SEGMENT_LEN) {
                float rawRatio = targetDist / totalLength;
                stretchMul = 1.0f + (rawRatio - 1.0f) * alpha;
            }
        } else {
            // Seed collinear chains gently toward bendDirection so FABRIK folds deterministically.
            if (targetDist > 1.0E-4f) {
                float maxPerp = 0.0f;
                float invDist = 1.0f / targetDist;
                float nx = -toTargetY * invDist;
                float ny = toTargetX * invDist;
                for (int i = 1; i < n; ++i) {
                    float perp = Math.abs((px[i] - originX) * nx + (py[i] - originY) * ny);
                    if (perp > maxPerp) {
                        maxPerp = perp;
                    }
                }
                if (maxPerp < 0.005f * totalLength) {
                    float bump = 0.08f * totalLength * dir;
                    for (int i = 1; i < n; ++i) {
                        float arch = (float)Math.sin(Math.PI * ((double)i / n));
                        px[i] += nx * bump * arch;
                        py[i] += ny * bump * arch;
                    }
                }
            }

            for (int iter = 0; iter < MAX_ITERATIONS; ++iter) {
                if (Math.hypot(px[n] - targetX, py[n] - targetY) <= CONVERGENCE_EPS) {
                    break;
                }
                // Forward reaching: tip -> root
                px[n] = targetX;
                py[n] = targetY;
                for (int i = n - 1; i >= 0; --i) {
                    float dx = px[i] - px[i + 1];
                    float dy = py[i] - py[i + 1];
                    float d = (float)Math.hypot(dx, dy);
                    if (d < 1.0E-5f) {
                        dx = -1.0f;
                        dy = 0.0f;
                        d = 1.0f;
                    }
                    float r = lengths[i] / d;
                    px[i] = px[i + 1] + dx * r;
                    py[i] = py[i + 1] + dy * r;
                }

                // Backward reaching: root -> tip with optional per-joint angle clamp
                px[0] = originX;
                py[0] = originY;
                for (int i = 0; i < n; ++i) {
                    float dx = px[i + 1] - px[i];
                    float dy = py[i + 1] - py[i];
                    float segAngle = (dx * dx + dy * dy > 1.0E-10f) ? RigMath.atan2(dy, dx) : 0.0f;
                    if (i > 0 && hasLimits) {
                        float prevAngle = RigMath.atan2(py[i] - py[i - 1], px[i] - px[i - 1]);
                        float relDeg = normalizeAngleDeg((segAngle - prevAngle) * MathUtils.radiansToDegrees);
                        float clamped = Math.max(minAng, Math.min(maxAng, relDeg));
                        segAngle = prevAngle + clamped * MathUtils.degreesToRadians;
                    }
                    px[i + 1] = px[i] + (float)Math.cos(segAngle) * lengths[i];
                    py[i + 1] = py[i] + (float)Math.sin(segAngle) * lengths[i];
                }
            }

            if (compress && targetDist < totalLength * 0.5f && totalLength > MIN_SEGMENT_LEN) {
                float rawCompress = Math.max(0.5f, 0.5f + targetDist / totalLength);
                stretchMul = 1.0f + (rawCompress - 1.0f) * alpha;
            }
        }

        float sxFactor = stretchMul;
        float syFactor = 1.0f;
        if (Math.abs(sxFactor - 1.0f) > 1.0E-5f) {
            if (uniform) {
                syFactor = sxFactor;
            } else if (squashStretch > 0.0f) {
                float sq = Math.max(0.0f, Math.min(1.0f, squashStretch));
                float invSqrt = 1.0f / (float)Math.sqrt(Math.max(sxFactor, 0.05f));
                syFactor = 1.0f + (invSqrt - 1.0f) * sq;
            }
        }

        // Convert solved world segment directions into parent-local rotations sequentially.
        for (int i = 0; i < n; ++i) {
            Bone bone = bones.get(i);
            Bone parent = bone.parent;
            float worldAngleDeg = RigMath.atan2(py[i + 1] - py[i], px[i + 1] - px[i]) * MathUtils.radiansToDegrees;
            float targetLocalRotDeg;
            if (parent != null) {
                float parentWorldAngleDeg = RigMath.atan2(parent.c, parent.a) * MathUtils.radiansToDegrees;
                float det = parent.a * parent.d - parent.b * parent.c;
                float sign = det < 0.0f ? -1.0f : 1.0f;
                targetLocalRotDeg = (worldAngleDeg - parentWorldAngleDeg) * sign - bone.ashearX;
            } else {
                targetLocalRotDeg = worldAngleDeg - bone.ashearX;
            }
            if (bone.ascaleX < 0.0f) {
                targetLocalRotDeg += 180.0f;
            }
            float delta = normalizeAngleDeg(targetLocalRotDeg - bone.arotation);
            float blendedRot = bone.arotation + delta * alpha;
            bone.updateWorldTransform(
                    bone.ax,
                    bone.ay,
                    blendedRot,
                    origScaleX[i] * sxFactor,
                    origScaleY[i] * syFactor,
                    bone.ashearX,
                    bone.ashearY);
        }
    }

    private static float normalizeAngleDeg(float deg) {
        float out = deg;
        while (out > 180.0f) {
            out -= 360.0f;
        }
        while (out < -180.0f) {
            out += 360.0f;
        }
        return out;
    }
}
