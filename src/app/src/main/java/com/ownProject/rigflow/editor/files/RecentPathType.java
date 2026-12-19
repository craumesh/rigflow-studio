package com.ownProject.rigflow.editor.files;

public enum RecentPathType {
    dirs("folder"),
    projectFile("file-project"),
    imagesDir("folder"),
    audioDir("folder"),
    exportDir("folder"),
    exportFile("file-media"),
    exportSettings("file-settings"),
    importDataFile("file-data"),
    importDataFolder("folder-data"),
    importProjectFile("file-project"),
    packInputDir("folder"),
    packOutputDir("folder"),
    packSettings("file-settings"),
    unpackInputFile("file-atlas"),
    unpackOutputDir("folder");

    public String itemName;

    private RecentPathType(String iconName) {
        this.itemName = "icon-" + iconName;
    }

}

