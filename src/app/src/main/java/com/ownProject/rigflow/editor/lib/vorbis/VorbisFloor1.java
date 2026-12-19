package com.ownProject.rigflow.editor.lib.vorbis;
import com.ownProject.rigflow.editor.backend.VorbisBlock;

final class VorbisFloor1 extends VorbisFloorFunc {
    private static float[] floorFromDbLookup = new float[]{1.0649863E-7f, 1.1341951E-7f, 1.2079015E-7f, 1.2863978E-7f, 1.369995E-7f, 1.459025E-7f, 1.5538409E-7f, 1.6548181E-7f, 1.7623574E-7f, 1.8768856E-7f, 1.998856E-7f, 2.128753E-7f, 2.2670913E-7f, 2.4144197E-7f, 2.5713223E-7f, 2.7384212E-7f, 2.9163792E-7f, 3.1059022E-7f, 3.307741E-7f, 3.5226967E-7f, 3.7516213E-7f, 3.995423E-7f, 4.255068E-7f, 4.5315863E-7f, 4.8260745E-7f, 5.1397E-7f, 5.4737063E-7f, 5.829419E-7f, 6.208247E-7f, 6.611694E-7f, 7.041359E-7f, 7.4989464E-7f, 7.98627E-7f, 8.505263E-7f, 9.057983E-7f, 9.646621E-7f, 1.0273513E-6f, 1.0941144E-6f, 1.1652161E-6f, 1.2409384E-6f, 1.3215816E-6f, 1.4074654E-6f, 1.4989305E-6f, 1.5963394E-6f, 1.7000785E-6f, 1.8105592E-6f, 1.9282195E-6f, 2.053526E-6f, 2.1869757E-6f, 2.3290977E-6f, 2.4804558E-6f, 2.6416496E-6f, 2.813319E-6f, 2.9961443E-6f, 3.1908505E-6f, 3.39821E-6f, 3.619045E-6f, 3.8542307E-6f, 4.1047006E-6f, 4.371447E-6f, 4.6555283E-6f, 4.958071E-6f, 5.280274E-6f, 5.623416E-6f, 5.988857E-6f, 6.3780467E-6f, 6.7925284E-6f, 7.2339453E-6f, 7.704048E-6f, 8.2047E-6f, 8.737888E-6f, 9.305725E-6f, 9.910464E-6f, 1.0554501E-5f, 1.1240392E-5f, 1.1970856E-5f, 1.2748789E-5f, 1.3577278E-5f, 1.4459606E-5f, 1.5399271E-5f, 1.6400005E-5f, 1.7465769E-5f, 1.8600793E-5f, 1.9809577E-5f, 2.1096914E-5f, 2.2467912E-5f, 2.3928002E-5f, 2.5482977E-5f, 2.7139005E-5f, 2.890265E-5f, 3.078091E-5f, 3.2781227E-5f, 3.4911533E-5f, 3.718028E-5f, 3.9596467E-5f, 4.2169668E-5f, 4.491009E-5f, 4.7828602E-5f, 5.0936775E-5f, 5.424693E-5f, 5.7772202E-5f, 6.152657E-5f, 6.552491E-5f, 6.9783084E-5f, 7.4317984E-5f, 7.914758E-5f, 8.429104E-5f, 8.976875E-5f, 9.560242E-5f, 1.0181521E-4f, 1.0843174E-4f, 1.1547824E-4f, 1.2298267E-4f, 1.3097477E-4f, 1.3948625E-4f, 1.4855085E-4f, 1.5820454E-4f, 1.6848555E-4f, 1.7943469E-4f, 1.9109536E-4f, 2.0351382E-4f, 2.167393E-4f, 2.3082423E-4f, 2.4582449E-4f, 2.6179955E-4f, 2.7881275E-4f, 2.9693157E-4f, 3.1622787E-4f, 3.3677815E-4f, 3.5866388E-4f, 3.8197188E-4f, 4.0679457E-4f, 4.3323037E-4f, 4.613841E-4f, 4.913675E-4f, 5.2329927E-4f, 5.573062E-4f, 5.935231E-4f, 6.320936E-4f, 6.731706E-4f, 7.16917E-4f, 7.635063E-4f, 8.1312325E-4f, 8.6596457E-4f, 9.2223985E-4f, 9.821722E-4f, 0.0010459992f, 0.0011139743f, 0.0011863665f, 0.0012634633f, 0.0013455702f, 0.0014330129f, 0.0015261382f, 0.0016253153f, 0.0017309374f, 0.0018434235f, 0.0019632196f, 0.0020908006f, 0.0022266726f, 0.0023713743f, 0.0025254795f, 0.0026895993f, 0.0028643848f, 0.0030505287f, 0.003248769f, 0.0034598925f, 0.0036847359f, 0.0039241905f, 0.0041792067f, 0.004450795f, 0.004740033f, 0.005048067f, 0.0053761187f, 0.005725489f, 0.0060975635f, 0.0064938175f, 0.0069158226f, 0.0073652514f, 0.007843887f, 0.008353627f, 0.008896492f, 0.009474637f, 0.010090352f, 0.01074608f, 0.011444421f, 0.012188144f, 0.012980198f, 0.013823725f, 0.014722068f, 0.015678791f, 0.016697686f, 0.017782796f, 0.018938422f, 0.020169148f, 0.021479854f, 0.022875736f, 0.02436233f, 0.025945531f, 0.027631618f, 0.029427277f, 0.031339627f, 0.03337625f, 0.035545226f, 0.037855156f, 0.0403152f, 0.042935107f, 0.045725275f, 0.048696756f, 0.05186135f, 0.05523159f, 0.05882085f, 0.062643364f, 0.06671428f, 0.07104975f, 0.075666964f, 0.08058423f, 0.08582105f, 0.09139818f, 0.097337745f, 0.1036633f, 0.11039993f, 0.11757434f, 0.12521498f, 0.13335215f, 0.14201812f, 0.15124726f, 0.16107617f, 0.1715438f, 0.18269168f, 0.19456401f, 0.20720787f, 0.22067343f, 0.23501402f, 0.25028655f, 0.26655158f, 0.28387362f, 0.3023213f, 0.32196787f, 0.34289113f, 0.36517414f, 0.3889052f, 0.41417846f, 0.44109413f, 0.4697589f, 0.50028646f, 0.53279793f, 0.5674221f, 0.6042964f, 0.64356697f, 0.6853896f, 0.72993004f, 0.777365f, 0.8278826f, 0.88168305f, 0.9389798f, 1.0f};

