package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.GraphPreset;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.PerformanceProfiler;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CurveTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DrawOrderTimeline;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
import com.ownProject.rigflow.editor.runtime.animation.IkConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintMixTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintPositionTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintSpacingTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TransformConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;
import com.ownProject.rigflow.editor.utils.SparseFloatArray;

public final class AnimationKey implements EditorNodeItem, PostLoadNormalizable {
    @ModelField(id=3001, group="animate")
    public TimelineGroupModel timelineGroupModel;
    @ModelField(id=3002, group="animate")
    public TimelineModel timeline;
    @ModelField(id=3003, group="animate")
    public float time;
    @ModelField(id=3004, group="animate")
    public CurveType curveType = CurveType.linear;
    @ModelField(id=3005, group="animate")
    public float cx1 = 0.25f;
    @ModelField(id=3006, group="animate")
    public float cy1 = 0.0f;
    @ModelField(id=3007, group="animate")
    public float cx2 = 0.75f;
    @ModelField(id=3008, group="animate")
    public float cy2 = 1.0f;
    // value1..value4 hold the key's values; what they mean depends on the timeline (see the accessors below):
    //   rotate: value1 = angle; translate, scale, shear: value1 = x, value2 = y;
    //   IK: value1 = mix, value2 = bend direction, value3 = stretch (1 or 0), value4 = compress (1 or 0);
    //   transform: value1..value4 = rotate, translate, scale and shear mix; path: value1 = the path value;
    //   two-color: value1 = light color, value2 = dark color (ABGR8888 packed into float bits), value3 = light
    //   alpha (projects from version 14); old color timelines stored r, g, b, a and become two-color on load.
    @ModelField(id=3009, group="animate")
    public float value1;
    @ModelField(id=3010, group="animate")
    public float value2;
    @ModelField(id=3011, group="animate")
    public float value3;
    @ModelField(id=3012, group="animate")
    public float value4;
    @ModelField(id=9001, group="legacy")
    @Deprecated
    public FloatArray legacyDeform;
    @ModelField(id=3013, group="animate")
    public AttachmentModel attachmentModel;
    @ModelField(id=3014, group="animate")
    public EventKey eventKey;
    @ModelField(id=4001, group="collection")
    public Array<SkeletonSlotLookup> drawOrderOffsets;
    @ModelField(id=3015, group="animate")
    public SparseFloatArray deformOffsets;
    @ModelField(id=3016, group="animate")
    public float softness;
    @ModelField(id=9002, group="legacy")
    @Deprecated
    public boolean legacyFlag;
    @ModelField(id=9003, group="legacy")
    @Deprecated
    public int legacyId;
    public final Color color = new Color();
    public final Color darkColor = new Color(0.0f, 0.0f, 0.0f, 1.0f);
    public Array<AnimationKey> childKeys;
    public float canvasX;
    public float canvasY;
    public AnimationKey animationKey;
    public AnimationKey animationSummaryKey;
    public int visibleChildType;
    public boolean allChildrenSelected;
    private FloatArray cachedDeformVertices;

    public AnimationKey() {
    }

    public AnimationKey(TimelineGroupModel group) {
        this.timeline = null;
        this.timelineGroupModel = group;
        this.childKeys = new Array<>(false, 8);
    }

    public AnimationKey(TimelineModel timelineModel) {
        this.timeline = timelineModel;
        this.timelineGroupModel = timelineModel.timelineGroup;
        if (!EditorGlobals.editor.headlessFlag) {
            Array<GraphPreset> graphPresets = EditorGlobals.prefs.graphPresets;
            int presetCount = graphPresets.size;
            for (int j = 0; j < presetCount; ++j) {
                GraphPreset preset = graphPresets.get(j);
                if (preset.name.equals("Default")) {
                    this.curveType = preset.type;
                    if (this.curveType != CurveType.curve) break;
                    this.setCurve(preset.curve);
                    break;
                }
            }
        }
    }

