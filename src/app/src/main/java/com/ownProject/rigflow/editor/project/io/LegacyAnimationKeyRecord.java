package com.ownProject.rigflow.editor.project.io;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.EventKey;
import com.ownProject.rigflow.editor.model.ModelField;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.model.SkeletonSlotLookup;
import com.ownProject.rigflow.editor.runtime.animation.ColorTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.runtime.animation.IkConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TransformConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;
import com.ownProject.rigflow.editor.utils.SparseFloatArray;

public final class LegacyAnimationKeyRecord {
    @ModelField(id=9001, group="legacy")
    @Deprecated
    public int legacyIntValue;
    @ModelField(id=1001, group="identity")
    public boolean expanded;
    @ModelField(id=1002, group="identity")
    public TimelineGroupModel timelineGroupModel;
    @ModelField(id=1003, group="identity")
    public TimelineModel timelineModel;
    @ModelField(id=1004, group="identity")
    public float time;
    // value1..value4: the same per-timeline values as AnimationKey.value1..value4; files before version 5 kept
    // the IK and transform mixes and the color in the legacy fields, which migrateLegacyValues moves here.
    @ModelField(id=1005, group="identity")
    public float value1;
    @ModelField(id=1006, group="identity")
    public float value2;
    @ModelField(id=1007, group="identity")
    public float[] curve;
    @ModelField(id=1008, group="identity")
    public AttachmentModel attachmentModel;
    @ModelField(id=9002, group="legacy")
    @Deprecated
    public Color color;
    @ModelField(id=1009, group="identity")
    public CurveType curveType = CurveType.linear;
    @ModelField(id=1010, group="identity")
    public EventKey eventKey;
    @ModelField(id=4001, group="collection")
    public Array<SkeletonSlotLookup> items;
    @ModelField(id=2001, group="setup")
    public FloatArray floatItems;
    @ModelField(id=9003, group="legacy")
    @Deprecated
    public float legacyIkMix;
    @ModelField(id=9004, group="legacy")
    @Deprecated
    public int legacyBendDirection;
    @ModelField(id=9005, group="legacy")
    @Deprecated
    public boolean legacyFlag;
    @ModelField(id=9006, group="legacy")
    @Deprecated
    public float legacyRotateMix;
    @ModelField(id=9007, group="legacy")
    @Deprecated
    public float legacyTranslateMix;
    @ModelField(id=9008, group="legacy")
    @Deprecated
    public float legacyScaleMix;
    @ModelField(id=9009, group="legacy")
    @Deprecated
    public float legacyShearMix;
    @ModelField(id=1011, group="identity")
    public float value3;
    @ModelField(id=1012, group="identity")
    public float value4;
    AnimationKey animationKey;

    private void migrateLegacyValues() {
        if (this.timelineModel == null) {
            return;
        }
        if (Math.abs(this.time - Math.round(this.time)) < 0.01f) {
            this.time = Math.round(this.time);
        }
        if (Float.isInfinite(this.time) || Float.isNaN(this.time)) {
            this.time = 0.0f;
        }
        int version = ProjectIO.loadVersion();
        if (version < 5) {
            if (this.timelineModel.timelineClass == IkConstraintTimeline.class) {
                this.value1 = this.legacyIkMix;
                this.value2 = this.legacyBendDirection;
            } else if (this.timelineModel.timelineClass == TransformConstraintTimeline.class) {
                this.value1 = this.legacyRotateMix;
                this.value2 = this.legacyTranslateMix;
                this.value3 = this.legacyScaleMix;
                this.value4 = this.legacyShearMix;
            } else if (this.timelineModel.timelineClass == TwoColorTimeline.class || this.timelineModel.timelineClass == ColorTimeline.class) {
                this.value1 = this.color.r;
                this.value2 = this.color.g;
                this.value3 = this.color.b;
                this.value4 = this.color.a;
            }
        }
        if (version < 2 && this.timelineModel.timelineClass == ScaleTimeline.class) {
            this.value1 = (this.timelineModel.timelineGroup.bone.setupScaleX - 1.0f + this.value1) / this.timelineModel.timelineGroup.bone.setupScaleX;
            this.value2 = (this.timelineModel.timelineGroup.bone.setupScaleY - 1.0f + this.value2) / this.timelineModel.timelineGroup.bone.setupScaleY;
        }
    }

    public void setAnimationKey(AnimationKey key) {
        this.animationKey = key;
        this.migrateLegacyValues();
        key.timelineGroupModel = this.timelineGroupModel;
        key.timeline = this.timelineModel;
        key.time = this.time;
        key.setCurve(this.curve);
        key.attachmentModel = this.attachmentModel;
        key.curveType = this.curveType;
        key.eventKey = this.eventKey;
        key.drawOrderOffsets = this.items;
        if (this.floatItems != null) {
            key.deformOffsets = new SparseFloatArray(this.floatItems);
        }
        key.value1 = this.value1;
        key.value2 = this.value2;
        key.value3 = this.value3;
        key.value4 = this.value4;
    }
}

