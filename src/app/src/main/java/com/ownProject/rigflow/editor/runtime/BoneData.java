package com.ownProject.rigflow.editor.runtime;

import com.badlogic.gdx.graphics.Color;
import com.ownProject.rigflow.editor.runtime.constraint.TransformMode;

public class BoneData {
    public int index;
    public String name;
    public BoneData parent;
    public float length;
    public float x;
    public float y;
    public float rotation;
    public float scaleX = 1.0f;
    public float scaleY = 1.0f;
    public float shearX;
    public float shearY;
    public TransformMode transformMode = TransformMode.normal;
    public boolean skinRequired;
    public final Color color = new Color(0.61f, 0.61f, 0.61f, 1.0f);

    public BoneData(int boneIndex, String boneName, BoneData parentData) {
        if (boneIndex < 0) {
            throw new IllegalArgumentException("index must be >= 0.");
        }
        if (boneName == null) {
            throw new IllegalArgumentException("name cannot be null.");
        }
        this.index = boneIndex;
        this.name = boneName;
        this.parent = parentData;
    }

    public String toString() {
        return this.name;
    }
}

