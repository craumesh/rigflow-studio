package com.ownProject.rigflow.editor.lib.vorbis;
import com.ownProject.rigflow.editor.backend.VorbisBlock;
import com.ownProject.rigflow.editor.backend.VorbisMdct;

final class VorbisMapping0 extends VorbisMappingFunc {
    private float[][] pcmBundle = null;
    private int[] zeroBundle = null;
    private int[] nonzero = null;
    private Object[] floorMemo = null;

     void freeInfo(Object info) {
    }

    public Object look(VorbisDspState dspState, VorbisModeInfo mode, Object mappingParam) {
        VorbisInfo vorbisInfo = dspState.info;
        VorbisMappingLook look = new VorbisMappingLook();
        VorbisMappingInfo mappingInfo = look.mapInfo = (VorbisMappingInfo)mappingParam;
        look.mode = mode;
        look.timeLook = new Object[mappingInfo.submaps];
        look.floorLook = new Object[mappingInfo.submaps];
        look.residueLook = new Object[mappingInfo.submaps];
        look.timeFuncs = new VorbisTimeFunc[mappingInfo.submaps];
        look.floorFuncs = new VorbisFloorFunc[mappingInfo.submaps];
        look.residueFuncs = new VorbisResidueFunc[mappingInfo.submaps];
        int i = 0;
        while (i < mappingInfo.submaps) {
            int timeNum = mappingInfo.timeSubmap[i];
            int floorNum = mappingInfo.floorSubmap[i];
            int residueNum = mappingInfo.residueSubmap[i];
            look.timeFuncs[i] = VorbisTimeFunc.timeFunctions[vorbisInfo.timeType[timeNum]];
            look.timeLook[i] = look.timeFuncs[i].look(dspState, mode, vorbisInfo.timeParam[timeNum]);
            look.floorFuncs[i] = VorbisFloorFunc.floorFunctions[vorbisInfo.floorType[floorNum]];
            look.floorLook[i] = look.floorFuncs[i].look(dspState, mode, vorbisInfo.floorParam[floorNum]);
            look.residueFuncs[i] = VorbisResidueFunc.residueFunctions[vorbisInfo.residueType[residueNum]];
            look.residueLook[i] = look.residueFuncs[i].look(dspState, mode, vorbisInfo.residueParam[residueNum]);
            ++i;
        }
        look.channels = vorbisInfo.channels;
        return look;
    }

     Object unpack(VorbisInfo vorbisInfo, AudioByteUtils buffer) {
        VorbisMappingInfo mappingInfo = new VorbisMappingInfo();
        mappingInfo.submaps = buffer.readBits(1) != 0 ? buffer.readBits(4) + 1 : 1;
        int i;
        if (buffer.readBits(1) != 0) {
            mappingInfo.couplingSteps = buffer.readBits(8) + 1;
            i = 0;
            while (i < mappingInfo.couplingSteps) {
                int testMag = mappingInfo.couplingMag[i] = buffer.readBits(VorbisMapping0.ilog2(vorbisInfo.channels));
                int testAng = mappingInfo.couplingAng[i] = buffer.readBits(VorbisMapping0.ilog2(vorbisInfo.channels));
                if (testMag < 0 || testAng < 0 || testMag == testAng || testMag >= vorbisInfo.channels || testAng >= vorbisInfo.channels) {
                    mappingInfo.free();
                    return null;
                }
                ++i;
            }
        }
        if (buffer.readBits(2) > 0) {
            mappingInfo.free();
            return null;
        }
        if (mappingInfo.submaps > 1) {
            i = 0;
            while (i < vorbisInfo.channels) {
                mappingInfo.chMuxList[i] = buffer.readBits(4);
                if (mappingInfo.chMuxList[i] >= mappingInfo.submaps) {
                    mappingInfo.free();
                    return null;
                }
                ++i;
            }
        }
        i = 0;
        while (i < mappingInfo.submaps) {
            mappingInfo.timeSubmap[i] = buffer.readBits(8);
            if (mappingInfo.timeSubmap[i] >= vorbisInfo.times) {
                mappingInfo.free();
                return null;
            }
            mappingInfo.floorSubmap[i] = buffer.readBits(8);
            if (mappingInfo.floorSubmap[i] >= vorbisInfo.floors) {
                mappingInfo.free();
                return null;
            }
            mappingInfo.residueSubmap[i] = buffer.readBits(8);
            if (mappingInfo.residueSubmap[i] >= vorbisInfo.residues) {
                mappingInfo.free();
                return null;
            }
            ++i;
        }
        return mappingInfo;
    }

