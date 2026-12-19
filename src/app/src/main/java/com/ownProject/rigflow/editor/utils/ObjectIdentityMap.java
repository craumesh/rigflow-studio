package com.ownProject.rigflow.editor.utils;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.CharArray;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.ObjectMap.Entry;
import java.util.Iterator;
import java.util.NoSuchElementException;

public final class ObjectIdentityMap implements Iterable<Entry<Object, Object>> {
    private static final Object MISSING = new Object();
    public int size;
    Object[] keyTable;
    Object[] valueTable;
    int capacity;
    int stashSize;
    private float loadFactor;
    private int hashShift;
    private int mask;
    private int threshold;
    private int stashCapacity;
    private int pushIterations;

    public ObjectIdentityMap() {
        this(51, 0.8f);
    }

    private ObjectIdentityMap(int initialCapacity, float initialLoadFactor) {
        if (initialLoadFactor <= 0.0f) {
            throw new IllegalArgumentException("loadFactor must be > 0: " + initialLoadFactor);
        }
        this.loadFactor = initialLoadFactor;
        if (initialCapacity < 0) {
            throw new IllegalArgumentException("initialCapacity must be >= 0: " + initialCapacity);
        }
        int tableSize = MathUtils.nextPowerOfTwo((int)Math.ceil(initialCapacity / initialLoadFactor));
        if (tableSize > 0x40000000) {
            throw new IllegalArgumentException("initialCapacity is too large: " + tableSize);
        }
        this.capacity = tableSize;
        this.threshold = (int)(this.capacity * initialLoadFactor);
        this.mask = this.capacity - 1;
        this.hashShift = 31 - Integer.numberOfTrailingZeros(this.capacity);
        this.stashCapacity = Math.max(3, (int)Math.ceil(Math.log(this.capacity)) << 1);
        this.pushIterations = Math.max(Math.min(this.capacity, 8), (int)Math.sqrt(this.capacity) / 8);
        this.keyTable = new Object[this.capacity + this.stashCapacity];
        this.valueTable = new Object[this.keyTable.length];
    }

    public Object put(Object key, Object value) {
        if (key == null) {
            throw new IllegalArgumentException("key cannot be null.");
        }
        Object[] keys = this.keyTable;
        int hashCode = System.identityHashCode(key);
        int firstIndex = hashCode & this.mask;
        Object firstKey = keys[firstIndex];
        if (firstKey == key) {
            Object oldValue = this.valueTable[firstIndex];
            this.valueTable[firstIndex] = value;
            return oldValue;
        }
        int secondIndex = this.secondaryHash(hashCode);
        Object secondKey = keys[secondIndex];
        if (secondKey == key) {
            Object oldValue = this.valueTable[secondIndex];
            this.valueTable[secondIndex] = value;
            return oldValue;
        }
        int thirdIndex = this.tertiaryHash(hashCode);
        Object thirdKey = keys[thirdIndex];
        if (thirdKey == key) {
            Object oldValue = this.valueTable[thirdIndex];
            this.valueTable[thirdIndex] = value;
            return oldValue;
        }
        for (int stashIndex = this.capacity, stashEnd = stashIndex + this.stashSize; stashIndex < stashEnd; ++stashIndex) {
            if (keys[stashIndex] != key) continue;
            Object oldValue = this.valueTable[stashIndex];
            this.valueTable[stashIndex] = value;
            return oldValue;
        }
        if (firstKey == null) {
            keys[firstIndex] = key;
            this.valueTable[firstIndex] = value;
            if (this.size++ >= this.threshold) {
                this.resize(this.capacity << 1);
            }
            return null;
        }
        if (secondKey == null) {
            keys[secondIndex] = key;
            this.valueTable[secondIndex] = value;
            if (this.size++ >= this.threshold) {
                this.resize(this.capacity << 1);
            }
            return null;
        }
        if (thirdKey == null) {
            keys[thirdIndex] = key;
            this.valueTable[thirdIndex] = value;
            if (this.size++ >= this.threshold) {
                this.resize(this.capacity << 1);
            }
            return null;
        }
        this.push(key, value, firstIndex, firstKey, secondIndex, secondKey, thirdIndex, thirdKey);
        return null;
    }

