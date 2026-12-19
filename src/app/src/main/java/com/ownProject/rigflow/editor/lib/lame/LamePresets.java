package com.ownProject.rigflow.editor.lib.lame;

public final class LamePresets {
    private static final LameVbrPreset[] vbrOldSwitchMap = new LameVbrPreset[]{new LameVbrPreset(0, 9, 9, 0, 5.2f, 125.0f, -4.2f, -6.3f, 4.8f, 1.0f, 0.0f, 0.0f, 2, 21, 0.97f), new LameVbrPreset(1, 9, 9, 0, 5.3f, 125.0f, -3.6f, -5.6f, 4.5f, 1.5f, 0.0f, 0.0f, 2, 21, 1.35f), new LameVbrPreset(2, 9, 9, 0, 5.6f, 125.0f, -2.2f, -3.5f, 2.8f, 2.0f, 0.0f, 0.0f, 2, 21, 1.49f), new LameVbrPreset(3, 9, 9, 1, 5.8f, 130.0f, -1.8f, -2.8f, 2.6f, 3.0f, -4.0f, 0.0f, 2, 20, 1.64f), new LameVbrPreset(4, 9, 9, 1, 6.0f, 135.0f, -0.7f, -1.1f, 1.1f, 3.5f, -8.0f, 0.0f, 2, 0, 1.79f), new LameVbrPreset(5, 9, 9, 1, 6.4f, 140.0f, 0.5f, 0.4f, -7.5f, 4.0f, -12.0f, 2.0E-4f, 0, 0, 1.95f), new LameVbrPreset(6, 9, 9, 1, 6.6f, 145.0f, 0.67f, 0.65f, -14.7f, 6.5f, -19.0f, 4.0E-4f, 0, 0, 2.3f), new LameVbrPreset(7, 9, 9, 1, 6.6f, 145.0f, 0.8f, 0.75f, -19.7f, 8.0f, -22.0f, 6.0E-4f, 0, 0, 2.7f), new LameVbrPreset(8, 9, 9, 1, 6.6f, 145.0f, 1.2f, 1.15f, -27.5f, 10.0f, -23.0f, 7.0E-4f, 0, 0, 0.0f), new LameVbrPreset(9, 9, 9, 1, 6.6f, 145.0f, 1.6f, 1.6f, -36.0f, 11.0f, -25.0f, 8.0E-4f, 0, 0, 0.0f), new LameVbrPreset(10, 9, 9, 1, 6.6f, 145.0f, 2.0f, 2.0f, -36.0f, 12.0f, -25.0f, 8.0E-4f, 0, 0, 0.0f)};
    private static final LameVbrPreset[] vbrPsySwitchMap = new LameVbrPreset[]{new LameVbrPreset(0, 9, 9, 0, 4.2f, 25.0f, -7.0f, -4.0f, 7.5f, 1.0f, 0.0f, 0.0f, 2, 26, 0.97f), new LameVbrPreset(1, 9, 9, 0, 4.2f, 25.0f, -5.6f, -3.6f, 4.5f, 1.5f, 0.0f, 0.0f, 2, 21, 1.35f), new LameVbrPreset(2, 9, 9, 0, 4.2f, 25.0f, -4.4f, -1.8f, 2.0f, 2.0f, 0.0f, 0.0f, 2, 18, 1.49f), new LameVbrPreset(3, 9, 9, 1, 4.2f, 25.0f, -3.4f, -1.25f, 1.1f, 3.0f, -4.0f, 0.0f, 2, 15, 1.64f), new LameVbrPreset(4, 9, 9, 1, 4.2f, 25.0f, -2.2f, 0.1f, 0.0f, 3.5f, -8.0f, 0.0f, 2, 0, 1.79f), new LameVbrPreset(5, 9, 9, 1, 4.2f, 25.0f, -1.0f, 1.65f, -7.7f, 4.0f, -12.0f, 2.0E-4f, 0, 0, 1.95f), new LameVbrPreset(6, 9, 9, 1, 4.2f, 25.0f, -0.0f, 2.47f, -7.7f, 6.5f, -19.0f, 4.0E-4f, 0, 0, 2.0f), new LameVbrPreset(7, 9, 9, 1, 4.2f, 25.0f, 0.5f, 2.0f, -14.5f, 8.0f, -22.0f, 6.0E-4f, 0, 0, 2.0f), new LameVbrPreset(8, 9, 9, 1, 4.2f, 25.0f, 1.0f, 2.4f, -22.0f, 10.0f, -23.0f, 7.0E-4f, 0, 0, 2.0f), new LameVbrPreset(9, 9, 9, 1, 4.2f, 25.0f, 1.5f, 2.95f, -30.0f, 11.0f, -25.0f, 8.0E-4f, 0, 0, 2.0f), new LameVbrPreset(10, 9, 9, 1, 4.2f, 25.0f, 2.0f, 2.95f, -36.0f, 12.0f, -30.0f, 8.0E-4f, 0, 0, 2.0f)};
    private static final LameAbrPreset[] abrSwitchMap = new LameAbrPreset[]{new LameAbrPreset(8, 9, 9, 0, 0.0f, 6.6f, 145.0f, 0.0f, 0.95f, 0.0f, -30.0f, 11.0f, 0.0012f, 1), new LameAbrPreset(16, 9, 9, 0, 0.0f, 6.6f, 145.0f, 0.0f, 0.95f, 0.0f, -25.0f, 11.0f, 0.001f, 1), new LameAbrPreset(24, 9, 9, 0, 0.0f, 6.6f, 145.0f, 0.0f, 0.95f, 0.0f, -20.0f, 11.0f, 0.001f, 1), new LameAbrPreset(32, 9, 9, 0, 0.0f, 6.6f, 145.0f, 0.0f, 0.95f, 0.0f, -15.0f, 11.0f, 0.001f, 1), new LameAbrPreset(40, 9, 9, 0, 0.0f, 6.6f, 145.0f, 0.0f, 0.95f, 0.0f, -10.0f, 11.0f, 9.0E-4f, 1), new LameAbrPreset(48, 9, 9, 0, 0.0f, 6.6f, 145.0f, 0.0f, 0.95f, 0.0f, -10.0f, 11.0f, 9.0E-4f, 1), new LameAbrPreset(56, 9, 9, 0, 0.0f, 6.6f, 145.0f, 0.0f, 0.95f, 0.0f, -6.0f, 11.0f, 8.0E-4f, 1), new LameAbrPreset(64, 9, 9, 0, 0.0f, 6.6f, 145.0f, 0.0f, 0.95f, 0.0f, -2.0f, 11.0f, 8.0E-4f, 1), new LameAbrPreset(80, 9, 9, 0, 0.0f, 6.6f, 145.0f, 0.0f, 0.95f, 0.0f, 0.0f, 8.0f, 7.0E-4f, 1), new LameAbrPreset(96, 9, 9, 0, 2.5f, 6.6f, 145.0f, 0.0f, 0.95f, 0.0f, 1.0f, 5.5f, 6.0E-4f, 1), new LameAbrPreset(112, 9, 9, 0, 2.25f, 6.6f, 145.0f, 0.0f, 0.95f, 0.0f, 2.0f, 4.5f, 5.0E-4f, 1), new LameAbrPreset(128, 9, 9, 0, 1.95f, 6.4f, 140.0f, 0.0f, 0.95f, 0.0f, 3.0f, 4.0f, 2.0E-4f, 1), new LameAbrPreset(160, 9, 9, 1, 1.79f, 6.0f, 135.0f, 0.0f, 0.95f, -2.0f, 5.0f, 3.5f, 0.0f, 1), new LameAbrPreset(192, 9, 9, 1, 1.49f, 5.6f, 125.0f, 0.0f, 0.97f, -4.0f, 7.0f, 3.0f, 0.0f, 0), new LameAbrPreset(224, 9, 9, 1, 1.25f, 5.2f, 125.0f, 0.0f, 0.98f, -6.0f, 9.0f, 2.0f, 0.0f, 0), new LameAbrPreset(256, 9, 9, 1, 0.97f, 5.2f, 125.0f, 0.0f, 1.0f, -8.0f, 10.0f, 1.0f, 0.0f, 0), new LameAbrPreset(320, 9, 9, 1, 0.9f, 5.2f, 125.0f, 0.0f, 1.0f, -10.0f, 12.0f, 0.0f, 0.0f, 0)};
    LameCodec lame;

