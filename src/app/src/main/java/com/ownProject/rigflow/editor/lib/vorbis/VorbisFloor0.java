package com.ownProject.rigflow.editor.lib.vorbis;
import com.ownProject.rigflow.editor.backend.VorbisBlock;

final class VorbisFloor0 extends VorbisFloorFunc {

     Object unpack(VorbisInfo vorbisInfo, AudioByteUtils buffer) {
        Info info = new Info();
        info.order = buffer.readBits(8);
        info.rate = buffer.readBits(16);
        info.barkMap = buffer.readBits(16);
        info.ampBits = buffer.readBits(6);
        info.ampDb = buffer.readBits(8);
        info.numBooks = buffer.readBits(4) + 1;
        if (info.order < 1 || info.rate < 1 || info.barkMap < 1 || info.numBooks < 1) {
            return null;
        }
        int bookIndex = 0;
        while (bookIndex < info.numBooks) {
            info.books[bookIndex] = buffer.readBits(8);
            if (info.books[bookIndex] < 0 || info.books[bookIndex] >= vorbisInfo.books) {
                return null;
            }
            ++bookIndex;
        }
        return info;
    }

     Object look(VorbisDspState dspState, VorbisModeInfo mode, Object floorInfo) {
        VorbisInfo vorbisInfo = dspState.info;
        Info vorbisFloor0Info = (Info)floorInfo;
        Look look = new Look();
        look.order = vorbisFloor0Info.order;
        look.curveSize = vorbisInfo.blockSizes[mode.blockFlag] / 2;
        look.barkMapSize = vorbisFloor0Info.barkMap;
        look.owner = vorbisFloor0Info;
        int order = look.order;
        int mapped = look.barkMapSize;
        VorbisLpc lpc = look.lpcLook;
        lpc.mappedSize = mapped;
        lpc.order = order;
        VorbisRealFft fft = lpc.fft;
        fft.size = mapped <<= 1;
        fft.trigCache = new float[3 * mapped];
        fft.splitCache = new int[32];
        float[] trigCache = fft.trigCache;
        int[] splitCache = fft.splitCache;
        int size = mapped;
        if (size != 1) {
            int ntry = 0;
            int j = -1;
            int nl = size;
            int nf = 0;
            int state = 101;
            factorLoop: while (true) {
                switch (state) {
                    case 101:
                        ntry = ++j < 4 ? VorbisRealFft.tryFactors[j] : (ntry += 2);
                    case 104:
                        int nq = nl / ntry;
                        int nr = nl - ntry * nq;
                        if (nr != 0) {
                            state = 101;
                            break;
                        }
                        splitCache[++nf + 1] = ntry;
                        nl = nq;
                        if (ntry != 2) {
                            state = 107;
                            break;
                        }
                        if (nf == 1) {
                            state = 107;
                            break;
                        }
                        int i = 1;
                        while (i < nf) {
                            int ib = nf - i + 1;
                            splitCache[ib + 1] = splitCache[ib];
                            ++i;
                        }
                        splitCache[2] = 2;
                    case 107:
                        if (nl != 1) {
                            state = 104;
                            break;
                        }
                        splitCache[0] = size;
                        splitCache[1] = nf;
                        float argh = VorbisRealFft.twoPi / size;
                        int trigStart = 0;
                        int nfm1 = nf - 1;
                        int l1 = 1;
                        if (nfm1 == 0) break factorLoop;
                        nf = 0;
                        factorPassLoop: while (nf < nfm1) {
                            int ip = splitCache[nf + 2];
                            int ld = 0;
                            int l2 = l1 * ip;
                            int ido = size / l2;
                            int ipm = ip - 1;
                            j = 0;
                            while (true) {
                                if (j >= ipm) {
                                    l1 = l2;
                                    ++nf;
                                    continue factorPassLoop;
                                }
                                int waIndex = trigStart;
                                float argld = (ld += l1) * argh;
                                float fi = 0.0f;
                                int ii = 2;
                                while (true) {
                                    if (ii >= ido) {
                                        trigStart += ido;
                                        ++j;
                                        break;
                                    }
                                    float arg = (fi += 1.0f) * argld;
                                    trigCache[size + waIndex++] = (float)Math.cos(arg);
                                    trigCache[size + waIndex++] = (float)Math.sin(arg);
                                    ii += 2;
                                }

                            }
                        }
                        break factorLoop;
                }
            }
        }
        float scale = look.barkMapSize / VorbisFloor0.toBark((float)(vorbisFloor0Info.rate / 2.0));
        look.linearMap = new int[look.curveSize];
        int linearIndex = 0;
        while (linearIndex < look.curveSize) {
            int barkValue = (int)Math.floor(VorbisFloor0.toBark((float)(vorbisFloor0Info.rate / 2.0 / look.curveSize * linearIndex)) * scale);
            if (barkValue >= look.barkMapSize) {
                barkValue = look.barkMapSize;
            }
            look.linearMap[linearIndex] = barkValue;
            ++linearIndex;
        }
        return look;
    }

    private static float toBark(float frequency) {
        return (float)(13.1 * Math.atan(7.4E-4 * frequency) + 2.24 * Math.atan((frequency * frequency) * 1.85E-8) + 1.0E-4 * frequency);
    }

