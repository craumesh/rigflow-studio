package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.OrderedSet;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

/**
 * Reentrant thread-confined scope that coalesces repeated model-to-UI invalidations and deduplicates repeated
 * notifications across nested model mutations (such as recursive bone/slot deletion or batch tree drops),
 * dispatching them once when the outermost scope closes.
 */
public final class ModelChangeScope implements AutoCloseable {
    private static int depth;
    private static boolean dopesheetRowsDirty;
    private static boolean toolbarDirty;
    private static boolean audioKeyListDirty;
    private static final UnstableOrderedSet<SkeletonModel> dirtyAnimationTrees = new UnstableOrderedSet<>();
    private static final UnstableOrderedSet<SkeletonModel> dirtySkinTrees = new UnstableOrderedSet<>();
    private static final UnstableOrderedSet<TreeFolderModel> dirtyFolderTrees = new UnstableOrderedSet<>();
    private static final OrderedSet<String> pendingToasts = new OrderedSet<>();
    private static final OrderedSet<String> pendingStickyToasts = new OrderedSet<>();

    private boolean closed;

    private ModelChangeScope() {
    }

    public static ModelChangeScope begin() {
        ++depth;
        return new ModelChangeScope();
    }

    public static boolean isActive() {
        return depth > 0;
    }

    public static int getDepth() {
        return depth;
    }

    static void markDopesheetRowsDirty() {
        dopesheetRowsDirty = true;
    }

    static void markToolbarDirty() {
        toolbarDirty = true;
    }

    static void markAudioKeyListDirty() {
        audioKeyListDirty = true;
    }

    static void queueAnimationTreeDirty(SkeletonModel skeleton) {
        if (skeleton != null) {
            dirtyAnimationTrees.add(skeleton);
        }
    }

    static void queueSkinTreeDirty(SkeletonModel skeleton) {
        if (skeleton != null) {
            dirtySkinTrees.add(skeleton);
        }
    }

    static void queueFolderTreeDirty(TreeFolderModel folder) {
        if (folder != null) {
            dirtyFolderTrees.add(folder);
        }
    }

    static void queueToast(String localizedMessage) {
        if (localizedMessage != null) {
            pendingToasts.add(localizedMessage);
        }
    }

    static void queueStickyToast(String localizedMessage) {
        if (localizedMessage != null) {
            pendingStickyToasts.add(localizedMessage);
        }
    }

    @Override
    public void close() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        if (depth > 0) {
            --depth;
        }
        if (depth == 0) {
            flush();
        }
    }

    private static void flush() {
        boolean flushDopesheetRows = dopesheetRowsDirty;
        boolean flushToolbar = toolbarDirty;
        boolean flushAudioKeyList = audioKeyListDirty;
        dopesheetRowsDirty = false;
        toolbarDirty = false;
        audioKeyListDirty = false;

        Array<TreeFolderModel> folders = snapshotAndClear(dirtyFolderTrees);
        Array<SkeletonModel> animations = snapshotAndClear(dirtyAnimationTrees);
        Array<SkeletonModel> skins = snapshotAndClear(dirtySkinTrees);
        Array<String> toasts = snapshotAndClear(pendingToasts);
        Array<String> stickyToasts = snapshotAndClear(pendingStickyToasts);

        ModelUiPort port = ModelUiBridge.getPort();
        if (folders != null) {
            for (int i = 0, n = folders.size; i < n; ++i) {
                port.markFolderTreesDirty(folders.get(i));
            }
        }
        if (animations != null) {
            for (int i = 0, n = animations.size; i < n; ++i) {
                port.markAnimationTreesDirty(animations.get(i));
            }
        }
        if (skins != null) {
            for (int i = 0, n = skins.size; i < n; ++i) {
                port.markSkinTreesDirty(skins.get(i));
            }
        }
        if (flushAudioKeyList) {
            port.invalidateAudioKeyList();
        }
        if (flushDopesheetRows) {
            port.rebuildDopesheetRows();
        }
        if (flushToolbar) {
            port.updateToolbar();
        }
        if (toasts != null) {
            for (int i = 0, n = toasts.size; i < n; ++i) {
                port.showToast(toasts.get(i));
            }
        }
        if (stickyToasts != null) {
            for (int i = 0, n = stickyToasts.size; i < n; ++i) {
                port.showStickyToast(stickyToasts.get(i));
            }
        }
    }

    private static <T> Array<T> snapshotAndClear(OrderedSet<T> set) {
        if (set.isEmpty()) {
            return null;
        }
        Array<T> snapshot = new Array<>(set.size);
        for (T item : set) {
            snapshot.add(item);
        }
        set.clear();
        return snapshot;
    }
}
