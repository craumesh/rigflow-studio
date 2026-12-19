package com.ownProject.rigflow.editor.project;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectSet;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SlotModel;

public final class SplitBoneNameState {
    public String baseName;
    public ObjectSet<String> existingNames;
    public int nextNumber;
    public Array<BoneModel> namedItems;
    public SlotModel slot;
}

