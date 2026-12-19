package com.ownProject.rigflow.editor.runtime.constraint;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.runtime.Bone;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.Skin;
import com.ownProject.rigflow.editor.runtime.Slot;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.runtime.attachment.PathAttachment;

public class PathConstraint extends ConstraintSolver {
    public final PathConstraintData pathConstraintData;
    public final Array<Bone> bones;
    public Slot slot;
    public float position;
    public float spacing;
    public float rotateMix;
    public float translateMix;
    public boolean active;
    private final FloatArray spaces = new FloatArray();
    private final FloatArray positions = new FloatArray();
    private final FloatArray world = new FloatArray();
    private final FloatArray curves = new FloatArray();
    private final FloatArray lengths = new FloatArray();
    private final float[] segments = new float[10];

    public PathConstraint(PathConstraintData data, Skeleton skeleton) {
        if (data == null) {
            throw new IllegalArgumentException("data cannot be null.");
        }
        if (skeleton == null) {
            throw new IllegalArgumentException("skeleton cannot be null.");
        }
        this.pathConstraintData = data;
        this.bones = new Array<>(data.bones.size);
        for (BoneData boneData : data.bones) {
            this.bones.add(skeleton.findBone(boneData.name));
        }
        this.slot = skeleton.findSlot(data.target.name);
        this.resetToSetupPose();
    }

    @Override
    public final ConstraintData getData() {
        return this.pathConstraintData;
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
        return this.slot.bone.active;
    }

    @Override
    public final void resetToSetupPose() {
        this.position = this.pathConstraintData.position;
        this.spacing = this.pathConstraintData.spacing;
        this.rotateMix = this.pathConstraintData.rotateMix;
        this.translateMix = this.pathConstraintData.translateMix;
    }

    @Override
    public final void registerDependencies(Skeleton skeleton, ConstraintPipeline pipeline) {
        int slotIndex = this.slot.slotData.index;
        Bone slotBone = this.slot.bone;
        Skin activeSkin = skeleton.getActiveSkin();
        if (activeSkin != null) {
            pipeline.sortSkinPathAttachments(activeSkin, slotIndex, slotBone);
        }
        Skin defaultSkin = skeleton.getDefaultSkin();
        if (defaultSkin != null && defaultSkin != activeSkin) {
            pipeline.sortSkinPathAttachments(defaultSkin, slotIndex, slotBone);
        }
        if (this.slot.attachment instanceof PathAttachment) {
            pipeline.sortPathAttachment(this.slot.attachment, slotBone);
        }
        int count = this.bones.size;
        for (int i = 0; i < count; ++i) {
            pipeline.sortBone(this.bones.get(i));
        }
        pipeline.enqueueSolver(this);
        for (int i = 0; i < count; ++i) {
            pipeline.resetBoneChildren(this.bones.get(i).children);
        }
        for (int i = 0; i < count; ++i) {
            this.bones.get(i).sorted = true;
        }
    }

