package com.ownProject.rigflow.editor.runtime.constraint;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.RigMath;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import java.util.Arrays;

/**
 * Deterministic fixed-timestep spring-damper / inertial secondary motion solver.
 *
 * <p>Calling {@link #updateConstraint()} alone never advances simulation time when
 * {@code pendingDelta == 0}; callers advance the simulation explicitly via {@link #step(float)}
 * or {@link Skeleton#stepPhysics(float)} so hovering, picking, and repeated sync passes never
 * cause physics drift.</p>
 */
public class SpringPhysicsConstraint extends ConstraintSolver {
    private static final float MAX_ACCUMULATED_DT = 0.25f;
    private static final int MAX_SUBSTEPS = 16;
    private static final float MIN_BONE_LENGTH = 20.0f;
    private static final float MAX_TIP_SPEED = 4000.0f;
    private static final float TWO_PI = MathUtils.PI * 2.0f;

    public final SpringPhysicsConstraintData physicsConstraintData;
    public final Array<Bone> bones;
    public boolean active;

    private float[] tipX;
    private float[] tipY;
    private float[] velX;
    private float[] velY;
    private float[] prevRootX;
    private float[] prevRootY;
    private float[] lastAngleOffsetDeg;
    private float[] lastTxOffset;
    private float[] lastTyOffset;
    private float[] lastScaleOffset;
    private boolean[] initialized;
    private float windPhase;
    private float pendingDelta;

    public SpringPhysicsConstraint(SpringPhysicsConstraintData data, Skeleton skeleton) {
        if (data == null) {
            throw new IllegalArgumentException("data cannot be null.");
        }
        if (skeleton == null) {
            throw new IllegalArgumentException("skeleton cannot be null.");
        }
        this.physicsConstraintData = data;
        this.physicsConstraintData.clamp();
        this.bones = new Array<>(data.bones.size);
        for (int i = 0; i < data.bones.size; ++i) {
            BoneData boneData = data.bones.get(i);
            if (boneData == null) {
                continue;
            }
            Bone bone = skeleton.findBone(boneData.name);
            if (bone != null) {
                this.bones.add(bone);
            }
        }
        this.allocateState(this.bones.size);
    }

    private void allocateState(int count) {
        this.tipX = new float[count];
        this.tipY = new float[count];
        this.velX = new float[count];
        this.velY = new float[count];
        this.prevRootX = new float[count];
        this.prevRootY = new float[count];
        this.lastAngleOffsetDeg = new float[count];
        this.lastTxOffset = new float[count];
        this.lastTyOffset = new float[count];
        this.lastScaleOffset = new float[count];
        this.initialized = new boolean[count];
    }

    /** Re-binds the solver's bone list without discarding live state when bone count matches. */
    public void rebindBones(Skeleton skeleton) {
        this.physicsConstraintData.clamp();
        Array<Bone> next = new Array<>(this.physicsConstraintData.bones.size);
        for (int i = 0; i < this.physicsConstraintData.bones.size; ++i) {
            BoneData bd = this.physicsConstraintData.bones.get(i);
            if (bd == null) {
                continue;
            }
            Bone bone = skeleton.findBone(bd.name);
            if (bone != null) {
                next.add(bone);
            }
        }
        boolean unchanged = next.size == this.bones.size;
        if (unchanged) {
            for (int i = 0; i < next.size; ++i) {
                if (next.get(i) != this.bones.get(i)) {
                    unchanged = false;
                    break;
                }
            }
        }
        if (!unchanged) {
            this.bones.clear();
            this.bones.addAll(next);
            this.allocateState(this.bones.size);
            this.resetSimulation();
        }
    }

    @Override
    public final ConstraintData getData() {
        return this.physicsConstraintData;
    }

    @Override
    public final Array<Bone> getConstrainedBones() {
        return this.bones;
    }

    @Override
    public final boolean isActive() {
        return this.active;
    }

    @Override
    public final void setActive(boolean active) {
        this.active = active;
    }