    public synchronized int inverse(VorbisBlock block, Object look) {
        VorbisDspState dspState = block.dspState;
        VorbisInfo vorbisInfo = dspState.info;
        VorbisMappingLook vorbisMappingLook = (VorbisMappingLook)look;
        VorbisMappingInfo mappingInfo = vorbisMappingLook.mapInfo;
        VorbisModeInfo window = vorbisMappingLook.mode;
        int blockSize = block.pcmEnd = vorbisInfo.blockSizes[block.currentWindow];
        float[] floatArray = dspState.windows[block.currentWindow][block.lastWindow][block.nextWindow][window.windowType];
        if (this.pcmBundle == null || this.pcmBundle.length < vorbisInfo.channels) {
            this.pcmBundle = new float[vorbisInfo.channels][];
            this.nonzero = new int[vorbisInfo.channels];
            this.zeroBundle = new int[vorbisInfo.channels];
            this.floorMemo = new Object[vorbisInfo.channels];
        }
        int channel = 0;
        int submap;
        int channelsInBundle;
        while (channel < vorbisInfo.channels) {
            float[] pcm = block.pcm[channel];
            submap = mappingInfo.chMuxList[channel];
            this.floorMemo[channel] = vorbisMappingLook.floorFuncs[submap].inverse1(block, vorbisMappingLook.floorLook[submap], this.floorMemo[channel]);
            this.nonzero[channel] = this.floorMemo[channel] != null ? 1 : 0;
            channelsInBundle = 0;
            while (channelsInBundle < blockSize / 2) {
                pcm[channelsInBundle] = 0.0f;
                ++channelsInBundle;
            }
            ++channel;
        }
        int step = 0;
        while (step < mappingInfo.couplingSteps) {
            if (this.nonzero[mappingInfo.couplingMag[step]] != 0 || this.nonzero[mappingInfo.couplingAng[step]] != 0) {
                this.nonzero[mappingInfo.couplingMag[step]] = 1;
                this.nonzero[mappingInfo.couplingAng[step]] = 1;
            }
            ++step;
        }
        submap = 0;
        while (submap < mappingInfo.submaps) {
            channelsInBundle = 0;
            channel = 0;
            while (channel < vorbisInfo.channels) {
                if (mappingInfo.chMuxList[channel] == submap) {
                    this.zeroBundle[channelsInBundle] = this.nonzero[channel] != 0 ? 1 : 0;
                    this.pcmBundle[channelsInBundle++] = block.pcm[channel];
                }
                ++channel;
            }
            vorbisMappingLook.residueFuncs[submap].inverse(block, vorbisMappingLook.residueLook[submap], this.pcmBundle, this.zeroBundle, channelsInBundle);
            ++submap;
        }
        channelsInBundle = mappingInfo.couplingSteps - 1;
        while (channelsInBundle >= 0) {
            float[] pcmMag = block.pcm[mappingInfo.couplingMag[channelsInBundle]];
            float[] pcmAng = block.pcm[mappingInfo.couplingAng[channelsInBundle]];
            submap = 0;
            while (submap < blockSize / 2) {
                float mag = pcmMag[submap];
                float ang = pcmAng[submap];
                if (mag > 0.0f) {
                    if (ang > 0.0f) {
                        pcmMag[submap] = mag;
                        pcmAng[submap] = mag - ang;
                    } else {
                        pcmAng[submap] = mag;
                        pcmMag[submap] = mag + ang;
                    }
                } else if (ang > 0.0f) {
                    pcmMag[submap] = mag;
                    pcmAng[submap] = mag + ang;
                } else {
                    pcmAng[submap] = mag;
                    pcmMag[submap] = mag - ang;
                }
                ++submap;
            }
            --channelsInBundle;
        }
        int floorChannel = 0;
        while (floorChannel < vorbisInfo.channels) {
            float[] floorPcm = block.pcm[floorChannel];
            submap = mappingInfo.chMuxList[floorChannel];
            vorbisMappingLook.floorFuncs[submap].inverse2(block, vorbisMappingLook.floorLook[submap], this.floorMemo[floorChannel], floorPcm);
            ++floorChannel;
        }
        int mdctChannel = 0;
        while (mdctChannel < vorbisInfo.channels) {
            float[] mdctPcm = block.pcm[mdctChannel];
            ((VorbisMdct)dspState.transforms[block.currentWindow][0]).backward(mdctPcm, mdctPcm);
            ++mdctChannel;
        }
        int windowChannel = 0;
        while (windowChannel < vorbisInfo.channels) {
            float[] outPcm = block.pcm[windowChannel];
            if (this.nonzero[windowChannel] != 0) {
                for (int j = 0; j < blockSize; ++j) {
                    outPcm[j] *= floatArray[j];
                }
            } else {
                for (int j = 0; j < blockSize; ++j) {
                    outPcm[j] = 0.0f;
                }
            }
            ++windowChannel;
        }
        return 0;
    }

    private static int ilog2(int value) {
        int bits = 0;
        while (value > 1) {
            ++bits;
            value >>>= 1;
        }
        return bits;
    }

    static final class VorbisMappingLook {
        VorbisModeInfo mode;
        VorbisMappingInfo mapInfo;
        Object[] timeLook;
        Object[] floorLook;
        Object[] residueLook;
        VorbisTimeFunc[] timeFuncs;
        VorbisFloorFunc[] floorFuncs;
        VorbisResidueFunc[] residueFuncs;
        int channels;
    }
}
