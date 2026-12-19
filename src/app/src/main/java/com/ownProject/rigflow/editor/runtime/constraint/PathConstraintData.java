package com.ownProject.rigflow.editor.runtime.constraint;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.runtime.BoneData;
import com.ownProject.rigflow.editor.runtime.SlotData;

public class PathConstraintData extends ConstraintData {
    public final Array<BoneData> bones = new Array<>();
    public SlotData target;
    public PositionMode positionMode;
    public SpacingMode spacingMode;
    public RotateMode rotateMode;
    public float offsetRotation;
    public float position;
    public float spacing;
    public float rotateMix;
    public float translateMix;

    public PathConstraintData(String constraintName) {
        super(constraintName);
    }
}