    @Override
    public final boolean isTargetActive() {
        return this.bones.notEmpty() && this.bones.first().active;
    }

    @Override
    public final void registerDependencies(Skeleton skeleton, ConstraintPipeline pipeline) {
        int count = this.bones.size;
        if (count == 0) {
            return;
        }
        for (int i = 0; i < count; ++i) {
            pipeline.sortBone(this.bones.get(i));
        }
        pipeline.enqueueSolver(this);
        for (int i = 0; i < count; ++i) {
            Bone bone = this.bones.get(i);
            pipeline.resetBoneChildren(bone.children);
            if (i > 0) {
                pipeline.markResetIfNotCached(bone);
                bone.sorted = true;
            }
        }
    }

    @Override
    public final void resetToSetupPose() {
        // Parameters live on physicsConstraintData; resetting simulation clears transient motion state.
        this.resetSimulation();
    }

    /** Queues elapsed simulation time to be consumed on the next {@link #updateConstraint()} pass. */
    public final void step(float deltaSeconds) {
        if (!Float.isFinite(deltaSeconds) || deltaSeconds <= 0.0f) {
            return;
        }
        this.pendingDelta = Math.min(this.pendingDelta + deltaSeconds, MAX_ACCUMULATED_DT);
    }

    /** Clears all particle velocities, tip positions, wind phase, and applied offsets. */
    public final void resetSimulation() {
        Arrays.fill(this.tipX, 0.0f);
        Arrays.fill(this.tipY, 0.0f);
        Arrays.fill(this.velX, 0.0f);
        Arrays.fill(this.velY, 0.0f);
        Arrays.fill(this.prevRootX, 0.0f);
        Arrays.fill(this.prevRootY, 0.0f);
        Arrays.fill(this.lastAngleOffsetDeg, 0.0f);
        Arrays.fill(this.lastTxOffset, 0.0f);
        Arrays.fill(this.lastTyOffset, 0.0f);
        Arrays.fill(this.lastScaleOffset, 0.0f);
        Arrays.fill(this.initialized, false);
        this.windPhase = 0.0f;
        this.pendingDelta = 0.0f;
    }

    /** Returns the most recently computed rotation offset (degrees) for link {@code index}. */
    public final float getLastAngleOffsetDeg(int index) {
        if (index < 0 || index >= this.lastAngleOffsetDeg.length) {
            return 0.0f;
        }
        return this.lastAngleOffsetDeg[index];
    }

