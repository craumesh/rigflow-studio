package com.ownProject.rigflow.editor.runtime.constraint;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.RigMath;
import com.ownProject.rigflow.editor.runtime.Skeleton;

public class IkConstraint extends ConstraintSolver {
    public final IkConstraintData ikConstraintData;
    public final Array<Bone> bones;
    Bone target;
    public int bendDirection;
    public boolean compress;
    public boolean stretch;
    public float mix = 1.0f;
    public float softness;
    public boolean active;

    public IkConstraint(IkConstraintData data, Skeleton skeleton) {
        if (data == null) {
            throw new IllegalArgumentException("data cannot be null.");
        }
        if (skeleton == null) {
            throw new IllegalArgumentException("skeleton cannot be null.");
        }
        this.ikConstraintData = data;
        this.resetToSetupPose();
        this.bones = new Array<>(data.bones.size);
        for (BoneData boneData : data.bones) {
            this.bones.add(skeleton.findBone(boneData.name));
        }
        this.target = skeleton.findBone(data.target.name);
    }

    @Override
    public final ConstraintData getData() {
        return this.ikConstraintData;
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
        return this.target.active;
    }

    @Override
    public final void resetToSetupPose() {
        this.mix = this.ikConstraintData.mix;
        this.softness = this.ikConstraintData.softness;
        this.bendDirection = this.ikConstraintData.bendDirection;
        this.compress = this.ikConstraintData.shouldCompress;
        this.stretch = this.ikConstraintData.shouldStretch;
    }

    @Override
    public final void registerDependencies(Skeleton skeleton, ConstraintPipeline pipeline) {
        pipeline.sortBone(this.target);
        Bone firstBone = this.bones.first();
        pipeline.sortBone(firstBone);
        if (this.bones.size > 1) {
            for (int i = 1; i < this.bones.size; ++i) {
                pipeline.markResetIfNotCached(this.bones.get(i));
            }
        }
        pipeline.enqueueSolver(this);
        pipeline.resetBoneChildren(firstBone.children);
        for (int i = 1; i < this.bones.size - 1; ++i) {
            pipeline.resetBoneChildren(this.bones.get(i).children);
        }
        for (int i = 1; i < this.bones.size; ++i) {
            this.bones.get(i).sorted = true;
        }
    }

