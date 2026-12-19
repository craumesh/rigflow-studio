package com.ownProject.rigflow.editor.model;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.runtime.SlotData;
import com.ownProject.rigflow.editor.runtime.constraint.PathConstraintData;

public final class MutablePathConstraintData extends PathConstraintData {
    public MutablePathConstraintData() {
        super("");
        this.target = new SlotData(0, "", EditorGlobals.dummyBoneData);
    }
}

