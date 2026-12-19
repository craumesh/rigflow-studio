package com.ownProject.rigflow.editor.model;
import com.badlogic.gdx.utils.Array;

public interface SelectableModel extends EditorNodeItem, NamedItem {
    void setItemName(String newName, boolean shouldSort);

    Array getNameSiblings();
}

