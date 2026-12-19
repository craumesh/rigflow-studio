package com.ownProject.rigflow.editor.lib.vorbis;
import com.ownProject.rigflow.editor.backend.VorbisBlock;

abstract class VorbisResidueFunc {
    public static VorbisResidueFunc[] residueFunctions = new VorbisResidueFunc[]{new VorbisResidue0(), new VorbisResidue0() {
         int inverse(VorbisBlock block, Object look, float[][] vectors, int[] nonzero, int channels) {
            int used = 0;
            int i = 0;
            while (i < channels) {
                if (nonzero[i] != 0) {
                    vectors[used++] = vectors[i];
                }
                ++i;
            }
            if (used != 0) {
                return VorbisResidue0.inverse01(block, look, vectors, used, 1);
            }
            return 0;
        }
    }, new VorbisResidue0() {
         int inverse(VorbisBlock block, Object look, float[][] vectors, int[] nonzero, int channels) {
            int i = 0;
            while (i < channels) {
                if (nonzero[i] != 0) break;
                ++i;
            }
            if (i == channels) {
                return 0;
            }
            return VorbisResidue0.inverse2(block, look, vectors, channels);
        }
    }};

    abstract Object unpack(VorbisInfo vorbisInfo, AudioByteUtils buffer);

    abstract Object look(VorbisDspState dspState, VorbisModeInfo mode, Object residueInfo);

    abstract void freeInfo(Object info);

    abstract int inverse(VorbisBlock block, Object look, float[][] vectors, int[] nonzero, int channels);
}

