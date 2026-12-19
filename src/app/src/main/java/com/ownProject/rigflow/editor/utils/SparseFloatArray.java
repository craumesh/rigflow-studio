package com.ownProject.rigflow.editor.utils;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.PerformanceProfiler;
import java.util.Arrays;

public class SparseFloatArray {
    public int size;
    public final Array<SparseFloatBlock> blocks = new Array<>();
    public boolean dirty = true;

    public SparseFloatArray() {
    }

    public SparseFloatArray(SparseFloatArray source) {
        this.copyFrom(source);
    }

    public SparseFloatArray(FloatArray floatArray) {
        this.setValues(floatArray);
    }

    public final void incr(int index, float amount) {
        if (index >= this.size) {
            throw new IndexOutOfBoundsException("index can't be >= size: " + index + " >= " + this.size);
        }
        int blockIndex = index / 128;
        if (blockIndex >= this.blocks.size) {
            this.blocks.setSize(blockIndex + 1);
        }
        SparseFloatBlock sparseFloatBlock = this.blocks.get(blockIndex);
        if (sparseFloatBlock == null) {
            if (amount == 0.0f) {
                return;
            }
            sparseFloatBlock = new SparseFloatBlock();
            this.blocks.set(blockIndex, sparseFloatBlock);
            sparseFloatBlock.values[index & 0x7F] = amount;
        } else {
            int offset = index & 0x7F;
            this.setInBlock(blockIndex, sparseFloatBlock, offset, sparseFloatBlock.values[offset] + amount);
        }
        this.dirty = true;
    }

    public final void truncate(int newSize) {
        if (this.size <= newSize) {
            return;
        }
        this.size = newSize;
        this.dirty = true;
        int blockIndex = (newSize - 1) / 128;
        if (blockIndex >= this.blocks.size) {
            return;
        }
        this.blocks.truncate(blockIndex + 1);
        SparseFloatBlock sparseFloatBlock = this.blocks.get(blockIndex);
        if (sparseFloatBlock != null) {
            for (int offset = newSize & 0x7F; offset < 128; ++offset) {
                this.clearInBlock(blockIndex, sparseFloatBlock, offset, true);
            }
        }
        this.trimEmptyBlocks();
    }

    public final FloatArray toFloatArray() {
        return this.copyTo(new FloatArray(this.size), false);
    }

    public final FloatArray copyTo(FloatArray floatArray, boolean clearFirst) {
        int blockIndex = clearFirst ? 1 : 0;
        int blockCount = this.blocks.size;
        float[] values = floatArray.setSize(this.size);
        if (blockIndex != 0) {
            Arrays.fill(values, 0.0f);
        }
        blockIndex = 0;
        int offset = 0;
        while (blockIndex < blockCount) {
            SparseFloatBlock sparseFloatBlock = this.blocks.get(blockIndex);
            if (sparseFloatBlock != null) {
                EditorGlobals.arrayCopy(sparseFloatBlock.values, 0, values, offset, Math.min(128, this.size - offset));
            }
            ++blockIndex;
            offset += 128;
        }
        return floatArray;
    }

    @Override
    public boolean equals(Object obj) {
        return this.epsilonEquals(obj, 1.0E-5f);
    }

    /** Only the size is hashed: {@link #equals(Object)} compares values with a tolerance, so they cannot be part of the hash. */
    @Override
    public int hashCode() {
        return this.size;
    }