     Object unpack(VorbisInfo vorbisInfo, AudioByteUtils buffer) {
        int count = 0;
        int maxClass = -1;
        Info info = new Info();
        info.partitions = buffer.readBits(5);
        int j = 0;
        while (j < info.partitions) {
            info.partitionClass[j] = buffer.readBits(4);
            if (maxClass < info.partitionClass[j]) {
                maxClass = info.partitionClass[j];
            }
            ++j;
        }
        j = 0;
        int k;
        while (j < maxClass + 1) {
            info.classDim[j] = buffer.readBits(3) + 1;
            info.classSubs[j] = buffer.readBits(2);
            if (info.classSubs[j] < 0) {
                info.free();
                return null;
            }
            if (info.classSubs[j] != 0) {
                info.classBook[j] = buffer.readBits(8);
            }
            if (info.classBook[j] < 0 || info.classBook[j] >= vorbisInfo.books) {
                info.free();
                return null;
            }
            k = 0;
            while (k < 1 << info.classSubs[j]) {
                info.classSubBook[j][k] = buffer.readBits(8) - 1;
                if (info.classSubBook[j][k] < -1 || info.classSubBook[j][k] >= vorbisInfo.books) {
                    info.free();
                    return null;
                }
                ++k;
            }
            ++j;
        }
        info.mult = buffer.readBits(2) + 1;
        int rangeBits = buffer.readBits(4);
        k = 0;
        maxClass = 0;
        while (k < info.partitions) {
            count += info.classDim[info.partitionClass[k]];
            while (maxClass < count) {
                int post = buffer.readBits(rangeBits);
                info.postList[maxClass + 2] = post;
                j = post;
                if (post < 0 || j >= 1 << rangeBits) {
                    info.free();
                    return null;
                }
                ++maxClass;
            }
            ++k;
        }
        info.postList[0] = 0;
        info.postList[1] = 1 << rangeBits;
        return info;
    }

