package com.ownProject.rigflow.editor.lib.lame;

final class LameAbrPreset {
    int quantComp;
    int quantCompShort;
    int safeJoint;
    float nsMsFix;
    float shortThresholdLrm;
    float shortThresholdS;
    float nsBass;
    float scale;
    float maskingAdjust;
    float athLower;
    float athCurve;
    float interChRatio;
    int sfScale;

    public LameAbrPreset(int kbps, int comp, int compS, int joint, float fix, float shThreshold, float shThresholdS, float bass, float scaleAmount, float mask, float lower, float curve, float interCh, int sfScaleFlag) {
        this.quantComp = comp;
        this.quantCompShort = compS;
        this.safeJoint = joint;
        this.nsMsFix = fix;
        this.shortThresholdLrm = shThreshold;
        this.shortThresholdS = shThresholdS;
        this.nsBass = bass;
        this.scale = scaleAmount;
        this.maskingAdjust = mask;
        this.athLower = lower;
        this.athCurve = curve;
        this.interChRatio = interCh;
        this.sfScale = sfScaleFlag;
    }
}

