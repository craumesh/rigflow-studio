package com.ownProject.rigflow.editor.lib.vorbis;
import com.ownProject.rigflow.editor.backend.VorbisBlock;

class VorbisResidue0 extends VorbisResidueFunc {
    private static int[][][] partWordCache = new int[2][][];

    final Object unpack(VorbisInfo vorbisInfo, AudioByteUtils buffer) {
        int acc = 0;
        VorbisResidueInfo info = new VorbisResidueInfo();
        info.begin = buffer.readBits(24);
        info.end = buffer.readBits(24);
        info.grouping = buffer.readBits(24) + 1;
        info.partitions = buffer.readBits(6) + 1;
        info.groupBook = buffer.readBits(8);
        int partition = 0;
        int cascade;
        while (partition < info.partitions) {
            cascade = buffer.readBits(3);
            if (buffer.readBits(1) != 0) {
                cascade |= buffer.readBits(5) << 3;
            }
            info.secondStages[partition] = cascade;
            int prevAcc = acc;
            acc = cascade;
            cascade = 0;
            while (acc != 0) {
                cascade += acc & 1;
                acc >>>= 1;
            }
            acc = prevAcc + cascade;
            ++partition;
        }
        cascade = 0;
        while (cascade < acc) {
            info.bookList[cascade] = buffer.readBits(8);
            ++cascade;
        }
        if (info.groupBook >= vorbisInfo.books) {
            return null;
        }
        int bookIndex = 0;
        while (bookIndex < acc) {
            if (info.bookList[bookIndex] >= vorbisInfo.books) {
                return null;
            }
            ++bookIndex;
        }
        return info;
    }

    final Object look(VorbisDspState dspState, VorbisModeInfo mode, Object residueInfo) {
        VorbisResidueInfo vorbisResidueInfo = (VorbisResidueInfo)residueInfo;
        VorbisResidueLook look = new VorbisResidueLook();
        int acc = 0;
        int maxStage = 0;
        look.owner = vorbisResidueInfo;
        look.mapping = mode.mapping;
        look.parts = vorbisResidueInfo.partitions;
        look.fullBooks = dspState.fullBooks;
        look.phraseBook = dspState.fullBooks[vorbisResidueInfo.groupBook];
        int dim = look.phraseBook.dimensions;
        look.partBooks = new int[look.parts][];
        int j = 0;
        int stages;
        int k;
        while (j < look.parts) {
            stages = vorbisResidueInfo.secondStages[j];
            k = 0;
            while (stages != 0) {
                ++k;
                stages >>>= 1;
            }
            stages = k;
            if (stages != 0) {
                if (stages > maxStage) {
                    maxStage = stages;
                }
                look.partBooks[j] = new int[stages];
                k = 0;
                while (k < stages) {
                    if ((vorbisResidueInfo.secondStages[j] & 1 << k) != 0) {
                        look.partBooks[j][k] = vorbisResidueInfo.bookList[acc++];
                    }
                    ++k;
                }
            }
            ++j;
        }
        look.partVals = (int)Math.rint(Math.pow(look.parts, dim));
        look.stages = maxStage;
        look.decodeMap = new int[look.partVals][];
        stages = 0;
        while (stages < look.partVals) {
            k = stages;
            j = look.partVals / look.parts;
            look.decodeMap[stages] = new int[dim];
            int dimIndex = 0;
            while (dimIndex < dim) {
                acc = k / j;
                k -= acc * j;
                j /= look.parts;
                look.decodeMap[stages][dimIndex] = acc;
                ++dimIndex;
            }
            ++stages;
        }
        return look;
    }

    final void freeInfo(Object info) {
    }