    @Override
    public final void updateConstraint() {
        Bone parent = this.target;
        Array<Bone> boneList = this.bones;
        switch (boneList.size) {
            case 1:
                IkConstraint.apply(boneList.first(), parent.worldX, parent.worldY, this.compress, this.stretch, this.ikConstraintData.isUniform, this.mix);
                break;
            case 2:
                Bone firstBone = boneList.first();
                Bone child = boneList.get(1);
                float targetX = parent.worldX;
                float targetY = parent.worldY;
                int bendDir = this.bendDirection;
                boolean isStretch = this.stretch;
                float soft = this.softness;
                float alpha = this.mix;
                parent = firstBone;
                if (firstBone == null) {
                    throw new IllegalArgumentException("parent cannot be null.");
                }
                if (child == null) {
                    throw new IllegalArgumentException("child cannot be null.");
                }
                if (alpha == 0.0f) {
                    child.update();
                    break;
                }
                if (!parent.appliedValid) {
                    parent.updateAppliedTransform();
                }
                if (!child.appliedValid) {
                    child.updateAppliedTransform();
                }
                float px = parent.ax;
                float py = parent.ay;
                float psx = parent.ascaleX;
                float sx = psx;
                float psy = parent.ascaleY;
                float csx = child.ascaleX;
                int os1;
                int s2;
                if (psx < 0.0f) {
                    psx = -psx;
                    os1 = 180;
                    s2 = -1;
                } else {
                    os1 = 0;
                    s2 = 1;
                }
                if (psy < 0.0f) {
                    psy = -psy;
                    s2 = -s2;
                }
                int os2;
                if (csx < 0.0f) {
                    csx = -csx;
                    os2 = 180;
                } else {
                    os2 = 0;
                }
                float cx = child.ax;
                float a = parent.a;
                float b = parent.b;
                float c = parent.c;
                float d = parent.d;
                boolean uniformScale = Math.abs(psx - psy) <= 1.0E-4f;
                float y;
                float x;
                float cy;
                if (!uniformScale) {
                    cy = 0.0f;
                    x = a * cx + parent.worldX;
                    y = c * cx + parent.worldY;
                } else {
                    cy = child.ay;
                    x = a * cx + b * cy + parent.worldX;
                    y = c * cx + d * cy + parent.worldY;
                }
                Bone grandparent = parent.parent;
                a = grandparent.a;
                b = grandparent.b;
                c = grandparent.c;
                d = grandparent.d;
                float invDet = 1.0f / (a * d - b * c);
                x -= grandparent.worldX;
                y -= grandparent.worldY;
                float l1 = (x * d - y * b) * invDet - px;
                x = (y * a - x * c) * invDet - py;
                l1 = (float)Math.sqrt(l1 * l1 + x * x);
                float l2 = child.boneData.length * csx;
                if (l1 < 1.0E-4f) {
                    IkConstraint.apply(parent, targetX, targetY, false, isStretch, false, alpha);
                    child.updateWorldTransform(cx, cy, 0.0f, child.ascaleX, child.ascaleY, child.ashearX, child.ashearY);
                    break;
                }
                x = targetX - grandparent.worldX;
                y = targetY - grandparent.worldY;
                targetX = (x * d - y * b) * invDet - px;
                x = (y * a - x * c) * invDet - py;
                targetY = targetX * targetX + x * x;
                if (soft != 0.0f) {
                    soft *= psx * (csx + 1.0f) / 2.0f;
                    csx = (float)Math.sqrt(targetY);
                    y = csx - l1 - l2 * psx + soft;
                    if (y > 0.0f) {
                        float p = Math.min(1.0f, y / (soft * 2.0f)) - 1.0f;
                        p = (y - soft * (1.0f - p * p)) / csx;
                        targetX -= p * targetX;
                        x -= p * x;
                        targetY = targetX * targetX + x * x;
                    }
                }
                if (uniformScale) {
                    l2 *= psx;
                    csx = (targetY - l1 * l1 - l2 * l2) / (l1 * 2.0f * l2);
                    if (csx < -1.0f) {
                        csx = -1.0f;
                    } else if (csx > 1.0f) {
                        csx = 1.0f;
                        if (isStretch) {
                            sx *= ((float)Math.sqrt(targetY) / (l1 + l2) - 1.0f) * alpha + 1.0f;
                        }
                    }
                    targetY = (float)Math.acos(csx) * (float)bendDir;
                    a = l1 + l2 * csx;
                    csx = targetY;
                    b = l2 * (float)Math.sin(csx);
                    targetX = RigMath.atan2(x * a - targetX * b, targetX * a + x * b);
                } else {
                    a = psx * l2;
                    b = psy * l2;
                    csx = a * a;
                    y = b * b;
                    float ta = RigMath.atan2(x, targetX);
                    c = y * l1 * l1 + csx * targetY - csx * y;
                    targetX = -2.0f * y * l1;
                    float c2 = y - csx;
                    d = targetX * targetX - 4.0f * c2 * c;
                    boolean rootFound = false;
                    float r;
                    if (d >= 0.0f) {
                        soft = (float)Math.sqrt(d);
                        if (targetX < 0.0f) {
                            soft = -soft;
                        }
                        soft = -(targetX + soft) / 2.0f;
                        targetX = soft / c2;
                        c2 = c / soft;
                        r = Math.abs(targetX) < Math.abs(c2) ? targetX : c2;
                        if (r * r <= targetY) {
                            y = (float)Math.sqrt(targetY - r * r) * (float)bendDir;
                            targetX = ta - RigMath.atan2(y, r);
                            targetY = RigMath.atan2(y / psy, (r - l1) / psx);
                            rootFound = true;
                        }
                    }
                    if (!rootFound) {
                        soft = MathUtils.PI;
                        targetX = l1 - a;
                        c2 = targetX * targetX;
                        r = 0.0f;
                        psx = 0.0f;
                        psy = l1 + a;
                        invDet = psy * psy;
                        l2 = 0.0f;
                        c = -a * l1 / (csx - y);
                        if (c >= -1.0f && c <= 1.0f) {
                            csx = c = (float)Math.acos(c);
                            x = a * (float)Math.cos(csx) + l1;
                            csx = c;
                            y = b * (float)Math.sin(csx);
                            d = x * x + y * y;
                            if (d < c2) {
                                soft = c;
                                c2 = d;
                                targetX = x;
                                r = y;
                            }
                            if (d > invDet) {
                                psx = c;
                                invDet = d;
                                psy = x;
                                l2 = y;
                            }
                        }
                        if (targetY <= (c2 + invDet) / 2.0f) {
                            targetX = ta - RigMath.atan2(r * bendDir, targetX);
                            targetY = soft * bendDir;
                        } else {
                            targetX = ta - RigMath.atan2(l2 * bendDir, psy);
                            targetY = psx * bendDir;
                        }
                    }
                }
                csx = RigMath.atan2(cy, cx) * s2;
                y = parent.arotation;
                targetX = (targetX - csx) * MathUtils.radiansToDegrees + os1 - y;
                if (targetX > 180.0f) {
                    targetX -= 360.0f;
                } else if (targetX < -180.0f) {
                    targetX += 360.0f;
                }
                parent.updateWorldTransform(px, py, y + targetX * alpha, sx, parent.ascaleY, 0.0f, 0.0f);
                y = child.arotation;
                targetY = ((targetY + csx) * MathUtils.radiansToDegrees - child.ashearX) * s2 + os2 - y;
                if (targetY > 180.0f) {
                    targetY -= 360.0f;
                } else if (targetY < -180.0f) {
                    targetY += 360.0f;
                }
                child.updateWorldTransform(cx, cy, y + targetY * alpha, child.ascaleX, child.ascaleY, child.ashearX, child.ashearY);
                break;
            default:
                if (boneList.size >= 3) {
                    FabrikIkSolver.solve(
                            boneList,
                            parent.worldX,
                            parent.worldY,
                            this.bendDirection,
                            this.compress,
                            this.stretch,
                            this.ikConstraintData.isUniform,
                            this.mix,
                            this.ikConstraintData.squashStretch,
                            this.ikConstraintData.minJointAngleDeg,
                            this.ikConstraintData.maxJointAngleDeg);
                }
                break;
        }
    }

