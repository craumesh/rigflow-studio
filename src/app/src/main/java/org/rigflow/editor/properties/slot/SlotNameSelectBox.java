package org.rigflow.editor.properties.slot;

import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.ui.widget.EditorSelectBox;

public final class SlotNameSelectBox extends EditorSelectBox {

    public SlotNameSelectBox(boolean scrollingDisabled) {
        super(scrollingDisabled);
    }

    @Override
    public String toString(Object item) {
        return ((SlotModel)item).name;
    }
}

