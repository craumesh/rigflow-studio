package com.ownProject.rigflow.editor.files;

import com.badlogic.gdx.utils.Array;
import java.nio.file.WatchKey;

final class NioWatchKeyEntry {
    final WatchKey watchKey;
    final Array<NioWatchedRootFolder> rootFolders = new Array<>();

    public NioWatchKeyEntry(WatchKey watchKey) {
        this.watchKey = watchKey;
    }
}

