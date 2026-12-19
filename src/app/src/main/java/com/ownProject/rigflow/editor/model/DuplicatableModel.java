package com.ownProject.rigflow.editor.model;

public interface DuplicatableModel extends EditorNodeItem {
    Object duplicate(boolean includeKeys);
}