    @Override
    public void updateConstraint() {
        Attachment attachment = this.slot.attachment;
        if (!(attachment instanceof PathAttachment)) {
            return;
        }
        float mixRotate = this.rotateMix;
        float mixTranslate = this.translateMix;
        boolean translate = mixTranslate > 0.0f;
        boolean rotate = mixRotate > 0.0f;
        if (!translate && !rotate) {
            return;
        }
        PathConstraintData data = this.pathConstraintData;
        boolean percentSpacing = data.spacingMode == SpacingMode.percent;
        RotateMode rotateMode = data.rotateMode;
        boolean tangents = rotateMode == RotateMode.tangent;
        boolean scale = rotateMode == RotateMode.chainScale;
        int boneCount = this.bones.size;
        int spacesCount = tangents ? boneCount : boneCount + 1;
        Object[] boneItems = this.bones.items;
        float[] spaceValues = this.spaces.setSize(spacesCount);
        float[] lengthValues = null;
        float spacingValue = this.spacing;
        int lengthSpacing;
        if (scale || !percentSpacing) {
            if (scale) {
                lengthValues = this.lengths.setSize(boneCount);
            }
            lengthSpacing = data.spacingMode == SpacingMode.length ? 1 : 0;
            int spaceIndex = 0;
            int lastSpace = spacesCount - 1;
            while (spaceIndex < lastSpace) {
                Bone chainBone = (Bone)boneItems[spaceIndex];
                float setupLength = chainBone.boneData.length;
                if (setupLength < 1.0E-5f) {
                    if (scale) {
                        lengthValues[spaceIndex] = 0.0f;
                    }
                    spaceValues[++spaceIndex] = 0.0f;
                    continue;
                }
                float length;
                float y;
                float x;
                if (percentSpacing) {
                    if (scale) {
                        x = setupLength * chainBone.a;
                        y = setupLength * chainBone.c;
                        float scaledX = x;
                        float scaledY = y;
                        lengthValues[spaceIndex] = length = (float)Math.sqrt(scaledX * scaledX + scaledY * scaledY);
                    }
                    spaceValues[++spaceIndex] = spacingValue;
                    continue;
                }
                x = setupLength * chainBone.a;
                y = setupLength * chainBone.c;
                float lengthX = x;
                float lengthY = y;
                length = (float)Math.sqrt(lengthX * lengthX + lengthY * lengthY);
                if (scale) {
                    lengthValues[spaceIndex] = length;
                }
                spaceValues[++spaceIndex] = (lengthSpacing != 0 ? setupLength + spacingValue : spacingValue) * length / setupLength;
            }
        } else {
            for (lengthSpacing = 1; lengthSpacing < spacesCount; ++lengthSpacing) {
                spaceValues[lengthSpacing] = spacingValue;
            }
        }
        float[] positionValues = this.computeWorldPositions((PathAttachment)attachment, spacesCount, tangents, data.positionMode == PositionMode.percent, percentSpacing);
        float boneX = positionValues[0];
        float boneY = positionValues[1];
        float offsetRotation = data.offsetRotation;
        boolean tip;
        if (offsetRotation == 0.0f) {
            tip = rotateMode == RotateMode.chain;
        } else {
            tip = false;
            Bone slotBone = this.slot.bone;
            offsetRotation *= slotBone.a * slotBone.d - slotBone.b * slotBone.c > 0.0f ? (float)Math.PI / 180 : (float)(-Math.PI) / 180;
        }
        int boneIndex = 0;
        int positionIndex = 3;
        while (boneIndex < boneCount) {
            Bone bone = (Bone)boneItems[boneIndex];
            bone.worldX += (boneX - bone.worldX) * mixTranslate;
            bone.worldY += (boneY - bone.worldY) * mixTranslate;
            float positionX = positionValues[positionIndex];
            float positionY = positionValues[positionIndex + 1];
            float dx = positionX - boneX;
            float dy = positionY - boneY;
            if (scale) {
                float boneLength = lengthValues[boneIndex];
                if (boneLength >= 1.0E-5f) {
                    spacingValue = ((float)Math.sqrt(dx * dx + dy * dy) / boneLength - 1.0f) * mixRotate + 1.0f;
                    bone.a *= spacingValue;
                    bone.c *= spacingValue;
                }
            }
            boneX = positionX;
            boneY = positionY;
            if (rotate) {
                float a = bone.a;
                spacingValue = bone.b;
                positionX = bone.c;
                positionY = bone.d;
                float rotation = tangents ? positionValues[positionIndex - 1] : (spaceValues[boneIndex + 1] < 1.0E-5f ? positionValues[positionIndex + 2] : (float)Math.atan2(dy, dx));
                rotation -= (float)Math.atan2(positionX, a);
                float cos;
                float sin;
                if (tip) {
                    cos = (float)Math.cos(rotation);
                    sin = (float)Math.sin(rotation);
                    float tipLength = bone.boneData.length;
                    boneX += (tipLength * (cos * a - sin * positionX) - dx) * mixRotate;
                    boneY += (tipLength * (sin * a + cos * positionX) - dy) * mixRotate;
                } else {
                    rotation += offsetRotation;
                }
                if (rotation > (float)Math.PI) {
                    rotation -= (float)Math.PI * 2;
                } else if (rotation < (float)(-Math.PI)) {
                    rotation += (float)Math.PI * 2;
                }
                cos = (float)Math.cos(rotation *= mixRotate);
                sin = (float)Math.sin(rotation);
                bone.a = cos * a - sin * positionX;
                bone.b = cos * spacingValue - sin * positionY;
                bone.c = sin * a + cos * positionX;
                bone.d = sin * spacingValue + cos * positionY;
            }
            bone.appliedValid = false;
            ++boneIndex;
            positionIndex += 3;
        }
    }