    public final void setTarget(Bone bone) {
        if (bone == null) {
            throw new IllegalArgumentException("target cannot be null.");
        }
        this.target = bone;
    }

    public String toString() {
        return this.ikConstraintData.name;
    }

    private static void apply(Bone bone, float x, float y, boolean isCompress, boolean isStretch, boolean isUniform, float alpha) {
        if (bone == null) {
            throw new IllegalArgumentException("bone cannot be null.");
        }
        if (!bone.appliedValid) {
            bone.updateAppliedTransform();
        }
        Bone parent = bone.parent;
        float scaleY = 1.0f / (parent.a * parent.d - parent.b * parent.c);
        float tx = ((x -= parent.worldX) * parent.d - (y -= parent.worldY) * parent.b) * scaleY - bone.ax;
        x = (y * parent.a - x * parent.c) * scaleY - bone.ay;
        y = RigMath.atan2(x, tx) * MathUtils.radiansToDegrees - bone.ashearX - bone.arotation;
        if (bone.ascaleX < 0.0f) {
            y += 180.0f;
        }
        if (y > 180.0f) {
            y -= 360.0f;
        } else if (y < -180.0f) {
            y += 360.0f;
        }
        float scaleX = bone.ascaleX;
        scaleY = bone.ascaleY;
        if (isCompress || isStretch) {
            float boneLength = bone.boneData.length * scaleX;
            float dy = x;
            x = (float)Math.sqrt(tx * tx + dy * dy);
            if (isCompress && x < boneLength || isStretch && x > boneLength && boneLength > 1.0E-4f) {
                x = (x / boneLength - 1.0f) * alpha + 1.0f;
                scaleX *= x;
                if (isUniform) {
                    scaleY *= x;
                }
            }
        }
        bone.updateWorldTransform(bone.ax, bone.ay, bone.arotation + y * alpha, scaleX, scaleY, bone.ashearX, bone.ashearY);
    }
}

