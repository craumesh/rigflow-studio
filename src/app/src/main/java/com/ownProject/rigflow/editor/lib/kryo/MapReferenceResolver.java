package com.ownProject.rigflow.editor.lib.kryo;

import java.util.ArrayList;
import java.util.IdentityHashMap;

public final class MapReferenceResolver {
    private IdentityHashMap<Object, Integer> writtenObjects = new IdentityHashMap<>(1024);
    private ArrayList<Object> readObjects = new ArrayList<>(32768);

    public int addWrittenObject(Object object) {
        int id = this.writtenObjects.size();
        this.writtenObjects.put(object, id);
        return id;
    }

    public int getWrittenId(Object object) {
        Integer id = this.writtenObjects.get(object);
        return id == null ? -1 : id;
    }

    public int nextReadId() {
        int id = this.readObjects.size();
        this.readObjects.add(null);
        return id;
    }

    public void setReadObject(int id, Object object) {
        this.readObjects.set(id, object);
    }

    public Object getReadObject(int id) {
        return this.readObjects.get(id);
    }

    public void reset() {
        this.readObjects.clear();
        int writtenCount = this.writtenObjects.size();
        if (writtenCount > 1024) {
            this.writtenObjects = new IdentityHashMap(1024);
        } else if (writtenCount > 0) {
            this.writtenObjects.clear();
        }
    }

    public boolean useReferences(Class type) {
        return !KryoUtil.isWrapperClass(type);
    }
}

