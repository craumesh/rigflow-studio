package com.ownProject.rigflow.editor.lib.vorbis;
import com.ownProject.rigflow.editor.backend.VorbisBlock;

public abstract class VorbisMappingFunc {
    public static VorbisMappingFunc[] mappingFunctions = new VorbisMappingFunc[]{new VorbisMapping0()};

    VorbisMappingFunc() {
    }

    abstract Object unpack(VorbisInfo vorbisInfo, AudioByteUtils buffer);

    public abstract Object look(VorbisDspState dspState, VorbisModeInfo mode, Object mappingParam);

    abstract void freeInfo(Object info);

    public abstract int inverse(VorbisBlock block, Object look);
}