    private void putResize(Object key, Object value) {
        int hashCode = System.identityHashCode(key);
        int firstIndex = hashCode & this.mask;
        Object firstKey = this.keyTable[firstIndex];
        if (firstKey == null) {
            this.keyTable[firstIndex] = key;
            this.valueTable[firstIndex] = value;
            if (this.size++ >= this.threshold) {
                this.resize(this.capacity << 1);
            }
            return;
        }
        int secondIndex = this.secondaryHash(hashCode);
        Object secondKey = this.keyTable[secondIndex];
        if (secondKey == null) {
            this.keyTable[secondIndex] = key;
            this.valueTable[secondIndex] = value;
            if (this.size++ >= this.threshold) {
                this.resize(this.capacity << 1);
            }
            return;
        }
        int thirdIndex = this.tertiaryHash(hashCode);
        Object thirdKey = this.keyTable[thirdIndex];
        if (thirdKey == null) {
            this.keyTable[thirdIndex] = key;
            this.valueTable[thirdIndex] = value;
            if (this.size++ >= this.threshold) {
                this.resize(this.capacity << 1);
            }
            return;
        }
        this.push(key, value, firstIndex, firstKey, secondIndex, secondKey, thirdIndex, thirdKey);
    }

    private void push(Object insertKey, Object insertValue, int firstIndex, Object firstKey, int secondIndex, Object secondKey, int thirdIndex, Object thirdKey) {
        Object[] keys = this.keyTable;
        Object[] values = this.valueTable;
        int tableMask = this.mask;
        int iteration = 0;
        int maxIterations = this.pushIterations;
        Object evictedKey;
        Object evictedValue;
        while (true) {
            switch (MathUtils.random(2)) {
                case 0:
                    evictedKey = firstKey;
                    evictedValue = values[firstIndex];
                    keys[firstIndex] = insertKey;
                    values[firstIndex] = insertValue;
                    break;
                case 1:
                    evictedKey = secondKey;
                    evictedValue = values[secondIndex];
                    keys[secondIndex] = insertKey;
                    values[secondIndex] = insertValue;
                    break;
                default:
                    evictedKey = thirdKey;
                    evictedValue = values[thirdIndex];
                    keys[thirdIndex] = insertKey;
                    values[thirdIndex] = insertValue;
            }
            int hashCode = System.identityHashCode(evictedKey);
            firstIndex = hashCode & tableMask;
            firstKey = keys[firstIndex];
            if (firstKey == null) {
                keys[firstIndex] = evictedKey;
                values[firstIndex] = evictedValue;
                if (this.size++ >= this.threshold) {
                    this.resize(this.capacity << 1);
                }
                return;
            }
            secondIndex = this.secondaryHash(hashCode);
            secondKey = keys[secondIndex];
            if (secondKey == null) {
                keys[secondIndex] = evictedKey;
                values[secondIndex] = evictedValue;
                if (this.size++ >= this.threshold) {
                    this.resize(this.capacity << 1);
                }
                return;
            }
            thirdIndex = this.tertiaryHash(hashCode);
            thirdKey = keys[thirdIndex];
            if (thirdKey == null) {
                keys[thirdIndex] = evictedKey;
                values[thirdIndex] = evictedValue;
                if (this.size++ >= this.threshold) {
                    this.resize(this.capacity << 1);
                }
                return;
            }
            if (++iteration == maxIterations) break;
            insertKey = evictedKey;
            insertValue = evictedValue;
        }
        this.putStash(evictedKey, evictedValue);
    }

