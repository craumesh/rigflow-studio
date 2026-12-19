package org.rigflow.editor.mesh;

import com.badlogic.gdx.utils.FloatArray;
import org.rigflow.editor.model.ModelField;

public class WeightedVertexData {
    @ModelField(id=2001, group="setup")
    public FloatArray floatItems = new FloatArray();
    @ModelField(id=2002, group="setup")
    public FloatArray boneLocalPositions = new FloatArray();

    public WeightedVertexData copy() {
        WeightedVertexData vertexSelectionHelper = new WeightedVertexData();
        vertexSelectionHelper.floatItems.addAll(this.floatItems);
        vertexSelectionHelper.boneLocalPositions.addAll(this.boneLocalPositions);
        return vertexSelectionHelper;
    }
}

