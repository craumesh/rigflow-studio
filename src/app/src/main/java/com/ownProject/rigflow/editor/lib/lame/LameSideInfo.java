package com.ownProject.rigflow.editor.lib.lame;

public final class LameSideInfo {
    private LameGranuleInfo[][] granules = new LameGranuleInfo[2][2];
    int mainDataBegin;

    public LameSideInfo() {
        for (int j = 0; j < 2; ++j) {
            for (int k = 0; k < 2; ++k) {
                this.granules[j][k] = new LameGranuleInfo();
            }
        }
    }

    public static final class LameGranuleInfo {
    }
}