    private void applyVbrPreset(LameGlobalFlags flags, int level, int enforce) {
        LameVbrPreset[] presetTable = flags.vbrMode == LameVbrMode.VBR_RH ? vbrOldSwitchMap : vbrPsySwitchMap;
        float fraction = flags.vbrQualityFraction;
        LameVbrPreset vbrPreset = presetTable[level];
        LameVbrPreset lameVbrPreset = presetTable[level + 1];
        vbrPreset.shortThresholdLrm += fraction * (lameVbrPreset.shortThresholdLrm - vbrPreset.shortThresholdLrm);
        vbrPreset.shortThresholdS += fraction * (lameVbrPreset.shortThresholdS - vbrPreset.shortThresholdS);
        vbrPreset.maskingAdjust += fraction * (lameVbrPreset.maskingAdjust - vbrPreset.maskingAdjust);
        vbrPreset.maskingAdjustShort += fraction * (lameVbrPreset.maskingAdjustShort - vbrPreset.maskingAdjustShort);
        vbrPreset.athLower += fraction * (lameVbrPreset.athLower - vbrPreset.athLower);
        vbrPreset.athCurve += fraction * (lameVbrPreset.athCurve - vbrPreset.athCurve);
        vbrPreset.athSensitivity += fraction * (lameVbrPreset.athSensitivity - vbrPreset.athSensitivity);
        vbrPreset.interChRatio += fraction * (lameVbrPreset.interChRatio - vbrPreset.interChRatio);
        vbrPreset.msFix += fraction * (lameVbrPreset.msFix - vbrPreset.msFix);
        int quality = vbrPreset.vbrQ;
        if (0 > quality) {
            quality = 0;
        }
        if (9 < quality) {
            quality = 9;
        }
        flags.vbrQuality = quality;
        flags.vbrQualityFraction = 0.0f;
        if (enforce != 0) {
            flags.quantComp = vbrPreset.quantComp;
        } else if (Math.abs(flags.quantComp + 1) <= 0) {
            flags.quantComp = vbrPreset.quantComp;
        }
        if (enforce != 0) {
            flags.quantCompShort = vbrPreset.quantCompShort;
        } else if (Math.abs(flags.quantCompShort + 1) <= 0) {
            flags.quantCompShort = vbrPreset.quantCompShort;
        }
        if (vbrPreset.expY != 0) {
            flags.experimentalY = vbrPreset.expY != 0;
        }
        if (enforce != 0) {
            flags.internalFlags.nsPsy.attackThreshold = vbrPreset.shortThresholdLrm;
        } else if (!(Math.abs(flags.internalFlags.nsPsy.attackThreshold + 1.0f) > 0.0f)) {
            flags.internalFlags.nsPsy.attackThreshold = vbrPreset.shortThresholdLrm;
        }
        if (enforce != 0) {
            flags.internalFlags.nsPsy.attackThresholdShort = vbrPreset.shortThresholdS;
        } else if (!(Math.abs(flags.internalFlags.nsPsy.attackThresholdShort + 1.0f) > 0.0f)) {
            flags.internalFlags.nsPsy.attackThresholdShort = vbrPreset.shortThresholdS;
        }
        if (enforce != 0) {
            flags.maskingAdjust = vbrPreset.maskingAdjust;
        } else if (!(Math.abs(flags.maskingAdjust) > 0.0f)) {
            flags.maskingAdjust = vbrPreset.maskingAdjust;
        }
        if (enforce != 0) {
            flags.maskingAdjustShort = vbrPreset.maskingAdjustShort;
        } else if (!(Math.abs(flags.maskingAdjustShort) > 0.0f)) {
            flags.maskingAdjustShort = vbrPreset.maskingAdjustShort;
        }
        if (enforce != 0) {
            flags.athLower = -vbrPreset.athLower / 10.0f;
        } else if (!(Math.abs((-flags.athLower) * 10.0) > 0.0)) {
            flags.athLower = -vbrPreset.athLower / 10.0f;
        }
        if (enforce != 0) {
            flags.athCurve = vbrPreset.athCurve;
        } else if (!(Math.abs(flags.athCurve + 1.0f) > 0.0f)) {
            flags.athCurve = vbrPreset.athCurve;
        }
        if (enforce != 0) {
            flags.athaaSensitivity = vbrPreset.athSensitivity;
        } else if (!(Math.abs(flags.athaaSensitivity + 1.0f) > 0.0f)) {
            flags.athaaSensitivity = vbrPreset.athSensitivity;
        }
        if (vbrPreset.interChRatio > 0.0f) {
            if (enforce != 0) {
                flags.interChRatio = vbrPreset.interChRatio;
            } else if (!(Math.abs(flags.interChRatio + 1.0f) > 0.0f)) {
                flags.interChRatio = vbrPreset.interChRatio;
            }
        }
        if (vbrPreset.safeJoint > 0) {
            flags.expNspsytune |= vbrPreset.safeJoint;
        }
        if (vbrPreset.sfb21Mod > 0) {
            flags.expNspsytune |= vbrPreset.sfb21Mod << 20;
        }
        if (enforce != 0) {
            flags.msFix = vbrPreset.msFix;
        } else if (!(Math.abs(flags.msFix + 1.0f) > 0.0f)) {
            flags.msFix = vbrPreset.msFix;
        }
        if (enforce == 0) {
            quality = level;
            flags.vbrQuality = quality;
            flags.vbrQualityFraction = fraction;
        }
    }

