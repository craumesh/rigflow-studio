package com.ownProject.rigflow.editor.files;

import java.nio.file.Path;
import java.nio.file.WatchEvent;

abstract class PendingFileWatchEvent {
    final String path;
    final WatchEvent.Kind<Path> kind;
    final NioWatchedRootFolder rootFolder;
    long timestamp = System.currentTimeMillis();

    public PendingFileWatchEvent(String path, WatchEvent.Kind<Path> kind, NioWatchedRootFolder rootFolder) {
        this.path = path;
        this.kind = kind;
        this.rootFolder = rootFolder;
        rootFolder.pendingEvents.add(this);
    }

    public abstract boolean tryDispatch(long now);

    public final boolean isOldestForPath(boolean isDelete) {
        int count = this.rootFolder.pendingEvents.size;
        for (int index = 0; index < count; ++index) {
            PendingFileWatchEvent other = this.rootFolder.pendingEvents.get(index);
            if (other == this) break;
            if (other.path.equals(this.path)) return false;
        }
        return true;
    }
}

