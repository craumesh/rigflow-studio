package com.ownProject.rigflow.editor.files;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tree.AssetFolderTreeNode;

public class FileWatcher {
    FileWatcher() {
    }

    public int addFolderWatch(AssetFolderTreeNode folderNode, String path, FileWatchListener fileWatchListener, int maxDepth, int maxFileCount, int maxWatchCount) {
        return -1;
    }

    public void removeFolderWatch(int watchId) {
    }

    public static FileWatcher createFileWatcher() {
        try {
            return new NioFileWatcher();
        }
        catch (Throwable e) {
            EditorGlobals.logWarning("Image file watching disabled, requires Java 7+.");
            return new FileWatcher();
        }
    }
}

