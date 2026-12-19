package com.ownProject.rigflow.editor.files;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.tree.AssetFolderTreeNode;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;

final class NioWatchedRootFolder {
    private final AssetFolderTreeNode folderNode;
    final int watchId;
    final String rootPath;
    FileWatchListener fileWatchListener;
    private int visitedCount;
    final Array<NioWatchKeyEntry> keyEntries = new Array<>();
    final Array<PendingFileWatchEvent> pendingEvents = new Array<>();
    final NioFileWatcher watcher;

    public NioWatchedRootFolder(NioFileWatcher watcher, AssetFolderTreeNode folderNode, int id, String rootDir) {
        this.watcher = watcher;
        if (rootDir == null) {
            throw new IllegalArgumentException("rootDir cannot be null.");
        }
        this.folderNode = folderNode;
        this.watchId = id;
        this.rootPath = rootDir;
    }

     void registerRecursive(Path path, int depth, int maxDepth, int maxFiles, int maxKeys) throws IOException {
        if (this.keyEntries.size >= maxKeys) {
            return;
        }
        if (depth > maxDepth) {
            return;
        }
        ++depth;
        ++this.visitedCount;
        WatchKey watchKey;
        if (this.watcher.modifier != null) {
            try {
                watchKey = path.register(this.watcher.watchService, new WatchEvent.Kind[]{StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE, StandardWatchEventKinds.ENTRY_MODIFY}, this.watcher.modifier);
            }
            catch (Throwable e) {
                this.watcher.modifier = null;
                watchKey = path.register(this.watcher.watchService, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE, StandardWatchEventKinds.ENTRY_MODIFY);
            }
        } else {
            watchKey = path.register(this.watcher.watchService, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE, StandardWatchEventKinds.ENTRY_MODIFY);
        }
        NioWatchKeyEntry keyEntry = this.watcher.keyEntries.get(watchKey);
        if (keyEntry == null) {
            keyEntry = new NioWatchKeyEntry(watchKey);
            this.watcher.keyEntries.put(watchKey, keyEntry);
            this.watcher.keyPaths.put(watchKey, path.toString());
        }
        keyEntry.rootFolders.add(this);
        this.keyEntries.add(keyEntry);
        File[] fileArray = path.toFile().listFiles();
        if (fileArray != null) {
            for (File file : fileArray) {
                if (this.folderNode.acceptsFile(file.getPath())) {
                    ++this.visitedCount;
                }
                if (this.visitedCount > maxFiles) break;
                if (this.watcher.modifier != null || !file.isDirectory()) continue;
                this.registerRecursive(file.toPath(), depth, maxDepth, maxFiles, maxKeys);
            }
        }
    }
}