    public AnimationKey(AnimationKey source, TimelineGroupModel group, TimelineModel timelineModel) {
        this.timelineGroupModel = group;
        this.timeline = timelineModel;
        this.time = source.time;
        this.curveType = source.curveType;
        this.cx1 = source.cx1;
        this.cy1 = source.cy1;
        this.cx2 = source.cx2;
        this.cy2 = source.cy2;
        this.value1 = source.value1;
        this.value2 = source.value2;
        this.value3 = source.value3;
        this.value4 = source.value4;
        this.softness = source.softness;
        if (source.attachmentModel != null) {
            SlotModel slotModel = group.animation.skeleton.findSlot(source.attachmentModel.slot.name);
            if (slotModel == null) {
                throw new RuntimeException("Key slot not found: " + source.attachmentModel.slot.name);
            }
            this.attachmentModel = group.animation.skeleton.findAttachmentModel(slotModel, source.attachmentModel.name);
            if (this.attachmentModel == null) {
                throw new RuntimeException("Key attachment not found: " + source.attachmentModel.name + ", slot: " + slotModel);
            }
        }
        this.eventKey = source.eventKey != null ? new EventKey(source.eventKey, group) : null;
        if (source.drawOrderOffsets != null) {
            this.drawOrderOffsets = new Array<>(source.drawOrderOffsets.size);
            for (SkeletonSlotLookup skeletonSlotLookup : source.drawOrderOffsets) {
                this.drawOrderOffsets.add(new SkeletonSlotLookup(skeletonSlotLookup, group));
            }
        }
        if (source.deformOffsets != null) {
            this.deformOffsets = new SparseFloatArray(source.deformOffsets);
        }
        this.color.set(source.color);
        this.darkColor.set(source.darkColor);
        if (source.childKeys != null) {
            this.childKeys = new Array<>(source.childKeys);
        }
    }

    @Override
    public void normalizeLoaded() {
        if (this.legacyDeform != null) {
            this.deformOffsets = new SparseFloatArray();
            this.deformOffsets.setValues(this.legacyDeform);
            this.legacyDeform = null;
        }
        this.snapTime();
        if (this.timeline.timelineClass == TwoColorTimeline.class) {
            Color.abgr8888ToColor(this.color, this.value1);
            Color.abgr8888ToColor(this.darkColor, this.value2);
            if (ProjectIO.loadVersion() < 14) {
                if ((int)(255.0f * this.color.a) == 254) {
                    this.color.a = 1.0f;
                }
            } else {
                this.color.a = this.value3;
            }
        }
    }

    public void copyFrom(AnimationKey other) {
        this.timelineGroupModel = other.timelineGroupModel;
        this.timeline = other.timeline;
        this.time = other.time;
        this.value1 = other.value1;
        this.value2 = other.value2;
        this.value3 = other.value3;
        this.value4 = other.value4;
        this.softness = other.softness;
        this.cx1 = other.cx1;
        this.cy1 = other.cy1;
        this.cx2 = other.cx2;
        this.cy2 = other.cy2;
        this.attachmentModel = other.attachmentModel;
        this.curveType = other.curveType;
        if (this.childKeys != null) {
            this.childKeys.clear();
        }
        if (other.childKeys != null) {
            if (this.childKeys == null) {
                this.childKeys = new Array<>(other.childKeys);
            } else {
                this.childKeys.addAll(other.childKeys);
            }
        }
        this.animationKey = other.animationKey;
        this.animationSummaryKey = other.animationSummaryKey;
        this.eventKey = other.eventKey;
        this.drawOrderOffsets = other.drawOrderOffsets;
        this.deformOffsets = other.deformOffsets;
        this.color.set(other.color);
        this.darkColor.set(other.darkColor);
    }

    public FloatArray getDeformVertices() {
        if (this.deformOffsets.dirty || this.cachedDeformVertices == null) {
            this.deformOffsets.dirty = false;
            if (this.cachedDeformVertices == null) {
                this.cachedDeformVertices = this.deformOffsets.toFloatArray();
            } else {
                this.deformOffsets.copyTo(this.cachedDeformVertices, true);
                this.cachedDeformVertices.shrink();
            }
        }
        return this.cachedDeformVertices;
    }

    public void invalidateDeformCache() {
        this.cachedDeformVertices = null;
    }

    public boolean isSummaryKey() {
        return this.timeline == null;
    }

    public void snapTime() {
        if (this.time != 0.0f && Math.abs(this.time - Math.round(this.time)) < 0.01f) {
            this.time = Math.round(this.time);
        }
        if (Float.isInfinite(this.time) || Float.isNaN(this.time)) {
            this.time = 0.0f;
        }
    }