    public final boolean epsilonEquals(Object other, float epsilon) {
        if (other == this) {
            return true;
        }
        if (!(other instanceof SparseFloatArray)) {
            return false;
        }
        SparseFloatArray sparseFloatArray = (SparseFloatArray)other;
        if (this.size != sparseFloatArray.size) {
            return false;
        }
        int blockCount = this.blocks.size;
        int otherBlockCount = sparseFloatArray.blocks.size;
        int maxBlockCount = Math.max(blockCount, otherBlockCount);
        Object[] blockItems = this.blocks.items;
        Object[] objectArray = sparseFloatArray.blocks.items;
        for (int j = 0; j < maxBlockCount; ++j) {
            SparseFloatBlock block = j < blockCount ? (SparseFloatBlock)blockItems[j] : null;
            SparseFloatBlock otherBlock = j < otherBlockCount ? (SparseFloatBlock)objectArray[j] : null;
            if (block == null && otherBlock == null) continue;
            if (block == null) {
                float[] values = otherBlock.values;
                for (int k = 0; k < 128; ++k) {
                    if (MathUtils.isZero(values[k], epsilon)) continue;
                    return false;
                }
                continue;
            }
            if (otherBlock == null) {
                float[] values = block.values;
                for (int k = 0; k < 128; ++k) {
                    if (MathUtils.isZero(values[k], epsilon)) continue;
                    return false;
                }
                continue;
            }
            float[] values = block.values;
            float[] otherBlockValues = otherBlock.values;
            for (int k = 0; k < 128; ++k) {
                if (MathUtils.isEqual(values[k], otherBlockValues[k], epsilon)) continue;
                return false;
            }
        }
        return true;
    }

    public final boolean nearlyEquals(SparseFloatArray other) {
        if (other == this) {
            return true;
        }
        if (other == null || this.size != other.size) {
            return false;
        }
        int blockCount = this.blocks.size;
        int otherBlockCount = other.blocks.size;
        int maxBlockCount = Math.max(blockCount, otherBlockCount);
        Object[] blockItems = this.blocks.items;
        Object[] otherItems = other.blocks.items;
        for (int j = 0; j < maxBlockCount; ++j) {
            SparseFloatBlock block = j < blockCount ? (SparseFloatBlock)blockItems[j] : null;
            SparseFloatBlock otherBlock = j < otherBlockCount ? (SparseFloatBlock)otherItems[j] : null;
            if (block == null && otherBlock == null) continue;
            if (block == null) {
                float[] values = otherBlock.values;
                for (int k = 0; k < 128; ++k) {
                    if (PerformanceProfiler.isNearlyEqual(values[k], 0.0f)) continue;
                    return false;
                }
                continue;
            }
            if (otherBlock == null) {
                float[] values = block.values;
                for (int k = 0; k < 128; ++k) {
                    if (PerformanceProfiler.isNearlyEqual(values[k], 0.0f)) continue;
                    return false;
                }
                continue;
            }
            float[] values = block.values;
            float[] otherBlockValues = otherBlock.values;
            for (int k = 0; k < 128; ++k) {
                if (PerformanceProfiler.isNearlyEqual(values[k], otherBlockValues[k])) continue;
                return false;
            }
        }
        return true;
    }

    public final float get(int index) {
        if (index >= this.size) {
            throw new IndexOutOfBoundsException("index can't be >= size: " + index + " >= " + this.size);
        }
        int blockIndex = index / 128;
        if (blockIndex >= this.blocks.size) {
            return 0.0f;
        }
        SparseFloatBlock sparseFloatBlock = this.blocks.get(blockIndex);
        if (sparseFloatBlock != null) {
            return sparseFloatBlock.values[index & 0x7F];
        }
        return 0.0f;
    }

    public final void set(int index, float newValue) {
        if (index >= this.size) {
            throw new IndexOutOfBoundsException("index can't be >= size: " + index + " >= " + this.size);
        }
        int blockIndex = index / 128;
        if (blockIndex >= this.blocks.size) {
            if (newValue == 0.0f) {
                return;
            }
            this.blocks.setSize(blockIndex + 1);
        }
        SparseFloatBlock sparseFloatBlock = this.blocks.get(blockIndex);
        if (sparseFloatBlock == null) {
            if (newValue == 0.0f) {
                return;
            }
            sparseFloatBlock = new SparseFloatBlock();
            this.blocks.set(blockIndex, sparseFloatBlock);
            sparseFloatBlock.values[index & 0x7F] = newValue;
        } else {
            this.setInBlock(blockIndex, sparseFloatBlock, index & 0x7F, newValue);
        }
        this.dirty = true;
    }

