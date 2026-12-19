package com.ownProject.rigflow.editor.runtime.constraint;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.BoneData;

public class IkConstraintData extends ConstraintData {
    public final Array<BoneData> bones = new Array<>();
    public BoneData target;
    public int bendDirection = 1;
    public boolean shouldCompress;
    public boolean shouldStretch;
    public boolean isUniform;
    public float mix = 1.0f;
    public float softness;
    public float squashStretch = 0.0f;
    public float minJointAngleDeg = -180.0f;
    public float maxJointAngleDeg = 180.0f;

    public IkConstraintData(String constraintName) {
        super(constraintName);
    }
}