    public void applyCurve(CurveTimeline curveTimeline, int frameIndex) {
        if (this.curveType == CurveType.stepped || ModelUiBridge.isSteppedPlaybackEnabled()) {
            curveTimeline.setStepped(frameIndex);
        } else if (this.curveType == CurveType.curve) {
            curveTimeline.setCurve(frameIndex, this.cx1, this.cy1, this.cx2, this.cy2);
        } else if (this.curveType == CurveType.linear) {
            curveTimeline.setLinear(frameIndex);
        }
    }

    public void setAngle(float value) {
        this.value1 = value;
    }

    public float getAngle() {
        return this.value1;
    }

    public void setValueX(float value) {
        this.value1 = value;
    }

    public float getValueX() {
        return this.value1;
    }

    public void setValueY(float value) {
        this.value2 = value;
    }

    public float getValueY() {
        return this.value2;
    }

    public void setMix(float value) {
        this.value1 = value;
    }

    public float getMix() {
        return this.value1;
    }

    public void setBendDirection(int bendDirection) {
        this.value2 = bendDirection;
    }

    public int getBendDirection() {
        return (int)this.value2;
    }

    public void setStretch(boolean stretch) {
        this.value3 = stretch ? 1.0f : 0.0f;
    }

    public boolean isStretch() {
        return this.value3 == 1.0f;
    }

    public void setCompress(boolean compress) {
        this.value4 = compress ? 1.0f : 0.0f;
    }

    public boolean isCompress() {
        return this.value4 == 1.0f;
    }

    public void setSoftness(float value) {
        this.softness = value;
    }

    public float getSoftness() {
        return this.softness;
    }

    public void setRotateMix(float value) {
        this.value1 = value;
    }

    public float getRotateMix() {
        return this.value1;
    }

    public void setTranslateMix(float value) {
        this.value2 = value;
    }

    public float getTranslateMix() {
        return this.value2;
    }

    public void setScaleMix(float value) {
        this.value3 = value;
    }

    public float getScaleMix() {
        return this.value3;
    }

    public void setShearMix(float value) {
        this.value4 = value;
    }

    public float getShearMix() {
        return this.value4;
    }

    public void setPathValue(float value) {
        this.value1 = value;
    }

    public float getPathValue() {
        return this.value1;
    }

    public String toString() {
        return Float.toString(this.time) + "#" + super.hashCode();
    }

