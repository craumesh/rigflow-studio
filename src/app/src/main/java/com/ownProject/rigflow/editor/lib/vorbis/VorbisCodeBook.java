package com.ownProject.rigflow.editor.lib.vorbis;

public final class VorbisCodeBook {
    public int dimensions;
    public int entries;
    public VorbisStaticCodeBook staticBook = new VorbisStaticCodeBook();
    public float[] valueList;
    public VorbisCodeBookDecodeAux decodeTree;
    private int[] entryOffsets = new int[15];

    synchronized int decodeVsAdd(float[] target, int offset, AudioByteUtils bitReader, int samples) {
        if (this.entryOffsets.length < (samples /= this.dimensions)) {
            this.entryOffsets = new int[samples];
        }
        int component = 0;
        int entry;
        while (component < samples) {
            entry = this.decode(bitReader);
            if (entry == -1) {
                return -1;
            }
            this.entryOffsets[component] = entry * this.dimensions;
            ++component;
        }
        component = 0;
        entry = 0;
        while (component < this.dimensions) {
            int step = 0;
            while (step < samples) {
                int targetIndex = offset + entry + step;
                target[targetIndex] = target[targetIndex] + this.valueList[this.entryOffsets[step] + component];
                ++step;
            }
            ++component;
            entry += samples;
        }
        return 0;
    }

     int decode(AudioByteUtils bitReader) {
        int ptr = 0;
        VorbisCodeBookDecodeAux tree = this.decodeTree;
        int lookup = bitReader.look(tree.tableBits);
        if (lookup >= 0) {
            ptr = tree.table[lookup];
            bitReader.advance(tree.tableLengths[lookup]);
            if (ptr <= 0) {
                return -ptr;
            }
        }
        do {
            switch (bitReader.readBit()) {
                case 0:
                    ptr = tree.leftBranches[ptr];
                    break;
                case 1:
                    ptr = tree.rightBranches[ptr];
                    break;
                default:
                    return -1;
            }
        } while (ptr > 0);
        return -ptr;
    }
}