    private void setInBlock(int blockIndex, SparseFloatBlock sparseFloatBlock, int index, float newValue) {
        boolean wasZero = sparseFloatBlock.values[index] == 0.0f;
        if (newValue == 0.0f) {
            if (wasZero) {
                return;
            }
            if (sparseFloatBlock.nonZeroCount == 1) {
                this.blocks.set(blockIndex, null);
            } else {
                sparseFloatBlock.values[index] = 0.0f;
                --sparseFloatBlock.nonZeroCount;
            }
        } else {
            sparseFloatBlock.values[index] = newValue;
            if (wasZero) {
                ++sparseFloatBlock.nonZeroCount;
            }
        }
    }

    private float clearInBlock(int blockIndex, SparseFloatBlock sparseFloatBlock, int index, boolean removeEmptyBlock) {
        float oldValue = sparseFloatBlock.values[index];
        if (oldValue != 0.0f) {
            if (removeEmptyBlock && sparseFloatBlock.nonZeroCount == 1) {
                this.blocks.set(blockIndex, null);
            } else {
                sparseFloatBlock.values[index] = 0.0f;
                --sparseFloatBlock.nonZeroCount;
            }
        }
        return oldValue;
    }

    public final float removeIndex(int index) {
        if (index >= this.size) {
            throw new IndexOutOfBoundsException("index can't be >= size: " + index + " >= " + this.size);
        }
        --this.size;
        this.dirty = true;
        int blockIndex = index / 128;
        int blockCount = this.blocks.size;
        if (blockIndex >= blockCount) {
            return 0.0f;
        }
        int offset = index & 0x7F;
        float removed = 0.0f;
        SparseFloatBlock sparseFloatBlock = this.blocks.get(blockIndex);
        if (sparseFloatBlock != null) {
            removed = this.clearInBlock(blockIndex, sparseFloatBlock, offset, true);
            EditorGlobals.arrayCopy(sparseFloatBlock.values, offset + 1, sparseFloatBlock.values, offset, 127 - offset);
            sparseFloatBlock.values[127] = 0.0f;
        }
        for (int i = blockIndex + 1; i < blockCount; ++i) {
            SparseFloatBlock nextBlock = this.blocks.get(i);
            if (nextBlock != null) {
                float carried = nextBlock.values[0];
                if (sparseFloatBlock == null) {
                    if (carried != 0.0f) {
                        sparseFloatBlock = new SparseFloatBlock();
                        this.blocks.set(i - 1, sparseFloatBlock);
                        sparseFloatBlock.values[127] = carried;
                    }
                } else {
                    this.setInBlock(i - 1, sparseFloatBlock, 127, carried);
                }
                this.clearInBlock(i, nextBlock, 0, true);
                EditorGlobals.arrayCopy(nextBlock.values, 1, nextBlock.values, 0, 127);
                nextBlock.values[127] = 0.0f;
            }
            sparseFloatBlock = nextBlock;
        }
        this.trimEmptyBlocks();
        return removed;
    }