    static synchronized int inverse01(VorbisBlock block, Object lookState, float[][] vectors, int channels, int decodePart) {
        VorbisResidueLook look = (VorbisResidueLook)lookState;
        VorbisResidueInfo info = look.owner;
        int samplesPerPartition = info.grouping;
        int partitionsPerWord = look.phraseBook.dimensions;
        int partition = info.end - info.begin;
        int partVals = partition / samplesPerPartition;
        partition = (partVals + partitionsPerWord - 1) / partitionsPerWord;
        int ch;
        if (partWordCache.length < channels) {
            partWordCache = new int[channels][][];
            ch = 0;
            while (ch < channels) {
                VorbisResidue0.partWordCache[ch] = new int[partition][];
                ++ch;
            }
        } else {
            ch = 0;
            while (ch < channels) {
                if (partWordCache[ch] == null || partWordCache[ch].length < partition) {
                    VorbisResidue0.partWordCache[ch] = new int[partition][];
                }
                ++ch;
            }
        }
        int stage = 0;
        while (stage < look.stages) {
            partition = 0;
            int word = 0;
            while (partition < partVals) {
                if (stage == 0) {
                    ch = 0;
                    while (ch < channels) {
                        int entry = look.phraseBook.decode(block.bitReader);
                        if (entry == -1) {
                            return 0;
                        }
                        VorbisResidue0.partWordCache[ch][word] = look.decodeMap[entry];
                        if (partWordCache[ch][word] == null) {
                            return 0;
                        }
                        ++ch;
                    }
                }
                int k = 0;
                while (k < partitionsPerWord && partition < partVals) {
                    ch = 0;
                    while (ch < channels) {
                        int offset = info.begin + partition * samplesPerPartition;
                        VorbisCodeBook stageBook;
                        if ((info.secondStages[partWordCache[ch][word][k]] & 1 << stage) != 0 && (stageBook = look.fullBooks[look.partBooks[partWordCache[ch][word][k]][stage]]) != null) {
                            if (decodePart == 0) {
                                if (stageBook.decodeVsAdd(vectors[ch], offset, block.bitReader, samplesPerPartition) == -1) {
                                    return 0;
                                }
                            } else if (decodePart == 1) {
                                AudioByteUtils buffer = block.bitReader;
                                float[] vec = vectors[ch];
                                if (stageBook.dimensions > 8) {
                                    for (int sampleIndex = 0; sampleIndex < samplesPerPartition;) {
                                        int decoded = stageBook.decode(buffer);
                                        if (decoded == -1) {
                                            return 0;
                                        }
                                        int entryOffset = decoded * stageBook.dimensions;
                                        for (int dim = 0; dim < stageBook.dimensions;) {
                                            vec[offset + sampleIndex++] += stageBook.valueList[entryOffset + dim++];
                                        }
                                    }
                                } else {
                                    for (int sampleIndex = 0; sampleIndex < samplesPerPartition;) {
                                        int decoded = stageBook.decode(buffer);
                                        if (decoded == -1) {
                                            return 0;
                                        }
                                        int entryOffset = decoded * stageBook.dimensions;
                                        int dim = 0;
                                        switch (stageBook.dimensions) {
                                            case 8:
                                                vec[offset + sampleIndex++] += stageBook.valueList[entryOffset + dim++];
                                            case 7:
                                                vec[offset + sampleIndex++] += stageBook.valueList[entryOffset + dim++];
                                            case 6:
                                                vec[offset + sampleIndex++] += stageBook.valueList[entryOffset + dim++];
                                            case 5:
                                                vec[offset + sampleIndex++] += stageBook.valueList[entryOffset + dim++];
                                            case 4:
                                                vec[offset + sampleIndex++] += stageBook.valueList[entryOffset + dim++];
                                            case 3:
                                                vec[offset + sampleIndex++] += stageBook.valueList[entryOffset + dim++];
                                            case 2:
                                                vec[offset + sampleIndex++] += stageBook.valueList[entryOffset + dim++];
                                            case 1:
                                                vec[offset + sampleIndex++] += stageBook.valueList[entryOffset + dim++];
                                        }
                                    }
                                }
                            }
                        }
                        ++ch;
                    }
                    ++k;
                    ++partition;
                }
                ++word;
            }
            ++stage;
        }
        return 0;
    }

    static int inverse2(VorbisBlock block, Object lookState, float[][] vectors, int channels) {
        VorbisResidueLook look = (VorbisResidueLook)lookState;
        VorbisResidueInfo info = look.owner;
        int samplesPerPartition = info.grouping;
        int partitionsPerWord = look.phraseBook.dimensions;
        int partition = info.end - info.begin;
        int partVals = partition / samplesPerPartition;
        partition = (partVals + partitionsPerWord - 1) / partitionsPerWord;
        int[][] partWord = new int[partition][];
        int stage = 0;
        while (stage < look.stages) {
            partition = 0;
            int word = 0;
            while (partition < partVals) {
                int offset;
                if (stage == 0) {
                    offset = look.phraseBook.decode(block.bitReader);
                    if (offset == -1) {
                        return 0;
                    }
                    partWord[word] = look.decodeMap[offset];
                    if (partWord[word] == null) {
                        return 0;
                    }
                }
                int k = 0;
                while (k < partitionsPerWord && partition < partVals) {
                    offset = info.begin + partition * samplesPerPartition;
                    VorbisCodeBook codeBook;
                    if ((info.secondStages[partWord[word][k]] & 1 << stage) != 0 && (codeBook = look.fullBooks[look.partBooks[partWord[word][k]][stage]]) != null) {
                        AudioByteUtils buffer = block.bitReader;
                        int vectorOffset = offset;
                        int channel = 0;
                        int sampleIndex = vectorOffset / channels;
                        while (sampleIndex < (vectorOffset + samplesPerPartition) / channels) {
                            int decoded = codeBook.decode(buffer);
                            if (decoded == -1) {
                                return 0;
                            }
                            int entryOffset = decoded * codeBook.dimensions;
                            decoded = 0;
                            while (decoded < codeBook.dimensions) {
                                float[] vec = vectors[channel++];
                                int pos = sampleIndex++;
                                vec[pos] = vec[pos] + codeBook.valueList[entryOffset + decoded];
                                if (channel == channels) {
                                    channel = 0;
                                }
                                ++decoded;
                            }
                        }
                    }
                    ++k;
                    ++partition;
                }
                ++word;
            }
            ++stage;
        }
        return 0;
    }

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
            return VorbisResidue0.inverse01(block, look, vectors, used, 0);
        }
        return 0;
    }

    static final class VorbisResidueLook {
        VorbisResidueInfo owner;
        int mapping;
        int parts;
        int stages;
        VorbisCodeBook[] fullBooks;
        VorbisCodeBook phraseBook;
        int[][] partBooks;
        int partVals;
        int[][] decodeMap;
    }
}
