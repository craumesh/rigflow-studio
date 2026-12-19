package com.ownProject.rigflow.editor.runtime.constraint;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.BoneData;

public class TransformConstraintData extends ConstraintData {
    public final Array<BoneData> bones = new Array<>();
    public BoneData target;
    public float rotationMix;
    public float translationMix;
    public float scaleMix;
    public float shearMix;
    public float rotationOffset;
    public float translationXOffset;
    public float translationYOffset;
    public float scaleXOffset;
    public float scaleYOffset;
    public float shearYOffset;
    public boolean relative;
    public boolean local;

    public TransformConstraintData(String name) {
        super(name);
    }
}

