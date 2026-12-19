package com.ownProject.rigflow.editor.properties.slot;

import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;

public final class SlotNameSelectBox extends EditorSelectBox {

    public SlotNameSelectBox(boolean scrollingDisabled) {
        super(scrollingDisabled);
    }

    @Override
    public String toString(Object item) {
        return ((SlotModel)item).name;
    }
}

