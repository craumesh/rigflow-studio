package org.rigflow.editor.tool;

import org.rigflow.editor.model.ModelField;

public class StoredSelectionItem {
    @ModelField(id=1001, group="identity")
    public Object item;

    public StoredSelectionItem() {
    }

    public StoredSelectionItem(Object data) {
        this.item = data;
    }
}

