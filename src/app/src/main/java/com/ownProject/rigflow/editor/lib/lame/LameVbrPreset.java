package com.ownProject.rigflow.editor.lib.lame;

final class LameVbrPreset {
    int vbrQ;
    int quantComp;
    int quantCompShort;
    int expY;
    float shortThresholdLrm;
    float shortThresholdS;
    float maskingAdjust;
    float maskingAdjustShort;
    float athLower;
    float athCurve;
    float athSensitivity;
    float interChRatio;
    int safeJoint;
    int sfb21Mod;
    float msFix;

    public LameVbrPreset(int qual, int comp, int compS, int expYFlag, float shThreshold, float shThresholdS, float adj, float adjShort, float lower, float curve, float sens, float inter, int joint, int mod, float fix) {
        this.vbrQ = qual;
        this.quantComp = comp;
        this.quantCompShort = compS;
        this.expY = expYFlag;
        this.shortThresholdLrm = shThreshold;
        this.shortThresholdS = shThresholdS;
        this.maskingAdjust = adj;
        this.maskingAdjustShort = adjShort;
        this.athLower = lower;
        this.athCurve = curve;
        this.athSensitivity = sens;
        this.interChRatio = inter;
        this.safeJoint = joint;
        this.sfb21Mod = mod;
        this.msFix = fix;
    }
}

