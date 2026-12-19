package com.ownProject.rigflow.editor.lib.vorbis;

final class VorbisMappingInfo {
    int submaps;
    int[] chMuxList = new int[256];
    int[] timeSubmap = new int[16];
    int[] floorSubmap = new int[16];
    int[] residueSubmap = new int[16];
    int couplingSteps;
    int[] couplingMag = new int[256];
    int[] couplingAng = new int[256];

     void free() {
        this.chMuxList = null;
        this.timeSubmap = null;
        this.floorSubmap = null;
        this.residueSubmap = null;
        this.couplingMag = null;
        this.couplingAng = null;
    }
}