    private void putStash(Object key, Object value) {
        if (this.stashSize == this.stashCapacity) {
            this.resize(this.capacity << 1);
            this.putResize(key, value);
            return;
        }
        int insertionIndex = this.capacity + this.stashSize;
        this.keyTable[insertionIndex] = key;
        this.valueTable[insertionIndex] = value;
        ++this.stashSize;
        ++this.size;
    }

    public Object get(Object key, Object defaultValue) {
        int hashCode = System.identityHashCode(key);
        int index = hashCode & this.mask;
        if (key != this.keyTable[index]) {
            index = this.secondaryHash(hashCode);
            if (key != this.keyTable[index]) {
                index = this.tertiaryHash(hashCode);
                if (key != this.keyTable[index]) {
                    return this.getStash(key, defaultValue);
                }
            }
        }
        return this.valueTable[index];
    }

    private Object getStash(Object key, Object defaultValue) {
        Object[] keys = this.keyTable;
        for (int index = this.capacity, stashEnd = index + this.stashSize; index < stashEnd; ++index) {
            if (keys[index] == key) {
                return this.valueTable[index];
            }
        }
        return defaultValue;
    }

    private void resize(int newSize) {
        int oldEndIndex = this.capacity + this.stashSize;
        this.capacity = newSize;
        this.threshold = (int)(newSize * this.loadFactor);
        this.mask = newSize - 1;
        this.hashShift = 31 - Integer.numberOfTrailingZeros(newSize);
        this.stashCapacity = Math.max(3, (int)Math.ceil(Math.log(newSize)) << 1);
        this.pushIterations = Math.max(Math.min(newSize, 8), (int)Math.sqrt(newSize) / 8);
        Object[] oldKeyTable = this.keyTable;
        Object[] oldValueTable = this.valueTable;
        this.keyTable = new Object[newSize + this.stashCapacity];
        this.valueTable = new Object[newSize + this.stashCapacity];
        int oldSize = this.size;
        this.size = 0;
        this.stashSize = 0;
        if (oldSize > 0) {
            for (int i = 0; i < oldEndIndex; ++i) {
                Object key = oldKeyTable[i];
                if (key == null) continue;
                this.putResize(key, oldValueTable[i]);
            }
        }
    }

    private int secondaryHash(int hashCode) {
        int hash = hashCode * -1262997959;
        return (hash ^ hash >>> this.hashShift) & this.mask;
    }

    private int tertiaryHash(int hashCode) {
        int hash = hashCode * -825114047;
        return (hash ^ hash >>> this.hashShift) & this.mask;
    }

    public int hashCode() {
        int hash = 0;
        Object[] keys = this.keyTable;
        Object[] values = this.valueTable;
        int endIndex = this.capacity + this.stashSize;
        for (int j = 0; j < endIndex; ++j) {
            Object key = keys[j];
            if (key == null) continue;
            hash += key.hashCode() * 31;
            Object value = values[j];
            if (value == null) continue;
            hash += value.hashCode();
        }
        return hash;
    }

    public boolean equals(Object other) {
        if (other == this) {
            return true;
        }
        if (!(other instanceof ObjectIdentityMap)) {
            return false;
        }
        ObjectIdentityMap otherMap = (ObjectIdentityMap)other;
        if (otherMap.size != this.size) {
            return false;
        }
        Object[] keys = this.keyTable;
        Object[] values = this.valueTable;
        int endIndex = this.capacity + this.stashSize;
        for (int j = 0; j < endIndex; ++j) {
            Object key = keys[j];
            if (key == null) continue;
            Object value = values[j];
            if (value == null) {
                if (otherMap.get(key, MISSING) != null) {
                    return false;
                }
                continue;
            }
            int hashCode = System.identityHashCode(key);
            int index = hashCode & otherMap.mask;
            Object otherValue;
            if (key == otherMap.keyTable[index]) {
                otherValue = otherMap.valueTable[index];
            } else {
                index = otherMap.secondaryHash(hashCode);
                if (key == otherMap.keyTable[index]) {
                    otherValue = otherMap.valueTable[index];
                } else {
                    index = otherMap.tertiaryHash(hashCode);
                    otherValue = key == otherMap.keyTable[index] ? otherMap.valueTable[index] : otherMap.getStash(key, null);
                }
            }
            if (!value.equals(otherValue)) {
                return false;
            }
        }
        return true;
    }

