package org.rigflow.editor.model;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.runtime.SlotData;
import org.rigflow.editor.runtime.constraint.PathConstraintData;

public final class MutablePathConstraintData extends PathConstraintData {
    public MutablePathConstraintData() {
        super("");
        this.target = new SlotData(0, "", EditorGlobals.dummyBoneData);
    }
}

