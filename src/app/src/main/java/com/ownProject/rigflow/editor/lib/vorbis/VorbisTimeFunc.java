package com.ownProject.rigflow.editor.lib.vorbis;

abstract class VorbisTimeFunc {
    public static VorbisTimeFunc[] timeFunctions = new VorbisTimeFunc[]{new VorbisTimeFunc() {
         Object unpack(VorbisInfo vorbisInfo, AudioByteUtils buffer) {
            return "";
        }

         Object look(VorbisDspState dspState, VorbisModeInfo mode, Object timeInfo) {
            return "";
        }

         void freeInfo(Object info) {
        }
    }};

    abstract Object unpack(VorbisInfo vorbisInfo, AudioByteUtils buffer);

    abstract Object look(VorbisDspState dspState, VorbisModeInfo mode, Object timeInfo);

    abstract void freeInfo(Object info);
}