     Object look(VorbisDspState dspState, VorbisModeInfo mode, Object floorInfo) {
        int postCount = 0;
        int[] indices = new int[65];
        Info vorbisFloor1Info = (Info)floorInfo;
        Look look = new Look();
        look.owner = vorbisFloor1Info;
        look.rangeSize = vorbisFloor1Info.postList[1];
        for (int i = 0; i < vorbisFloor1Info.partitions; ++i) {
            postCount += vorbisFloor1Info.classDim[vorbisFloor1Info.partitionClass[i]];
        }
        look.posts = postCount += 2;
        for (int i = 0; i < postCount; ++i) {
            indices[i] = i;
        }
        for (int i = 0; i < postCount - 1; ++i) {
            for (int j = i; j < postCount; ++j) {
                if (vorbisFloor1Info.postList[indices[i]] > vorbisFloor1Info.postList[indices[j]]) {
                    int swap = indices[j];
                    indices[j] = indices[i];
                    indices[i] = swap;
                }
            }
        }
        for (int i = 0; i < postCount; ++i) {
            look.forwardIndex[i] = indices[i];
        }
        int post = 0;
        while (post < postCount) {
            look.reverseIndex[look.forwardIndex[post]] = post;
            ++post;
        }
        post = 0;
        while (post < postCount) {
            look.sortedIndex[post] = vorbisFloor1Info.postList[look.forwardIndex[post]];
            ++post;
        }
        switch (vorbisFloor1Info.mult) {
            case 1:
                look.quantQ = 256;
                break;
            case 2:
                look.quantQ = 128;
                break;
            case 3:
                look.quantQ = 86;
                break;
            case 4:
                look.quantQ = 64;
                break;
            default:
                look.quantQ = -1;
        }
        post = 0;
        while (post < postCount - 2) {
            int lo = 0;
            int hi = 1;
            int lx = 0;
            int hx = look.rangeSize;
            int currentX = vorbisFloor1Info.postList[post + 2];
            int neighbor = 0;
            while (neighbor < post + 2) {
                int postX = vorbisFloor1Info.postList[neighbor];
                if (postX > lx && postX < currentX) {
                    lo = neighbor;
                    lx = postX;
                }
                if (postX < hx && postX > currentX) {
                    hi = neighbor;
                    hx = postX;
                }
                ++neighbor;
            }
            look.loNeighbor[post] = lo;
            look.hiNeighbor[post] = hi;
            ++post;
        }
        return look;
    }

     void freeInfo(Object info) {
    }

     Object inverse1(VorbisBlock block, Object look, Object memo) {
        Look vorbisFloor1Look = (Look)look;
        Info info = vorbisFloor1Look.owner;
        VorbisCodeBook[] books = block.dspState.fullBooks;
        if (block.bitReader.readBits(1) == 1) {
            int[] fitValue = null;
            if (memo instanceof int[]) {
                fitValue = (int[])memo;
            }
            if (fitValue == null || fitValue.length < vorbisFloor1Look.posts) {
                fitValue = new int[vorbisFloor1Look.posts];
            } else {
                int i = 0;
                while (i < fitValue.length) {
                    fitValue[i] = 0;
                    ++i;
                }
            }
            fitValue[0] = block.bitReader.readBits(VorbisFloor1.ilog(vorbisFloor1Look.quantQ - 1));
            fitValue[1] = block.bitReader.readBits(VorbisFloor1.ilog(vorbisFloor1Look.quantQ - 1));
            int partition = 0;
            int fitIndex = 2;
            int subBits;
            int classDim;
            int partClass;
            int decoded;
            int classValue;
            int subCount;
            while (partition < info.partitions) {
                partClass = info.partitionClass[partition];
                classDim = info.classDim[partClass];
                subBits = info.classSubs[partClass];
                subCount = 1 << subBits;
                classValue = 0;
                if (subBits != 0 && (classValue = books[info.classBook[partClass]].decode(block.bitReader)) == -1) {
                    return null;
                }
                decoded = 0;
                while (decoded < classDim) {
                    int book = info.classSubBook[partClass][classValue & subCount - 1];
                    classValue >>>= subBits;
                    if (book >= 0) {
                        fitValue[fitIndex + decoded] = books[book].decode(block.bitReader);
                        if (fitValue[fitIndex + decoded] == -1) {
                            return null;
                        }
                    } else {
                        fitValue[fitIndex + decoded] = 0;
                    }
                    ++decoded;
                }
                fitIndex += classDim;
                ++partition;
            }
            partClass = 2;
            while (partClass < vorbisFloor1Look.posts) {
                classDim = info.postList[partClass];
                fitIndex = fitValue[vorbisFloor1Look.hiNeighbor[partClass - 2]];
                int y0 = fitValue[vorbisFloor1Look.loNeighbor[partClass - 2]];
                partition = info.postList[vorbisFloor1Look.hiNeighbor[partClass - 2]];
                int x0 = info.postList[vorbisFloor1Look.loNeighbor[partClass - 2]];
                fitIndex &= Short.MAX_VALUE;
                partition -= x0;
                subBits = Math.abs(fitIndex -= (y0 &= Short.MAX_VALUE));
                x0 = subBits * (classDim - x0);
                x0 /= partition; // render_point: off = err / adx for both slopes (the recovery divided only for dy >= 0)
                classDim = fitIndex < 0 ? y0 - x0 : y0 + x0;
                subBits = vorbisFloor1Look.quantQ - classDim;
                subCount = classDim;
                classValue = (subBits < subCount ? subBits : subCount) << 1;
                decoded = fitValue[partClass];
                if (decoded != 0) {
                    decoded = decoded >= classValue ? (subBits > subCount ? (decoded -= subCount) : -1 - (decoded - subBits)) : ((decoded & 1) != 0 ? -(decoded + 1 >>> 1) : (decoded >>= 1));
                    fitValue[partClass] = decoded + classDim;
                    int loIndex = vorbisFloor1Look.loNeighbor[partClass - 2];
                    fitValue[loIndex] = fitValue[loIndex] & Short.MAX_VALUE;
                    int hiIndex = vorbisFloor1Look.hiNeighbor[partClass - 2];
                    fitValue[hiIndex] = fitValue[hiIndex] & Short.MAX_VALUE;
                } else {
                    fitValue[partClass] = classDim | 0x8000;
                }
                ++partClass;
            }
            return fitValue;
        }
        return null;
    }

