package com.ownProject.rigflow.editor.tool;

public enum SelectionHitPriority {
    boneOrOther(3.0f, 6.0f, 5.0f),
    boneOrOtherNoSelection(5.0f, 8.0f, 5.0f),
    boneOnly(12.0f, 17.0f, 7.0f),
    boneOnlyNoSelection(18.0f, 24.0f, 9.0f),
    pathOrOther(3.0f, 0.0f, 0.0f),
    pathOrOtherNoSelection(5.0f, 0.0f, 0.0f),
    pathOnly(12.0f, 0.0f, 0.0f),
    pathOnlyNoSelection(18.0f, 0.0f, 0.0f);

    public float segmentRadius;
    public float pointRadius;
    public float snapRadius;

    private SelectionHitPriority(float segmentRadius, float pointRadius, float snapRadius) {
        this.segmentRadius = segmentRadius;
        this.pointRadius = pointRadius;
        this.snapRadius = snapRadius;
    }

}

