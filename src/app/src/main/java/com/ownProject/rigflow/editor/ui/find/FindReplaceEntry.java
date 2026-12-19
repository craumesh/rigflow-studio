package com.ownProject.rigflow.editor.ui.find;

import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;

abstract class FindReplaceEntry {
    Object item;
    String oldName;
    String newName;
    final CheckBox checkBox = new EditorCheckBox("");
    boolean isValid;

    public FindReplaceEntry() {
    }

    public abstract void applyName(String name, boolean commit);

    public abstract boolean isNameValid();
}

