package com.ownProject.rigflow.editor.model;

public class TreeFolderNodeModel extends EditorModelBase implements OrderableModel {
    @ModelField(id=1001, group="identity")
    public boolean expanded;

    @Override
    public boolean isExpanded() {
        return this.expanded;
    }

    @Override
    public void setExpanded(boolean expanded) {
        this.expanded = expanded;
    }
}