    private int applyAbrPreset(LameGlobalFlags flags, int bitrate, int enforce) {
        int actualBitrate = bitrate;
        int bitrateIndex = this.lame.nearestBitrateFullIndex(bitrate);
        int vbrMode = LameVbrMode.VBR_ABR;
        flags.vbrMode = vbrMode;
        flags.vbrMeanBitrateKbps = actualBitrate;
        flags.vbrMeanBitrateKbps = Math.min(flags.vbrMeanBitrateKbps, 320);
        flags.vbrMeanBitrateKbps = Math.max(flags.vbrMeanBitrateKbps, 8);
        vbrMode = flags.vbrMeanBitrateKbps;
        flags.bitrate = vbrMode;
        if (flags.vbrMeanBitrateKbps > 320) {
            flags.disableReservoir = true;
        }
        if (LamePresets.abrSwitchMap[bitrateIndex].safeJoint > 0) {
            flags.expNspsytune |= 2;
        }
        if (LamePresets.abrSwitchMap[bitrateIndex].sfScale > 0) {
            flags.internalFlags.noiseShaping = 2;
        }
        if (Math.abs(LamePresets.abrSwitchMap[bitrateIndex].nsBass) > 0.0f) {
            actualBitrate = (int)(LamePresets.abrSwitchMap[bitrateIndex].nsBass * 4.0f);
            if (actualBitrate < 0) {
                actualBitrate += 64;
            }
            flags.expNspsytune |= actualBitrate << 2;
        }
        if (enforce != 0) {
            flags.quantComp = LamePresets.abrSwitchMap[bitrateIndex].quantComp;
        } else if (Math.abs(flags.quantComp + 1) <= 0) {
            flags.quantComp = LamePresets.abrSwitchMap[bitrateIndex].quantComp;
        }
        if (enforce != 0) {
            flags.quantCompShort = LamePresets.abrSwitchMap[bitrateIndex].quantCompShort;
        } else if (Math.abs(flags.quantCompShort + 1) <= 0) {
            flags.quantCompShort = LamePresets.abrSwitchMap[bitrateIndex].quantCompShort;
        }
        if (enforce != 0) {
            flags.msFix = LamePresets.abrSwitchMap[bitrateIndex].nsMsFix;
        } else if (!(Math.abs(flags.msFix + 1.0f) > 0.0f)) {
            flags.msFix = LamePresets.abrSwitchMap[bitrateIndex].nsMsFix;
        }
        if (enforce != 0) {
            flags.internalFlags.nsPsy.attackThreshold = LamePresets.abrSwitchMap[bitrateIndex].shortThresholdLrm;
        } else if (!(Math.abs(flags.internalFlags.nsPsy.attackThreshold + 1.0f) > 0.0f)) {
            flags.internalFlags.nsPsy.attackThreshold = LamePresets.abrSwitchMap[bitrateIndex].shortThresholdLrm;
        }
        if (enforce != 0) {
            flags.internalFlags.nsPsy.attackThresholdShort = LamePresets.abrSwitchMap[bitrateIndex].shortThresholdS;
        } else if (!(Math.abs(flags.internalFlags.nsPsy.attackThresholdShort + 1.0f) > 0.0f)) {
            flags.internalFlags.nsPsy.attackThresholdShort = LamePresets.abrSwitchMap[bitrateIndex].shortThresholdS;
        }
        if (enforce != 0) {
            flags.scale = LamePresets.abrSwitchMap[bitrateIndex].scale;
        } else if (!(Math.abs(flags.scale + 1.0f) > 0.0f)) {
            flags.scale = LamePresets.abrSwitchMap[bitrateIndex].scale;
        }
        if (enforce != 0) {
            flags.maskingAdjust = LamePresets.abrSwitchMap[bitrateIndex].maskingAdjust;
        } else if (!(Math.abs(flags.maskingAdjust) > 0.0f)) {
            flags.maskingAdjust = LamePresets.abrSwitchMap[bitrateIndex].maskingAdjust;
        }
        if (LamePresets.abrSwitchMap[bitrateIndex].maskingAdjust > 0.0f) {
            if (enforce != 0) {
                flags.maskingAdjustShort = (float)(LamePresets.abrSwitchMap[bitrateIndex].maskingAdjust * 0.9);
            } else if (!(Math.abs(flags.maskingAdjustShort) > 0.0f)) {
                flags.maskingAdjustShort = (float)(LamePresets.abrSwitchMap[bitrateIndex].maskingAdjust * 0.9);
            }
        } else if (enforce != 0) {
            flags.maskingAdjustShort = (float)(LamePresets.abrSwitchMap[bitrateIndex].maskingAdjust * 1.1);
        } else if (!(Math.abs(flags.maskingAdjustShort) > 0.0f)) {
            flags.maskingAdjustShort = (float)(LamePresets.abrSwitchMap[bitrateIndex].maskingAdjust * 1.1);
        }
        if (enforce != 0) {
            flags.athLower = -LamePresets.abrSwitchMap[bitrateIndex].athLower / 10.0f;
        } else if (!(Math.abs(-flags.athLower * 10.0f) > 0.0f)) {
            flags.athLower = -LamePresets.abrSwitchMap[bitrateIndex].athLower / 10.0f;
        }
        if (enforce != 0) {
            flags.athCurve = LamePresets.abrSwitchMap[bitrateIndex].athCurve;
        } else if (!(Math.abs(flags.athCurve + 1.0f) > 0.0f)) {
            flags.athCurve = LamePresets.abrSwitchMap[bitrateIndex].athCurve;
        }
        if (enforce != 0) {
            flags.interChRatio = LamePresets.abrSwitchMap[bitrateIndex].interChRatio;
        } else if (!(Math.abs(flags.interChRatio + 1.0f) > 0.0f)) {
            flags.interChRatio = LamePresets.abrSwitchMap[bitrateIndex].interChRatio;
        }
        return bitrate;
    }

