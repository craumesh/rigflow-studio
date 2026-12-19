package com.ownProject.rigflow.editor.model;

final class FolderPathParts {
    final String folderPath;
    final String itemName;

    public FolderPathParts(String fullPath) {
        int slashIndex = fullPath.lastIndexOf('/');
        if (slashIndex == -1) {
            this.folderPath = "";
            this.itemName = fullPath;
        } else {
            this.folderPath = fullPath.substring(0, slashIndex);
            this.itemName = fullPath.substring(slashIndex + 1);
        }
    }
}

