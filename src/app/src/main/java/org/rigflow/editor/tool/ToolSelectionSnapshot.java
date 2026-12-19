package org.rigflow.editor.tool;
import com.badlogic.gdx.utils.Array;
import org.rigflow.editor.model.VertexSelection;

public final class ToolSelectionSnapshot {
    public final Array<Object> selectedItems = new Array<>();
    public final Array<VertexSelection> selectedVertices = new Array<>();
}