     void freeInfo(Object info) {
    }

     Object inverse1(VorbisBlock block, Object look, Object memo) {
        Look vorbisFloor0Look = (Look)look;
        Info info = vorbisFloor0Look.owner;
        float[] lsp = null;
        if (memo instanceof float[]) {
            lsp = (float[])memo;
        }
        int ampRaw = block.bitReader.readBits(info.ampBits);
        if (ampRaw > 0) {
            int maxAmp = (1 << info.ampBits) - 1;
            float amp = (float)ampRaw / (float)maxAmp * info.ampDb;
            AudioByteUtils buffer = block.bitReader;
            int numBooks = info.numBooks;
            int bits = 0;
            while (numBooks != 0) {
                ++bits;
                numBooks >>>= 1;
            }
            int bookNum = buffer.readBits(bits);
            if (bookNum != -1 && bookNum < info.numBooks) {
                VorbisCodeBook vorbisCodeBook = block.dspState.fullBooks[info.books[bookNum]];
                float last = 0.0f;
                int j;
                if (lsp == null || lsp.length < vorbisFloor0Look.order + 1) {
                    lsp = new float[vorbisFloor0Look.order + 1];
                } else {
                    j = 0;
                    while (j < lsp.length) {
                        lsp[j] = 0.0f;
                        ++j;
                    }
                }
                j = 0;
                while (j < vorbisFloor0Look.order) {
                    int dim = vorbisCodeBook.dimensions;
                    AudioByteUtils bookBuffer = block.bitReader;
                    int offset = j;
                    float[] target = lsp;
                    int i = 0;
                    while (i < dim) {
                        int entry = vorbisCodeBook.decode(bookBuffer);
                        if (entry == -1) {
                            return null;
                        }
                        int entryOffset = entry * vorbisCodeBook.dimensions;
                        entry = 0;
                        while (entry < vorbisCodeBook.dimensions) {
                            target[offset + i++] = vorbisCodeBook.valueList[entryOffset + entry++];
                        }
                    }
                    j += vorbisCodeBook.dimensions;
                }
                int pos = 0;
                while (pos < vorbisFloor0Look.order) {
                    j = 0;
                    while (j < vorbisCodeBook.dimensions) {
                        int slot = pos++;
                        lsp[slot] = lsp[slot] + last;
                        ++j;
                    }
                    last = lsp[pos - 1];
                }
                lsp[vorbisFloor0Look.order] = amp;
                return lsp;
            }
        }
        return null;
    }

     int inverse2(VorbisBlock block, Object lookState, Object memo, float[] out) {
        Look look = (Look)lookState;
        Info owner = look.owner;
        if (memo != null) {
            float[] lspValues = (float[])memo;
            float amp = lspValues[look.order];
            float ampOffset = owner.ampDb;
            int order = look.order;
            int i = look.barkMapSize;
            int curveSize = look.curveSize;
            int[] linearMap = look.linearMap;
            float wdel = (float)Math.PI / (float)i;
            i = 0;
            while (i < order) {
                lspValues[i] = VorbisLookupTables.cosLook(lspValues[i]);
                ++i;
            }
            int evenOrder = order / 2 << 1;
            i = 0;
            while (i < curveSize) {
                int mapIndex = linearMap[i];
                float p = 0.70710677f;
                float q = 0.70710677f;
                float w = VorbisLookupTables.cosLook(wdel * mapIndex);
                for (int j = 0; j < evenOrder; j += 2) {
                    q *= lspValues[j] - w;
                    p *= lspValues[j + 1] - w;
                }
                if ((order & 1) != 0) {
                    q *= lspValues[order - 1] - w;
                    q *= q;
                    p *= p * (1.0f - w * w);
                } else {
                    q *= q * (w + 1.0f);
                    p *= p * (1.0f - w);
                }
                q = p + q;
                int hx = Float.floatToIntBits(q);
                int ix = Integer.MAX_VALUE & hx;
                int qExp = 0;
                if (ix < 2139095040 && ix != 0) {
                    if (ix < 0x800000) {
                        q = (float)(q * 3.3554432E7);
                        hx = Float.floatToIntBits(q);
                        ix = Integer.MAX_VALUE & hx;
                        qExp = -25;
                    }
                    qExp += (ix >>> 23) - 126;
                    hx = hx & 0x807FFFFF | 0x3F000000;
                    q = Float.intBitsToFloat(hx);
                }
                q = VorbisLookupTables.fromDbLook(amp * VorbisLookupTables.invSqLook(q) * VorbisLookupTables.invSq2ExpLook(qExp + order) - ampOffset);
                do {
                    out[i++] *= q;
                } while (i < curveSize && linearMap[i] == mapIndex);
            }
            return 1;
        }
        int index = 0;
        while (index < look.curveSize) {
            out[index] = 0.0f;
            ++index;
        }
        return 0;
    }

    static final class Look {
        int curveSize;
        int barkMapSize;
        int order;
        int[] linearMap;
        Info owner;
        VorbisLpc lpcLook = new VorbisLpc();
    }

    static final class Info {
        int order;
        int rate;
        int barkMap;
        int ampBits;
        int ampDb;
        int numBooks;
        int[] books = new int[16];
    }
}