     int inverse2(VorbisBlock block, Object look, Object memo, float[] out) {
        Look vorbisFloor1Look = (Look)look;
        Info info = vorbisFloor1Look.owner;
        int halfBlock = block.dspState.info.blockSizes[block.mode] / 2;
        if (memo != null) {
            int[] intArray = (int[])memo;
            int hx = 0;
            int lx = 0;
            int ly = intArray[0] * info.mult;
            int j = 1;
            int y;
            while (j < vorbisFloor1Look.posts) {
                y = vorbisFloor1Look.forwardIndex[j];
                int hy = intArray[y] & Short.MAX_VALUE;
                if (hy == intArray[y]) {
                    hx = info.postList[y];
                    int dy = hy *= info.mult;
                    y = ly;
                    ly = hx;
                    int adx = ly - lx;
                    int ady = Math.abs(dy -= y);
                    int base = dy / adx;
                    dy = dy < 0 ? base - 1 : base + 1;
                    int err = 0;
                    ady -= Math.abs(base * adx);
                    int pos = lx;
                    out[pos] = out[pos] * floorFromDbLookup[y];
                    while (++lx < ly) {
                        if ((err += ady) >= adx) {
                            err -= adx;
                            y += dy;
                        } else {
                            y += base;
                        }
                        int nextPos = lx;
                        out[nextPos] = out[nextPos] * floorFromDbLookup[y];
                    }
                    lx = hx;
                    ly = hy;
                }
                ++j;
            }
            y = hx;
            while (y < halfBlock) {
                int sample = y;
                out[sample] = out[sample] * out[y - 1];
                ++y;
            }
            return 1;
        }
        int i = 0;
        while (i < halfBlock) {
            out[i] = 0.0f;
            ++i;
        }
        return 0;
    }

    private static int ilog(int value) {
        int bits = 0;
        while (value != 0) {
            ++bits;
            value >>>= 1;
        }
        return bits;
    }

    static final class Look {
        int[] sortedIndex = new int[65];
        int[] forwardIndex = new int[65];
        int[] reverseIndex = new int[65];
        int[] hiNeighbor = new int[63];
        int[] loNeighbor = new int[63];
        int posts;
        int rangeSize;
        int quantQ;
        Info owner;
    }

    static final class Info {
        int partitions;
        int[] partitionClass = new int[31];
        int[] classDim = new int[16];
        int[] classSubs = new int[16];
        int[] classBook = new int[16];
        int[][] classSubBook = new int[16][];
        int mult;
        int[] postList = new int[65];

        Info() {
            int i = 0;
            while (i < this.classSubBook.length) {
                this.classSubBook[i] = new int[8];
                ++i;
            }
        }

         void free() {
            this.partitionClass = null;
            this.classDim = null;
            this.classSubs = null;
            this.classBook = null;
            this.classSubBook = null;
            this.postList = null;
        }
    }
}
