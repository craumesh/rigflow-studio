package com.ownProject.rigflow.editor.lib.vorbis;
import com.ownProject.rigflow.editor.backend.VorbisBlock;

abstract class VorbisFloorFunc {
    public static VorbisFloorFunc[] floorFunctions = new VorbisFloorFunc[]{new VorbisFloor0(), new VorbisFloor1()};

    abstract Object unpack(VorbisInfo vorbisInfo, AudioByteUtils buffer);

    abstract Object look(VorbisDspState dspState, VorbisModeInfo mode, Object floorInfo);

    abstract void freeInfo(Object info);

    abstract Object inverse1(VorbisBlock block, Object look, Object memo);

    abstract int inverse2(VorbisBlock block, Object look, Object memo, float[] out);
}