    @Override
    public final void updateConstraint() {
        int count = this.bones.size;
        if (count == 0) {
            this.pendingDelta = 0.0f;
            return;
        }
        SpringPhysicsConstraintData data = this.physicsConstraintData;
        data.clamp();

        float dtRemaining = this.pendingDelta;
        boolean advance = dtRemaining > 0.0f;
        int substeps = 0;
        float h = 1.0f / data.stepRate;
        if (advance) {
            substeps = Math.min(MAX_SUBSTEPS, Math.max(1, (int)Math.ceil(dtRemaining / h)));
            h = dtRemaining / substeps;
        }

        float stiffnessK = data.strength * data.strength;
        float invMass = 1.0f / data.mass;
        float dampFactor = advance ? (float)Math.exp(-data.damping * 10.0f * h) : 1.0f;
        float minAngle = data.minAngleDeg;
        float maxAngle = data.maxAngleDeg;

        for (int i = 0; i < count; ++i) {
            Bone bone = this.bones.get(i);
            if (bone == null) {
                continue;
            }
            if (!bone.appliedValid) {
                bone.updateAppliedTransform();
            }
            // Refresh kinematic world transform from updated parent (previous link may have rotated).
            if (i > 0 && bone.parent != null) {
                bone.updateWorldTransform(bone.ax, bone.ay, bone.arotation, bone.ascaleX, bone.ascaleY, bone.ashearX, bone.ashearY);
            }

            float rootX = bone.worldX;
            float rootY = bone.worldY;
            float boneLen = Math.max(Math.abs(bone.boneData.length * bone.ascaleX), MIN_BONE_LENGTH);
            float dirLen = (float)Math.hypot(bone.a, bone.c);
            float unitX = dirLen > 1.0E-5f ? bone.a / dirLen : 1.0f;
            float unitY = dirLen > 1.0E-5f ? bone.c / dirLen : 0.0f;
            float targetHeading = RigMath.atan2(unitY, unitX);
            float targetTipX = rootX + unitX * boneLen;
            float targetTipY = rootY + unitY * boneLen;

            if (!this.initialized[i] || !Float.isFinite(this.tipX[i]) || !Float.isFinite(this.tipY[i])) {
                this.tipX[i] = targetTipX;
                this.tipY[i] = targetTipY;
                this.velX[i] = 0.0f;
                this.velY[i] = 0.0f;
                this.prevRootX[i] = rootX;
                this.prevRootY[i] = rootY;
                this.lastAngleOffsetDeg[i] = 0.0f;
                this.lastTxOffset[i] = 0.0f;
                this.lastTyOffset[i] = 0.0f;
                this.lastScaleOffset[i] = 0.0f;
                this.initialized[i] = true;
            } else if (advance) {
                float rootDx = rootX - this.prevRootX[i];
                float rootDy = rootY - this.prevRootY[i];
                this.prevRootX[i] = rootX;
                this.prevRootY[i] = rootY;

                float tx = this.tipX[i];
                float ty = this.tipY[i];
                float vx = this.velX[i];
                float vy = this.velY[i];

                // Inertial lag from anchor translation: moving root right leaves the tip behind.
                float inertiaKickX = -rootDx * data.inertia;
                float inertiaKickY = -rootDy * data.inertia;
                tx += inertiaKickX * 0.5f;
                ty += inertiaKickY * 0.5f;
                if (dtRemaining > 1.0E-5f) {
                    vx += (inertiaKickX / dtRemaining) * 0.35f;
                    vy += (inertiaKickY / dtRemaining) * 0.35f;
                }

                float phaseBase = this.windPhase + i * 0.65f;
                float angleOffsetDeg = 0.0f;
                float localTxOffset = 0.0f;
                float localTyOffset = 0.0f;
                float scaleOffset = 0.0f;

                for (int s = 0; s < substeps; ++s) {
                    float stepPhase = phaseBase + data.windFrequency * TWO_PI * (s * h);
                    float gust = 0.7f + 0.3f * (float)Math.sin(stepPhase);
                    float fx = (targetTipX - tx) * stiffnessK * invMass + data.gravityX + data.windX * gust;
                    float fy = (targetTipY - ty) * stiffnessK * invMass + data.gravityY + data.windY * gust;

                    vx = (vx + fx * h) * dampFactor;
                    vy = (vy + fy * h) * dampFactor;
                    float speed = (float)Math.hypot(vx, vy);
                    if (speed > MAX_TIP_SPEED) {
                        float clampScale = MAX_TIP_SPEED / speed;
                        vx *= clampScale;
                        vy *= clampScale;
                    }

                    tx += vx * h;
                    ty += vy * h;

                    float dx = tx - rootX;
                    float dy = ty - rootY;
                    float dist = (float)Math.hypot(dx, dy);
                    if (dist < 1.0E-4f) {
                        dx = unitX * boneLen;
                        dy = unitY * boneLen;
                        dist = boneLen;
                    }

                    if (data.translateMix <= 0.0f) {
                        float proj = boneLen / dist;
                        tx = rootX + dx * proj;
                        ty = rootY + dy * proj;
                        // Remove radial velocity component for rigid pendulum conservation.
                        float rnx = (tx - rootX) / boneLen;
                        float rny = (ty - rootY) / boneLen;
                        float radialVel = vx * rnx + vy * rny;
                        vx -= radialVel * rnx;
                        vy -= radialVel * rny;
                    } else if (data.limitTranslation > 0.0f) {
                        float deltaFromTarget = (float)Math.hypot(tx - targetTipX, ty - targetTipY);
                        if (deltaFromTarget > data.limitTranslation) {
                            float pull = data.limitTranslation / deltaFromTarget;
                            tx = targetTipX + (tx - targetTipX) * pull;
                            ty = targetTipY + (ty - targetTipY) * pull;
                        }
                    }

                    float simHeading = RigMath.atan2(ty - rootY, tx - rootX);
                    float rawDeltaDeg = normalizeAngleDeg((simHeading - targetHeading) * MathUtils.radiansToDegrees);
                    float clampedDeltaDeg = Math.max(minAngle, Math.min(maxAngle, rawDeltaDeg));
                    if (clampedDeltaDeg != rawDeltaDeg) {
                        float clampedRad = targetHeading + clampedDeltaDeg * MathUtils.degreesToRadians;
                        float effectiveLen = data.translateMix > 0.0f
                                ? Math.max(1.0E-3f, (float)Math.hypot(tx - rootX, ty - rootY))
                                : boneLen;
                        tx = rootX + (float)Math.cos(clampedRad) * effectiveLen;
                        ty = rootY + (float)Math.sin(clampedRad) * effectiveLen;
                        vx *= 0.25f;
                        vy *= 0.25f;
                    }
                    angleOffsetDeg = clampedDeltaDeg;
                }

                this.tipX[i] = Float.isFinite(tx) ? tx : targetTipX;
                this.tipY[i] = Float.isFinite(ty) ? ty : targetTipY;
                this.velX[i] = Float.isFinite(vx) ? vx : 0.0f;
                this.velY[i] = Float.isFinite(vy) ? vy : 0.0f;

                float signFlip = (bone.parent != null && bone.parent.a * bone.parent.d - bone.parent.b * bone.parent.c < 0.0f) ? -1.0f : 1.0f;
                this.lastAngleOffsetDeg[i] = angleOffsetDeg * data.rotateMix * signFlip;

                if (data.translateMix > 0.0f && bone.parent != null) {
                    float wdx = (this.tipX[i] - targetTipX) * data.translateMix;
                    float wdy = (this.tipY[i] - targetTipY) * data.translateMix;
                    float pa = bone.parent.a;
                    float pb = bone.parent.b;
                    float pc = bone.parent.c;
                    float pd = bone.parent.d;
                    float det = pa * pd - pb * pc;
                    if (Math.abs(det) > 1.0E-6f) {
                        float invDet = 1.0f / det;
                        localTxOffset = (wdx * pd - wdy * pb) * invDet;
                        localTyOffset = (wdy * pa - wdx * pc) * invDet;
                    }
                }
                this.lastTxOffset[i] = localTxOffset;
                this.lastTyOffset[i] = localTyOffset;

                if (data.scaleMix > 0.0f) {
                    float speedNorm = Math.min(1.0f, (float)Math.hypot(this.velX[i], this.velY[i]) / 800.0f);
                    scaleOffset = speedNorm * 0.25f * data.scaleMix;
                }
                this.lastScaleOffset[i] = scaleOffset;
            }

            float sxMul = Math.max(0.75f, Math.min(1.35f, 1.0f + this.lastScaleOffset[i]));
            float syMul = 1.0f / sxMul;
            bone.updateWorldTransform(
                    bone.ax + this.lastTxOffset[i],
                    bone.ay + this.lastTyOffset[i],
                    bone.arotation + this.lastAngleOffsetDeg[i],
                    bone.ascaleX * sxMul,
                    bone.ascaleY * syMul,
                    bone.ashearX,
                    bone.ashearY);
        }

        if (advance) {
            this.windPhase = (this.windPhase + data.windFrequency * TWO_PI * dtRemaining) % TWO_PI;
            this.pendingDelta = 0.0f;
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

    @Override
    public String toString() {
        return this.physicsConstraintData.name;
    }
}
