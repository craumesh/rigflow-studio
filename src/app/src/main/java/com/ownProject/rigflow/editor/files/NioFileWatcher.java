package com.ownProject.rigflow.editor.files;

import com.badlogic.gdx.utils.IntMap;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tree.AssetFolderTreeNode;
import java.io.File;
import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public final class NioFileWatcher extends FileWatcher {
    final FileSystem fileSystem;
    final WatchService watchService;
    private int nextWatchId;
    final IntMap<NioWatchedRootFolder> rootFolders = new IntMap<>();
    final ObjectMap<WatchKey, NioWatchKeyEntry> keyEntries = new ObjectMap<>();
    final ObjectMap<WatchKey, String> keyPaths = new ObjectMap<>();
    WatchEvent.Modifier modifier;
    static final ThreadPoolExecutor threadPoolExecutor = EditorGlobals.createThreadPool(1, Integer.MAX_VALUE, "FileWatch", true, false);

    public NioFileWatcher() {
        try {
            Class<?> modifierClass = Class.forName("com.sun.nio.file.ExtendedWatchEventModifier");
            this.modifier = (WatchEvent.Modifier)modifierClass.getField("FILE_TREE").get(null);
        }
        catch (Throwable ignored) {
            // FILE_TREE exists only on some platforms: without it each folder is watched separately
        }
        this.fileSystem = FileSystems.getDefault();
        try {
            this.watchService = this.fileSystem.newWatchService();
        }
        catch (IOException e) {
            throw new RuntimeException(e);
        }
        threadPoolExecutor.submit(new Runnable() {
            @Override
            public void run() {
                WatchKey polledKey = null;
                try {
                    polledKey = watchService.poll(200L, TimeUnit.MILLISECONDS);
                }
                catch (InterruptedException ignored) {
                    // no key this round: the task resubmits itself below
                }
                if (polledKey != null) {
                    NioFileWatcher fileWatcher = NioFileWatcher.this;
                    NioWatchKeyEntry keyEntry = fileWatcher.keyEntries.get(polledKey);
                    if (keyEntry != null) {
                        eventLoop: for (WatchEvent<?> watchEvent : polledKey.pollEvents()) {
                            rootFolderLoop: for (NioWatchedRootFolder rootFolder : keyEntry.rootFolders) {
                                String relativePath = fileWatcher.keyPaths.get(polledKey);
                                if (relativePath == null) break eventLoop;
                                Object context = watchEvent.context();
                                if (context == null) continue;
                                relativePath = relativePath.substring(rootFolder.rootPath.length()).replace('\\', '/');
                                if (relativePath.startsWith("./")) {
                                    relativePath = relativePath.substring(2);
                                }
                                if (relativePath.startsWith("/")) {
                                    relativePath = relativePath.substring(1);
                                }
                                if (relativePath.startsWith("./")) {
                                    relativePath = relativePath.substring(2);
                                }
                                if (relativePath.startsWith("/")) {
                                    relativePath = relativePath.substring(1);
                                }
                                if (relativePath.length() > 0 && !relativePath.endsWith("/")) {
                                    relativePath += "/";
                                }
                                relativePath += context.toString();
                                @SuppressWarnings("unchecked")
                                WatchEvent.Kind<Path> kind = (WatchEvent.Kind<Path>)watchEvent.kind();
                                WatchEvent.Kind<Path> eventKind = kind == StandardWatchEventKinds.ENTRY_CREATE ? StandardWatchEventKinds.ENTRY_MODIFY : kind;
                                if (new File(rootFolder.rootPath, relativePath).isDirectory()) {
                                    int pendingCount = rootFolder.pendingEvents.size;
                                    for (int index = 0; index < pendingCount; ++index) {
                                        PendingFileWatchEvent pendingEvent = rootFolder.pendingEvents.get(index);
                                        WatchEvent.Kind<Path> pendingKind = pendingEvent.kind == StandardWatchEventKinds.ENTRY_CREATE ? StandardWatchEventKinds.ENTRY_MODIFY : pendingEvent.kind;
                                        if (eventKind != pendingKind || !pendingEvent.path.equals(relativePath)) continue;
                                        rootFolder.pendingEvents.removeIndex(index);
                                        rootFolder.pendingEvents.add(pendingEvent);
                                        continue rootFolderLoop;
                                    }
                                    new FileCreateDebounceEntry(fileWatcher, relativePath, kind, rootFolder);
                                    continue;
                                }
                                if (kind == StandardWatchEventKinds.ENTRY_DELETE) {
                                    new FileDeleteDebounceEntry(fileWatcher, relativePath, rootFolder);
                                    continue;
                                }
                                int pendingCount = rootFolder.pendingEvents.size;
                                for (int index = 0; index < pendingCount; ++index) {
                                    PendingFileWatchEvent pendingEvent = rootFolder.pendingEvents.get(index);
                                    WatchEvent.Kind<Path> pendingKind = pendingEvent.kind == StandardWatchEventKinds.ENTRY_CREATE ? StandardWatchEventKinds.ENTRY_MODIFY : pendingEvent.kind;
                                    if (eventKind != pendingKind || !pendingEvent.path.equals(relativePath)) continue;
                                    rootFolder.pendingEvents.removeIndex(index);
                                    rootFolder.pendingEvents.add(pendingEvent);
                                    continue rootFolderLoop;
                                }
                                new FileChangeDebounceEntry(fileWatcher, rootFolder.rootPath, relativePath, kind, rootFolder);
                            }
                        }
                    }
                    polledKey.reset();
                }
                long now = System.currentTimeMillis();
                for (NioWatchedRootFolder watchedRoot : rootFolders.values()) {
                    int eventCount = watchedRoot.pendingEvents.size;
                    for (int j = 0; j < eventCount; ++j) {
                        if (!watchedRoot.pendingEvents.get(j).tryDispatch(now)) continue;
                        watchedRoot.pendingEvents.removeIndex(j);
                        --j;
                        --eventCount;
                    }
                }
                NioFileWatcher.threadPoolExecutor.submit(this);
            }
        });
    }

    @Override
    public int addFolderWatch(AssetFolderTreeNode folderNode, String path, FileWatchListener fileWatchListener, int maxDepth, int maxFiles, int maxKeys) {
        int watchId = this.nextWatchId;
        threadPoolExecutor.submit(new Runnable() {
            @Override
            public void run() {
                try {
                    NioWatchedRootFolder rootFolder = new NioWatchedRootFolder(NioFileWatcher.this, folderNode, watchId, path);
                    rootFolder.fileWatchListener = fileWatchListener;
                    rootFolder.registerRecursive(fileSystem.getPath(path), 0, maxDepth, maxFiles, maxKeys);
                    rootFolders.put(watchId, rootFolder);
                }
                catch (Throwable e) {
                    EditorGlobals.logWarning("Failed to add folder watch: " + path, e);
                }
            }
        });
        return this.nextWatchId++;
    }

    @Override
    public void removeFolderWatch(int watchId) {
        threadPoolExecutor.submit(new Runnable() {
            @Override
            public void run() {
                NioWatchedRootFolder rootFolder = rootFolders.remove(watchId);
                if (rootFolder != null) {
                    for (NioWatchKeyEntry keyEntry : rootFolder.keyEntries) {
                        if (!keyEntry.rootFolders.removeValue(rootFolder, true) || keyEntry.rootFolders.notEmpty()) continue;
                        rootFolder.watcher.keyEntries.remove(keyEntry.watchKey);
                        rootFolder.watcher.keyPaths.remove(keyEntry.watchKey);
                        keyEntry.watchKey.cancel();
                    }
                }
            }
        });
    }

    static final class FileChangeDebounceEntry extends PendingFileWatchEvent {
        private String folderPath;
        private long lastSize;
        private NioFileWatcher watcher;

        public FileChangeDebounceEntry(NioFileWatcher nioFileWatcher, String folder, String fileName, WatchEvent.Kind<Path> kind, NioWatchedRootFolder rootFolder) {
            super(fileName, kind, rootFolder);
            this.watcher = nioFileWatcher;
            this.folderPath = folder;
            this.lastSize = new File(folder, fileName).length();
        }

        @Override
        public boolean tryDispatch(long now) {
            if (now - this.timestamp < 150L) {
                return false;
            }
            if (!this.isOldestForPath(true)) {
                return false;
            }
            long size = new File(this.folderPath, this.path).length();
            if (size != this.lastSize) {
                this.lastSize = size;
                this.timestamp = System.currentTimeMillis();
                return false;
            }
            if (this.watcher.rootFolders.containsKey(this.rootFolder.watchId)) {
                if (this.kind == StandardWatchEventKinds.ENTRY_CREATE) {
                    this.rootFolder.fileWatchListener.onFileCreated(this.path);
                } else if (this.kind == StandardWatchEventKinds.ENTRY_MODIFY) {
                    this.rootFolder.fileWatchListener.onFileModified(this.path);
                }
            }
            return true;
        }
    }

    static final class FileCreateDebounceEntry extends PendingFileWatchEvent {
        private NioFileWatcher fileWatcher;

        public FileCreateDebounceEntry(NioFileWatcher nioFileWatcher, String path, WatchEvent.Kind<Path> kind, NioWatchedRootFolder rootFolder) {
            super(path, kind, rootFolder);
            this.fileWatcher = nioFileWatcher;
        }

        @Override
        public boolean tryDispatch(long now) {
            if (now - this.timestamp < 10L) {
                return false;
            }
            if (!this.isOldestForPath(false)) {
                return false;
            }
            if (this.fileWatcher.rootFolders.containsKey(this.rootFolder.watchId)) {
                if (this.kind == StandardWatchEventKinds.ENTRY_DELETE) {
                    this.rootFolder.fileWatchListener.onFileDeleted(this.path);
                } else if (this.kind == StandardWatchEventKinds.ENTRY_CREATE) {
                    this.rootFolder.fileWatchListener.onFileCreated(this.path);
                } else if (this.kind == StandardWatchEventKinds.ENTRY_MODIFY) {
                    this.rootFolder.fileWatchListener.onFileModified(this.path);
                }
            }
            return true;
        }
    }

    static final class FileDeleteDebounceEntry extends PendingFileWatchEvent {
        private NioFileWatcher fileWatcher;

        public FileDeleteDebounceEntry(NioFileWatcher nioFileWatcher, String path, NioWatchedRootFolder rootFolder) {
            super(path, StandardWatchEventKinds.ENTRY_DELETE, rootFolder);
            this.fileWatcher = nioFileWatcher;
        }

        @Override
        public boolean tryDispatch(long now) {
            if (now - this.timestamp < 10L) {
                return false;
            }
            if (!this.isOldestForPath(true)) {
                return false;
            }
            if (this.fileWatcher.rootFolders.containsKey(this.rootFolder.watchId)) {
                this.rootFolder.fileWatchListener.onFileDeleted(this.path);
            }
            return true;
        }
    }
}