    public static AnimationKey createInterpolatedKey(AnimationKey firstKey, AnimationKey secondKey, float firstTime, float time, float secondTime) {
        TimelineModel keyTimeline = firstKey.timeline;
        TimelineGroupModel group = firstKey.timelineGroupModel;
        AnimationModel animation = group.animation;
        SkeletonModel skeletonModel = animation.skeleton;
        float savedFirstTime = firstKey.time;
        firstKey.time = firstTime;
        float savedSecondTime = secondKey.time;
        secondKey.time = secondTime;
        Array<AnimationKey> tempKeys = new Array<>();
        tempKeys.add(firstKey);
        tempKeys.add(secondKey);
        Array<AnimationKey> savedKeys = keyTimeline.keys;
        keyTimeline.keys = tempKeys;
        Array<TimelineGroupModel> tempGroups = new Array<>();
        tempGroups.add(keyTimeline.timelineGroup);
        skeletonModel.savedTimelineGroups = animation.timelineGroups;
        animation.timelineGroups = tempGroups;
        animation.applyFrameRange(-1.0f, time, false, false);
        AnimationKey result = new AnimationKey(firstKey, group, keyTimeline);
        result.time = time;
        if (keyTimeline.timelineClass == TwoColorTimeline.class) {
            EditorSlot editorSlot = keyTimeline.slot.runtimeSlot;
            result.color.set(editorSlot.color);
            Color targetDarkColor = result.darkColor;
            Color darkColor = keyTimeline.slot.hasDarkColor ? editorSlot.darkColor : Color.BLACK;
            targetDarkColor.set(darkColor);
        } else if (keyTimeline.timelineClass == ScaleTimeline.class) {
            EditorBone editorBone = group.bone.runtimeBone;
            result.setValueX(editorBone.scaleX / group.bone.setupScaleX);
            result.setValueY(editorBone.scaleY / group.bone.setupScaleY);
        } else if (keyTimeline.timelineClass == RotateTimeline.class) {
            EditorBone rotateBone = group.bone.runtimeBone;
            result.setAngle(EditorGlobals.normalizeAngle(rotateBone.rotation - group.bone.setupRotation));
        } else if (keyTimeline.timelineClass == ShearTimeline.class) {
            EditorBone shearBone = group.bone.runtimeBone;
            result.setValueX(shearBone.shearX - group.bone.setupShearX);
            result.setValueY(shearBone.shearY - group.bone.setupShearY);
        } else if (keyTimeline.timelineClass == TranslateTimeline.class) {
            EditorBone translateBone = group.bone.runtimeBone;
            result.setValueX(translateBone.x - group.bone.setupX);
            result.setValueY(translateBone.y - group.bone.setupY);
        } else if (keyTimeline.timelineClass == DeformTimeline.class) {
            EditorSlot deformSlot = keyTimeline.slot.runtimeSlot;
            result.deformOffsets = new SparseFloatArray(deformSlot.deform);
        } else if (keyTimeline.timelineClass == IkConstraintTimeline.class) {
            result.setMix(keyTimeline.ikConstraint.animateMix);
            result.setSoftness(keyTimeline.ikConstraint.animateSoftness);
            result.setBendDirection(keyTimeline.ikConstraint.animateBendDirection);
            result.setStretch(keyTimeline.ikConstraint.animateStretch);
            result.setCompress(keyTimeline.ikConstraint.animateCompress);
        } else if (keyTimeline.timelineClass == TransformConstraintTimeline.class) {
            result.setRotateMix(keyTimeline.transformConstraint.animateRotateMix);
            result.setTranslateMix(keyTimeline.transformConstraint.animateTranslateMix);
            result.setScaleMix(keyTimeline.transformConstraint.animateScaleMix);
            result.setShearMix(keyTimeline.transformConstraint.animateShearMix);
        } else if (keyTimeline.timelineClass == PathConstraintPositionTimeline.class) {
            result.setPathValue(keyTimeline.pathConstraint.animatePosition);
        } else if (keyTimeline.timelineClass == PathConstraintSpacingTimeline.class) {
            result.setPathValue(keyTimeline.pathConstraint.animateSpacing);
        } else if (keyTimeline.timelineClass == PathConstraintMixTimeline.class) {
            result.setRotateMix(keyTimeline.pathConstraint.animateRotateMix);
            result.setTranslateMix(keyTimeline.pathConstraint.animateTranslateMix);
        } else {
            throw new RuntimeException("Unable to offset timeline type: " + keyTimeline.timelineClass);
        }
        AnimationKeyStateManager.splitNeighborCurve(keyTimeline, result);
        firstKey.time = savedFirstTime;
        secondKey.time = savedSecondTime;
        keyTimeline.keys = savedKeys;
        animation.timelineGroups = skeletonModel.savedTimelineGroups;
        skeletonModel.savedTimelineGroups = null;
        animation.rebuildAnimation();
        return result;
    }

    public void copyCurve(AnimationKey other) {
        this.curveType = other.curveType;
        this.cx1 = other.cx1;
        this.cy1 = other.cy1;
        this.cx2 = other.cx2;
        this.cy2 = other.cy2;
    }

    public void setCurve(float[] curve) {
        this.cx1 = curve[0];
        this.cy1 = curve[1];
        this.cx2 = curve[2];
        this.cy2 = curve[3];
    }

    public void getCurve(float[] curve) {
        curve[0] = this.cx1;
        curve[1] = this.cy1;
        curve[2] = this.cx2;
        curve[3] = this.cy2;
    }

    @Override
    public SkeletonModel getActiveSkeleton() {
        return this.timeline.timelineGroup.animation.skeleton;
    }