    public float[] computeWorldPositions(PathAttachment path, int spacesCount, boolean tangents, boolean percentPosition, boolean percentSpacing) {
        Slot target = this.slot;
        float pathPosition = this.position;
        float[] spaceValues = this.spaces.items;
        float[] out = this.positions.setSize(spacesCount * 3 + 2);
        boolean closed = path.closed;
        int verticesLength = path.worldVerticesLength;
        int curveCount = verticesLength / 6;
        int prevCurve = -1;
        if (!path.constantSpeed) {
            float[] pathLengths = path.lengths;
            float pathLength = pathLengths[curveCount -= closed ? 1 : 2];
            if (percentPosition) {
                pathPosition *= pathLength;
            }
            if (percentSpacing) {
                for (int i = 1; i < spacesCount; ++i) {
                    spaceValues[i] = spaceValues[i] * pathLength;
                }
            }
            float[] curveVertices = this.world.setSize(8);
            int spaceIndex = 0;
            int outOffset = 0;
            int currentCurve = 0;
            for (; spaceIndex < spacesCount; ++spaceIndex, outOffset += 3) {
                float spaceLength = spaceValues[spaceIndex];
                float curvePos = pathPosition += spaceLength;
                if (closed) {
                    if ((curvePos %= pathLength) < 0.0f) {
                        curvePos += pathLength;
                    }
                    currentCurve = 0;
                } else if (curvePos < 0.0f) {
                    if (prevCurve != -2) {
                        prevCurve = -2;
                        path.computeWorldVertices(target, 2, 4, curveVertices, 0, 2);
                    }
                    this.addBeforePosition(curvePos, curveVertices, 0, out, outOffset);
                    continue;
                } else if (curvePos > pathLength) {
                    if (prevCurve != -3) {
                        prevCurve = -3;
                        path.computeWorldVertices(target, verticesLength - 6, 4, curveVertices, 0, 2);
                    }
                    this.addAfterPosition(curvePos - pathLength, curveVertices, 0, out, outOffset);
                    continue;
                }
                for (;; ++currentCurve) {
                    float curveEnd = pathLengths[currentCurve];
                    if (!(curvePos > curveEnd)) {
                        if (currentCurve == 0) {
                            curvePos /= curveEnd;
                            break;
                        }
                        float prevLength = pathLengths[currentCurve - 1];
                        curvePos = (curvePos - prevLength) / (curveEnd - prevLength);
                        break;
                    }
                }
                if (currentCurve != prevCurve) {
                    prevCurve = currentCurve;
                    if (closed && currentCurve == curveCount) {
                        path.computeWorldVertices(target, verticesLength - 4, 4, curveVertices, 0, 2);
                        path.computeWorldVertices(target, 0, 4, curveVertices, 4, 2);
                    } else {
                        path.computeWorldVertices(target, currentCurve * 6 + 2, 8, curveVertices, 0, 2);
                    }
                }
                this.addCurvePosition(curvePos, curveVertices[0], curveVertices[1], curveVertices[2], curveVertices[3], curveVertices[4], curveVertices[5], curveVertices[6], curveVertices[7], out, outOffset, tangents || spaceIndex > 0 && spaceLength < 1.0E-5f);
            }
            return out;
        }
        float[] worldVertices;
        if (closed) {
            verticesLength += 2;
            worldVertices = this.world.setSize(verticesLength);
            path.computeWorldVertices(target, 2, verticesLength - 4, worldVertices, 0, 2);
            path.computeWorldVertices(target, 0, 2, worldVertices, verticesLength - 4, 2);
            worldVertices[verticesLength - 2] = worldVertices[0];
            worldVertices[verticesLength - 1] = worldVertices[1];
        } else {
            --curveCount;
            verticesLength -= 4;
            worldVertices = this.world.setSize(verticesLength);
            path.computeWorldVertices(target, 2, verticesLength, worldVertices, 0, 2);
        }
        float[] curveLengths = this.curves.setSize(curveCount);
        float curvesLength = 0.0f;
        float x1 = worldVertices[0];
        float y1 = worldVertices[1];
        float cx1 = 0.0f;
        float cy1 = 0.0f;
        float cx2 = 0.0f;
        float cy2 = 0.0f;
        float x2 = 0.0f;
        float y2 = 0.0f;
        int curveIndex = 0;
        int worldIndex = 2;
        float ddfy;
        float dfy;
        float dddfx;
        float dddfy;
        float ddfx;
        while (curveIndex < curveCount) {
            cx1 = worldVertices[worldIndex];
            cy1 = worldVertices[worldIndex + 1];
            cx2 = worldVertices[worldIndex + 2];
            cy2 = worldVertices[worldIndex + 3];
            x2 = worldVertices[worldIndex + 4];
            y2 = worldVertices[worldIndex + 5];
            float dfx = (x1 - cx1 * 2.0f + cx2) * 0.1875f;
            dfy = (y1 - cy1 * 2.0f + cy2) * 0.1875f;
            dddfx = ((cx1 - cx2) * 3.0f - x1 + x2) * 0.09375f;
            dddfy = ((cy1 - cy2) * 3.0f - y1 + y2) * 0.09375f;
            ddfx = dfx * 2.0f + dddfx;
            ddfy = dfy * 2.0f + dddfy;
            dfx = (cx1 - x1) * 0.75f + dfx + dddfx * 0.16666667f;
            dfy = (cy1 - y1) * 0.75f + dfy + dddfy * 0.16666667f;
            curvesLength += (float)Math.sqrt(dfx * dfx + dfy * dfy);
            dfx += ddfx;
            dfy += ddfy;
            ddfx += dddfx;
            ddfy += dddfy;
            curvesLength += (float)Math.sqrt(dfx * dfx + dfy * dfy);
            dfx += ddfx;
            dfy += ddfy;
            curvesLength += (float)Math.sqrt(dfx * dfx + dfy * dfy);
            dfx += ddfx + dddfx;
            dfy += ddfy + dddfy;
            curvesLength += (float)Math.sqrt(dfx * dfx + dfy * dfy);
            curveLengths[curveIndex] = curvesLength;
            x1 = x2;
            y1 = y2;
            ++curveIndex;
            worldIndex += 6;
        }
        if (percentPosition) {
            pathPosition *= curvesLength;
        } else {
            pathPosition *= curvesLength / path.lengths[curveCount - 1];
        }
        if (percentSpacing) {
            for (curveIndex = 1; curveIndex < spacesCount; ++curveIndex) {
                spaceValues[curveIndex] = spaceValues[curveIndex] * curvesLength;
            }
        }
        float[] segmentLengths = this.segments;
        float curveLength = 0.0f;
        int spacingIndex = 0;
        int outIndex = 0;
        int curve = 0;
        curveCount = 0;
        for (; spacingIndex < spacesCount; ++spacingIndex, outIndex += 3) {
            float space = spaceValues[spacingIndex];
            float p = pathPosition += space;
            if (closed) {
                if ((p %= curvesLength) < 0.0f) {
                    p += curvesLength;
                }
                curve = 0;
            } else if (p < 0.0f) {
                this.addBeforePosition(p, worldVertices, 0, out, outIndex);
                continue;
            } else if (p > curvesLength) {
                this.addAfterPosition(p - curvesLength, worldVertices, verticesLength - 4, out, outIndex);
                continue;
            }
            float segmentEnd;
            for (;; ++curve) {
                segmentEnd = curveLengths[curve];
                if (!(p > segmentEnd)) {
                    if (curve == 0) {
                        p /= segmentEnd;
                        break;
                    }
                    float prevCurveLength = curveLengths[curve - 1];
                    p = (p - prevCurveLength) / (segmentEnd - prevCurveLength);
                    break;
                }
            }
            if (curve != prevCurve) {
                prevCurve = curve;
                int worldOffset = curve * 6;
                x1 = worldVertices[worldOffset];
                y1 = worldVertices[worldOffset + 1];
                cx1 = worldVertices[worldOffset + 2];
                cy1 = worldVertices[worldOffset + 3];
                cx2 = worldVertices[worldOffset + 4];
                cy2 = worldVertices[worldOffset + 5];
                x2 = worldVertices[worldOffset + 6];
                y2 = worldVertices[worldOffset + 7];
                float segmentDfx = (x1 - cx1 * 2.0f + cx2) * 0.03f;
                dfy = (y1 - cy1 * 2.0f + cy2) * 0.03f;
                dddfx = ((cx1 - cx2) * 3.0f - x1 + x2) * 0.006f;
                dddfy = ((cy1 - cy2) * 3.0f - y1 + y2) * 0.006f;
                ddfx = segmentDfx * 2.0f + dddfx;
                ddfy = dfy * 2.0f + dddfy;
                segmentDfx = (cx1 - x1) * 0.3f + segmentDfx + dddfx * 0.16666667f;
                dfy = (cy1 - y1) * 0.3f + dfy + dddfy * 0.16666667f;
                curveLength = (float)Math.sqrt(segmentDfx * segmentDfx + dfy * dfy);
                segmentLengths[0] = curveLength;
                for (worldOffset = 1; worldOffset < 8; ++worldOffset) {
                    segmentDfx += ddfx;
                    dfy += ddfy;
                    ddfx += dddfx;
                    ddfy += dddfy;
                    curveLength += (float)Math.sqrt(segmentDfx * segmentDfx + dfy * dfy);
                    segmentLengths[worldOffset] = curveLength;
                }
                segmentDfx += ddfx;
                dfy += ddfy;
                curveLength += (float)Math.sqrt(segmentDfx * segmentDfx + dfy * dfy);
                segmentLengths[8] = curveLength;
                segmentDfx += ddfx + dddfx;
                dfy += ddfy + dddfy;
                curveLength += (float)Math.sqrt(segmentDfx * segmentDfx + dfy * dfy);
                segmentLengths[9] = curveLength;
                curveCount = 0;
            }
            p *= curveLength;
            for (;; ++curveCount) {
                segmentEnd = segmentLengths[curveCount];
                if (!(p > segmentEnd)) {
                    if (curveCount == 0) {
                        p /= segmentEnd;
                        break;
                    }
                    float prevSegment = segmentLengths[curveCount - 1];
                    p = curveCount + (p - prevSegment) / (segmentEnd - prevSegment);
                    break;
                }
            }
            this.addCurvePosition(p * 0.1f, x1, y1, cx1, cy1, cx2, cy2, x2, y2, out, outIndex, tangents || spacingIndex > 0 && space < 1.0E-5f);
        }
        return out;
    }

