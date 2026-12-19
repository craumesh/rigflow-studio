package org.rigflow.editor.project;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectSet;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.SlotModel;

public final class SplitBoneNameState {
    public String baseName;
    public ObjectSet<String> existingNames;
    public int nextNumber;
    public Array<BoneModel> namedItems;
    public SlotModel slot;
}