    public final void insert(int index, float value) {
        if (index > this.size) {
            throw new IndexOutOfBoundsException("index can't be > size: " + index + " > " + this.size);
        }
        ++this.size;
        this.dirty = true;
        int blockIndex = index / 128;
        int blockCount = this.blocks.size;
        if (blockIndex >= blockCount) {
            this.blocks.setSize(blockIndex + 1);
        }
        int offset = index & 0x7F;
        SparseFloatBlock sparseFloatBlock = this.blocks.get(blockIndex);
        float carry;
        if (sparseFloatBlock == null) {
            if (value != 0.0f) {
                sparseFloatBlock = new SparseFloatBlock();
                this.blocks.set(blockIndex, sparseFloatBlock);
                sparseFloatBlock.values[offset] = value;
            }
            carry = 0.0f;
        } else {
            carry = this.clearInBlock(blockIndex, sparseFloatBlock, 127, value == 0.0f);
            EditorGlobals.arrayCopy(sparseFloatBlock.values, offset, sparseFloatBlock.values, offset + 1, 127 - offset);
            sparseFloatBlock.values[offset] = 0.0f;
            this.setInBlock(blockIndex, sparseFloatBlock, offset, value);
        }
        for (int i = blockIndex + 1; i < blockCount; ++i) {
            sparseFloatBlock = this.blocks.get(i);
            if (sparseFloatBlock == null) {
                if (carry != 0.0f) {
                    sparseFloatBlock = new SparseFloatBlock();
                    this.blocks.set(i, sparseFloatBlock);
                    sparseFloatBlock.values[0] = carry;
                    carry = 0.0f;
                }
            } else {
                float nextCarry = this.clearInBlock(i, sparseFloatBlock, 127, carry == 0.0f);
                EditorGlobals.arrayCopy(sparseFloatBlock.values, 0, sparseFloatBlock.values, 1, 127);
                sparseFloatBlock.values[0] = 0.0f;
                this.setInBlock(i, sparseFloatBlock, 0, carry);
                carry = nextCarry;
            }
        }
        if (carry != 0.0f && this.size > blockCount << 7) {
            sparseFloatBlock = new SparseFloatBlock();
            this.blocks.add(sparseFloatBlock);
            sparseFloatBlock.values[0] = carry;
        }
    }

    public final void add(float value) {
        ++this.size;
        this.set(this.size - 1, value);
        this.dirty = true;
    }

    public final void copyFrom(SparseFloatArray source) {
        int oldBlockCount = this.blocks.size;
        int reuseIndex = 0;
        int blockCount = source.blocks.size;
        if (this.blocks.size < blockCount) {
            Array<SparseFloatBlock> blockArray = this.blocks;
            blockArray.ensureCapacity(blockCount - blockArray.size);
            this.blocks.size = blockCount;
        }
        for (int j = 0; j < blockCount; ++j) {
            SparseFloatBlock sparseFloatBlock = source.blocks.get(j);
            if (sparseFloatBlock == null) {
                this.blocks.set(j, null);
                continue;
            }
            SparseFloatBlock target = null;
            reuseIndex = Math.max(reuseIndex, j);
            while (reuseIndex < oldBlockCount) {
                target = this.blocks.get(reuseIndex++);
                if (target != null) {
                    break;
                }
            }
            if (target == null) {
                target = new SparseFloatBlock();
            }
            this.blocks.set(j, target);
            EditorGlobals.arrayCopy(sparseFloatBlock.values, 0, target.values, 0, 128);
            target.nonZeroCount = sparseFloatBlock.nonZeroCount;
        }
        this.size = source.size;
        this.blocks.truncate(blockCount);
        this.trimEmptyBlocks();
        this.dirty = true;
    }

    public final void setValues(FloatArray floatArray) {
        this.setValues(floatArray.items, floatArray.size);
    }

    public final void setValues(float[] values, int count) {
        this.size = count;
        this.blocks.clear();
        int currentBlockIndex = -1;
        SparseFloatBlock sparseFloatBlock = null;
        for (int j = 0; j < count; ++j) {
            float element = values[j];
            if (element == 0.0f) continue;
            int blockIndex = j / 128;
            int slot = j & 0x7F;
            if (blockIndex == currentBlockIndex) {
                ++sparseFloatBlock.nonZeroCount;
            } else {
                currentBlockIndex = blockIndex;
                sparseFloatBlock = new SparseFloatBlock();
                if (currentBlockIndex >= this.blocks.size) {
                    this.blocks.setSize(Math.max(8, (int)((currentBlockIndex + 1) * 1.75f)));
                }
                this.blocks.set(currentBlockIndex, sparseFloatBlock);
            }
            sparseFloatBlock.values[slot] = element;
        }
        this.blocks.truncate(currentBlockIndex + 1);
        this.blocks.shrink();
        this.dirty = true;
    }

    private void trimEmptyBlocks() {
        Object[] blockItems = this.blocks.items;
        for (int j = this.blocks.size - 1; j >= 0 && blockItems[j] == null; --j) {
            this.blocks.removeIndex(j);
        }
        this.blocks.shrink();
    }
}