    private void addBeforePosition(float distance, float[] points, int pointOffset, float[] out, int outOffset) {
        float x1 = points[pointOffset];
        float y1 = points[pointOffset + 1];
        float dx = points[pointOffset + 2] - x1;
        float angle = points[pointOffset + 3] - y1;
        angle = (float)Math.atan2(angle, dx);
        out[outOffset] = x1 + distance * (float)Math.cos(angle);
        out[outOffset + 1] = y1 + distance * (float)Math.sin(angle);
        out[outOffset + 2] = angle;
    }

    private void addAfterPosition(float distance, float[] points, int pointOffset, float[] out, int outOffset) {
        float x1 = points[pointOffset + 2];
        float y1 = points[pointOffset + 3];
        float dx = x1 - points[pointOffset];
        float angle = y1 - points[pointOffset + 1];
        angle = (float)Math.atan2(angle, dx);
        out[outOffset] = x1 + distance * (float)Math.cos(angle);
        out[outOffset + 1] = y1 + distance * (float)Math.sin(angle);
        out[outOffset + 2] = angle;
    }

    private void addCurvePosition(float p, float x1, float y1, float cx1, float cy1, float cx2, float cy2, float x2, float y2, float[] out, int outOffset, boolean tangents) {
        if (p < 1.0E-5f || Float.isNaN(p)) {
            out[outOffset] = x1;
            out[outOffset + 1] = y1;
            out[outOffset + 2] = (float)Math.atan2(cy1 - y1, cx1 - x1);
            return;
        }
        float tt = p * p;
        float ttt = tt * p;
        float u = 1.0f - p;
        float uu = u * u;
        float uuu = uu * u;
        float ut = u * p;
        float ut3 = ut * 3.0f;
        u *= ut3;
        x2 = x1 * uuu + cx1 * u + cx2 * (ut3 *= p) + x2 * ttt;
        y2 = y1 * uuu + cy1 * u + cy2 * ut3 + y2 * ttt;
        out[outOffset] = x2;
        out[outOffset + 1] = y2;
        if (tangents) {
            out[outOffset + 2] = p < 0.001f ? (float)Math.atan2(cy1 - y1, cx1 - x1) : (float)Math.atan2(y2 - (y1 * uu + cy1 * ut * 2.0f + cy2 * tt), x2 - (x1 * uu + cx1 * ut * 2.0f + cx2 * tt));
        }
    }

    public final void setSlot(Slot target) {
        if (target == null) {
            throw new IllegalArgumentException("target cannot be null.");
        }
        this.slot = target;
    }

    public String toString() {
        return this.pathConstraintData.name;
    }
}

