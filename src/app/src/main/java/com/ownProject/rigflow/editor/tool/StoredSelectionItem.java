package com.ownProject.rigflow.editor.tool;

import com.ownProject.rigflow.editor.model.ModelField;

public class StoredSelectionItem {
    @ModelField(id=1001, group="identity")
    public Object item;

    public StoredSelectionItem() {
    }

    public StoredSelectionItem(Object data) {
        this.item = data;
    }
}