    public boolean hasSameValue(AnimationKey other) {
        SlotModel slot = this.timeline.slot;
        if (this.timeline.timelineClass == RotateTimeline.class) {
            return PerformanceProfiler.isNearlyEqual(EditorGlobals.normalizeAngle(this.getAngle()), EditorGlobals.normalizeAngle(other.getAngle()));
        }
        if (this.timeline.timelineClass == TranslateTimeline.class) {
            return PerformanceProfiler.isNearlyEqual(this.getValueX(), other.getValueX()) && PerformanceProfiler.isNearlyEqual(this.getValueY(), other.getValueY());
        }
        if (this.timeline.timelineClass == ScaleTimeline.class) {
            return PerformanceProfiler.isNearlyEqual(this.getValueX(), other.getValueX()) && PerformanceProfiler.isNearlyEqual(this.getValueY(), other.getValueY());
        }
        if (this.timeline.timelineClass == ShearTimeline.class) {
            return PerformanceProfiler.isNearlyEqual(this.getValueX(), other.getValueX()) && PerformanceProfiler.isNearlyEqual(this.getValueY(), other.getValueY());
        }
        if (this.timeline.timelineClass == AttachmentTimeline.class) {
            return this.attachmentModel == other.attachmentModel;
        }
        if (this.timeline.timelineClass == DeformTimeline.class) {
            return this.deformOffsets.nearlyEquals(other.deformOffsets);
        }
        if (this.timeline.timelineClass == EventTimeline.class) {
            boolean matches = this.eventKey.intValue == other.eventKey.intValue && PerformanceProfiler.isNearlyEqual(this.eventKey.floatValue, other.eventKey.floatValue) && this.eventKey.stringValue.equals(other.eventKey.stringValue);
            if (!this.eventKey.eventModel.hasAudioPath()) {
                return matches;
            }
            return matches && PerformanceProfiler.isNearlyEqual(this.eventKey.volume, other.eventKey.volume) && PerformanceProfiler.isNearlyEqual(this.eventKey.balance, other.eventKey.balance);
        }
        if (this.timeline.timelineClass == DrawOrderTimeline.class) {
            return this.drawOrderOffsets.equals(other.drawOrderOffsets);
        }
        if (this.timeline.timelineClass == IkConstraintTimeline.class) {
            return this.getBendDirection() == other.getBendDirection() && PerformanceProfiler.isNearlyEqual(this.getMix(), other.getMix());
        }
        if (this.timeline.timelineClass == TransformConstraintTimeline.class) {
            return PerformanceProfiler.isNearlyEqual(this.getTranslateMix(), other.getTranslateMix()) && PerformanceProfiler.isNearlyEqual(this.getRotateMix(), other.getRotateMix()) && PerformanceProfiler.isNearlyEqual(this.getScaleMix(), other.getScaleMix()) && PerformanceProfiler.isNearlyEqual(this.getShearMix(), other.getShearMix());
        }
        if (this.timeline.timelineClass == PathConstraintPositionTimeline.class) {
            return PerformanceProfiler.isNearlyEqual(this.getPathValue(), other.getPathValue());
        }
        if (this.timeline.timelineClass == PathConstraintSpacingTimeline.class) {
            return PerformanceProfiler.isNearlyEqual(this.getPathValue(), other.getPathValue());
        }
        if (this.timeline.timelineClass == PathConstraintMixTimeline.class) {
            return PerformanceProfiler.isNearlyEqual(this.getTranslateMix(), other.getTranslateMix()) && PerformanceProfiler.isNearlyEqual(this.getRotateMix(), other.getRotateMix());
        }
        if (this.timeline.timelineClass == TwoColorTimeline.class) {
            if (!(PerformanceProfiler.isNearlyEqual(this.color.r, other.color.r) && PerformanceProfiler.isNearlyEqual(this.color.g, other.color.g) && PerformanceProfiler.isNearlyEqual(this.color.b, other.color.b) && PerformanceProfiler.isNearlyEqual(this.color.a, other.color.a))) {
                return false;
            }
            return !slot.hasDarkColor || PerformanceProfiler.isNearlyEqual(this.darkColor.r, other.darkColor.r) && PerformanceProfiler.isNearlyEqual(this.darkColor.g, other.darkColor.g) && PerformanceProfiler.isNearlyEqual(this.darkColor.b, other.darkColor.b);
        }
        throw new RuntimeException();
    }