    public String toString() {
        if (this.size == 0) {
            return "[]";
        }
        CharArray buffer = new CharArray(32);
        buffer.append('[');
        Object[] keys = this.keyTable;
        Object[] values = this.valueTable;
        int index = keys.length;
        while (index-- > 0) {
            Object key = keys[index];
            if (key != null) {
                buffer.append(key);
                buffer.append('=');
                buffer.append(values[index]);
                break;
            }
        }
        while (index-- > 0) {
            Object key = keys[index];
            if (key == null) continue;
            buffer.append(", ");
            buffer.append(key);
            buffer.append('=');
            buffer.append(values[index]);
        }
        buffer.append(']');
        return buffer.toString();
    }

    @Override
    public Iterator<Entry<Object, Object>> iterator() {
        return this.entries();
    }

    public Entries entries() {
        return new Entries(this);
    }

    public static final class Entries extends ObjectIdentityMapIterator<Entry<Object, Object>> {
        private Entry<Object, Object> entry = new Entry<>();

        public Entries(ObjectIdentityMap map) {
            super(map);
        }

        @Override
        public boolean hasNext() {
            if (!this.valid) {
                throw new GdxRuntimeException("#iterator() cannot be used nested.");
            }
            return this.hasNext;
        }

        @Override
        public Iterator<Entry<Object, Object>> iterator() {
            return this;
        }

        @Override
        public Entry<Object, Object> next() {
            if (!this.hasNext) {
                throw new NoSuchElementException();
            }
            if (!this.valid) {
                throw new GdxRuntimeException("#iterator() cannot be used nested.");
            }
            Object[] keys = this.map.keyTable;
            this.entry.key = keys[this.nextIndex];
            this.entry.value = this.map.valueTable[this.nextIndex];
            this.currentIndex = this.nextIndex;
            this.findNextIndex();
            return this.entry;
        }
    }

    abstract static class ObjectIdentityMapIterator<T> implements Iterable<T>, Iterator<T> {
        public boolean hasNext;
        final ObjectIdentityMap map;
        int nextIndex;
        int currentIndex;
        boolean valid = true;

        public ObjectIdentityMapIterator(ObjectIdentityMap map) {
            this.map = map;
            this.reset();
        }

        public void reset() {
            this.currentIndex = -1;
            this.nextIndex = -1;
            this.findNextIndex();
        }

        final void findNextIndex() {
            this.hasNext = false;
            Object[] keys = this.map.keyTable;
            int endIndex = this.map.capacity + this.map.stashSize;
            while (++this.nextIndex < endIndex) {
                if (keys[this.nextIndex] != null) {
                    this.hasNext = true;
                    break;
                }
            }
        }

        @Override
        public void remove() {
            if (this.currentIndex < 0) {
                throw new IllegalStateException("next must be called before remove.");
            }
            if (this.currentIndex >= this.map.capacity) {
                int index = this.currentIndex;
                ObjectIdentityMap targetMap = this.map;
                --targetMap.stashSize;
                int lastIndex = targetMap.capacity + targetMap.stashSize;
                if (index < lastIndex) {
                    targetMap.keyTable[index] = targetMap.keyTable[lastIndex];
                    targetMap.valueTable[index] = targetMap.valueTable[lastIndex];
                    targetMap.valueTable[lastIndex] = null;
                } else {
                    targetMap.valueTable[index] = null;
                }
                this.nextIndex = this.currentIndex - 1;
                this.findNextIndex();
            } else {
                this.map.keyTable[this.currentIndex] = null;
                this.map.valueTable[this.currentIndex] = null;
            }
            this.currentIndex = -1;
            --this.map.size;
        }
    }
}
