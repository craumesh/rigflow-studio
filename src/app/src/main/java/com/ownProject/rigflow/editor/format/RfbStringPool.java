package com.ownProject.rigflow.editor.format;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * Global deduplicated UTF-8 string pool for RigFlow Binary (.rfb) files.
 * Index 0 represents null; indices 1..N map to pool entries 0..N-1.
 */
public final class RfbStringPool {
    private final HashMap<String, Integer> indexMap = new HashMap<String, Integer>(256);
    private final ArrayList<String> strings = new ArrayList<String>(256);

    /** Interns a non-null string (deduplicated) and returns its 1-based pool index (0 if null). */
    public int intern(String value) {
        if (value == null) {
            return 0;
        }
        Integer existing = this.indexMap.get(value);
        if (existing != null) {
            return existing;
        }
        int idx = this.strings.size() + 1;
        this.strings.add(value);
        this.indexMap.put(value, idx);
        return idx;
    }

    public int size() {
        return this.strings.size();
    }

    public String get(int oneBasedIndex) {
        if (oneBasedIndex == 0) {
            return null;
        }
        return this.strings.get(oneBasedIndex - 1);
    }

    public void writeTo(RfbBuffer.Writer out) {
        int count = this.strings.size();
        out.writeVarInt(count, true);
        for (int i = 0; i < count; ++i) {
            out.writeRawString(this.strings.get(i));
        }
    }

    public static RfbStringPool readFrom(RfbBuffer.Reader in) throws IOException {
        RfbStringPool pool = new RfbStringPool();
        int count = in.readVarInt(true);
        if (count < 0 || count > in.remaining()) {
            throw new IOException("Invalid RFB string pool count: " + count);
        }
        pool.strings.ensureCapacity(count);
        for (int i = 0; i < count; ++i) {
            String s = in.readRawString();
            if (s == null) {
                s = "";
            }
            pool.strings.add(s);
            pool.indexMap.put(s, i + 1);
        }
        return pool;
    }
}