    public boolean matchesSetupPose() {
        SkeletonModel skeletonModel = this.timelineGroupModel.animation.skeleton;
        SlotModel slot = this.timeline.slot;
        if (this.timeline.timelineClass == RotateTimeline.class) {
            return PerformanceProfiler.isNearlyEqual(this.getAngle(), 0.0f);
        }
        if (this.timeline.timelineClass == TranslateTimeline.class) {
            return PerformanceProfiler.isNearlyEqual(this.getValueX(), 0.0f) && PerformanceProfiler.isNearlyEqual(this.getValueY(), 0.0f);
        }
        if (this.timeline.timelineClass == ScaleTimeline.class) {
            return PerformanceProfiler.isNearlyEqual(this.getValueX(), 1.0f) && PerformanceProfiler.isNearlyEqual(this.getValueY(), 1.0f);
        }
        if (this.timeline.timelineClass == ShearTimeline.class) {
            return PerformanceProfiler.isNearlyEqual(this.getValueX(), 0.0f) && PerformanceProfiler.isNearlyEqual(this.getValueY(), 0.0f);
        }
        if (this.timeline.timelineClass == AttachmentTimeline.class) {
            return this.attachmentModel == slot.activeAttachment;
        }
        if (this.timeline.timelineClass == DeformTimeline.class) {
            int vertexCount = this.deformOffsets.size;
            for (int j = 0; j < vertexCount; ++j) {
                if (PerformanceProfiler.isNearlyEqual(this.deformOffsets.get(j), 0.0f)) continue;
                return false;
            }
            return true;
        }
        if (this.timeline.timelineClass == EventTimeline.class) {
            boolean matches = this.eventKey.intValue == this.eventKey.eventModel.intValue && PerformanceProfiler.isNearlyEqual(this.eventKey.floatValue, this.eventKey.eventModel.floatValue) && this.eventKey.stringValue.equals(this.eventKey.eventModel.stringValue);
            if (!this.eventKey.eventModel.hasAudioPath()) {
                return matches;
            }
            return matches && PerformanceProfiler.isNearlyEqual(this.eventKey.volume, this.eventKey.eventModel.volume) && PerformanceProfiler.isNearlyEqual(this.eventKey.balance, this.eventKey.eventModel.balance);
        }
        if (this.timeline.timelineClass == DrawOrderTimeline.class) {
            Array<SlotModel> slotOrder = SkeletonSlotLookup.applyOffsets(this.drawOrderOffsets, skeletonModel.slots);
            return slotOrder.equals(skeletonModel.slots);
        }
        if (this.timeline.timelineClass == IkConstraintTimeline.class) {
            return this.getBendDirection() == this.timeline.ikConstraint.setupBendDirection && this.isStretch() == this.timeline.ikConstraint.setupStretch && this.isCompress() == this.timeline.ikConstraint.setupCompress && PerformanceProfiler.isNearlyEqual(this.getMix(), this.timeline.ikConstraint.setupMix) && PerformanceProfiler.isNearlyEqual(this.getSoftness(), this.timeline.ikConstraint.setupSoftness);
        }
        if (this.timeline.timelineClass == TransformConstraintTimeline.class) {
            return PerformanceProfiler.isNearlyEqual(this.getTranslateMix(), this.timeline.transformConstraint.setupTranslateMix) && PerformanceProfiler.isNearlyEqual(this.getRotateMix(), this.timeline.transformConstraint.setupRotateMix) && PerformanceProfiler.isNearlyEqual(this.getScaleMix(), this.timeline.transformConstraint.setupScaleMix) && PerformanceProfiler.isNearlyEqual(this.getShearMix(), this.timeline.transformConstraint.setupShearMix);
        }
        if (this.timeline.timelineClass == PathConstraintPositionTimeline.class) {
            return PerformanceProfiler.isNearlyEqual(this.getPathValue(), this.timeline.pathConstraint.setupPosition);
        }
        if (this.timeline.timelineClass == PathConstraintSpacingTimeline.class) {
            return PerformanceProfiler.isNearlyEqual(this.getPathValue(), this.timeline.pathConstraint.setupSpacing);
        }
        if (this.timeline.timelineClass == PathConstraintMixTimeline.class) {
            return PerformanceProfiler.isNearlyEqual(this.getTranslateMix(), this.timeline.pathConstraint.setupTranslateMix) && PerformanceProfiler.isNearlyEqual(this.getRotateMix(), this.timeline.pathConstraint.setupRotateMix);
        }
        if (this.timeline.timelineClass == TwoColorTimeline.class) {
            if (!(PerformanceProfiler.isNearlyEqual(this.color.r, slot.setupColor.r) && PerformanceProfiler.isNearlyEqual(this.color.g, slot.setupColor.g) && PerformanceProfiler.isNearlyEqual(this.color.b, slot.setupColor.b) && PerformanceProfiler.isNearlyEqual(this.color.a, slot.setupColor.a))) {
                return false;
            }
            return !slot.hasDarkColor || PerformanceProfiler.isNearlyEqual(this.darkColor.r, slot.setupDarkColor.r) && PerformanceProfiler.isNearlyEqual(this.darkColor.g, slot.setupDarkColor.g) && PerformanceProfiler.isNearlyEqual(this.darkColor.b, slot.setupDarkColor.b);
        }
        throw new RuntimeException();
    }
}

