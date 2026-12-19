package com.ownProject.rigflow.editor.model;

public interface HierarchyModel extends DeletableModel, SelectableModel {
    TreeFolderModel getFolder();

    void setFolder(TreeFolderModel folder);

    String getFullPath();
}

