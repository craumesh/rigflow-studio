package com.ownProject.rigflow.editor.lib.kryo;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.utils.SparseFloatArray;
import com.ownProject.rigflow.editor.utils.SparseFloatBlock;

/** Kryo serializer for SparseFloatArray. */
public final class KryoSparseFloatArraySerializer extends KryoSerializer<SparseFloatArray> {
    @Override
    public void write(Kryo kryo, KryoOutput kryoOutput, SparseFloatArray sparseFloatArray) {
        int remaining = sparseFloatArray.size;
        kryoOutput.writeVarInt(remaining, true);
        if (remaining == 0) {
            return;
        }
        int blockCount = sparseFloatArray.blocks.size;
        kryoOutput.writeVarInt(blockCount, true);
        Object[] blocks = sparseFloatArray.blocks.items;
        int blockIndex = 0;
        while (blockIndex < blockCount) {
            SparseFloatBlock block = (SparseFloatBlock)blocks[blockIndex];
            if (block == null) {
                kryoOutput.writeLowByte(0);
            } else {
                kryoOutput.writeLowByte(block.nonZeroCount);
                int valueCount = Math.min(remaining, 128);
                float[] values = block.values;
                for (int j = 0; j < valueCount; ++j) {
                    kryoOutput.writeFloat(values[j]);
                }
            }
            ++blockIndex;
            remaining -= 128;
        }
    }

    @Override
    public SparseFloatArray readObject(Kryo kryo, KryoInput kryoInput, Class type) {
        SparseFloatArray array = new SparseFloatArray();
        kryo.reference(array);
        int remaining;
        array.size = remaining = kryoInput.readVarInt(true);
        if (remaining > 0) {
            if (ProjectIO.loadVersion() < 15) {
                remaining = Integer.MAX_VALUE;
            }
            int blockCount = kryoInput.readVarInt(true);
            Array<SparseFloatBlock> blocks = array.blocks;
            blocks.setSize(blockCount);
            int blockIndex = 0;
            while (blockIndex < blockCount) {
                int blockKey = kryoInput.readByteUnsigned();
                if (blockKey != 0) {
                    SparseFloatBlock block = new SparseFloatBlock();
                    block.nonZeroCount = blockKey;
                    blocks.set(blockIndex, block);
                    blockKey = Math.min(remaining, 128);
                    float[] values = block.values;
                    for (int j = 0; j < blockKey; ++j) {
                        values[j] = kryoInput.readFloat();
                    }
                }
                ++blockIndex;
                remaining -= 128;
            }
        }
        return array;
    }
}