    public int applyPreset(LameGlobalFlags flags, int preset, int enforce) {
        switch (preset) {
            case 1000:
                preset = 470;
                int r3mixMode = LameVbrMode.VBR_MTRH;
                flags.vbrMode = r3mixMode;
                break;
            case 1006:
                preset = 460;
                int mediumMode = LameVbrMode.VBR_RH;
                flags.vbrMode = mediumMode;
                break;
            case 1007:
                preset = 460;
                int mediumFastMode = LameVbrMode.VBR_MTRH;
                flags.vbrMode = mediumFastMode;
                break;
            case 1001:
                preset = 480;
                int standardMode = LameVbrMode.VBR_RH;
                flags.vbrMode = standardMode;
                break;
            case 1004:
                preset = 480;
                int standardFastMode = LameVbrMode.VBR_MTRH;
                flags.vbrMode = standardFastMode;
                break;
            case 1002:
                preset = 500;
                int extremeMode = LameVbrMode.VBR_RH;
                flags.vbrMode = extremeMode;
                break;
            case 1005:
                preset = 500;
                int extremeFastMode = LameVbrMode.VBR_MTRH;
                flags.vbrMode = extremeFastMode;
                break;
            case 1003:
                flags.preset = preset = 320;
                this.applyAbrPreset(flags, preset, enforce);
                int insaneMode = LameVbrMode.VBR_OFF;
                flags.vbrMode = insaneMode;
                return preset;
        }
        flags.preset = preset;
        switch (preset) {
            case 410:
                this.applyVbrPreset(flags, 9, enforce);
                return preset;
            case 420:
                this.applyVbrPreset(flags, 8, enforce);
                return preset;
            case 430:
                this.applyVbrPreset(flags, 7, enforce);
                return preset;
            case 440:
                this.applyVbrPreset(flags, 6, enforce);
                return preset;
            case 450:
                this.applyVbrPreset(flags, 5, enforce);
                return preset;
            case 460:
                this.applyVbrPreset(flags, 4, enforce);
                return preset;
            case 470:
                this.applyVbrPreset(flags, 3, enforce);
                return preset;
            case 480:
                this.applyVbrPreset(flags, 2, enforce);
                return preset;
            case 490:
                this.applyVbrPreset(flags, 1, enforce);
                return preset;
            case 500:
                this.applyVbrPreset(flags, 0, enforce);
                return preset;
        }
        if (8 <= preset && preset <= 320) {
            return this.applyAbrPreset(flags, preset, enforce);
        }
        flags.preset = 0;
        return preset;
    }
}

