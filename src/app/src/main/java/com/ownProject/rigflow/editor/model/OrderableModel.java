package com.ownProject.rigflow.editor.model;

public interface OrderableModel extends UndoableModel {
    boolean isExpanded();

    void setExpanded(boolean expanded);
}

