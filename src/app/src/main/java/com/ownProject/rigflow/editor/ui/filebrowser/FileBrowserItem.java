package com.ownProject.rigflow.editor.ui.filebrowser;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.tree.AssetFolderTreeNode;
import com.ownProject.rigflow.editor.tree.AssetTreeItem;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;

public abstract class FileBrowserItem extends AssetTreeItem {
    public volatile String loadedPath;
    public volatile boolean loadFailed;
    private ItemTreeNode itemNode;
    public boolean isUsed;
    public final AssetFolderTreeNode folderNode;

    public FileBrowserItem(AssetFolderTreeNode node) {
        super(node);
        this.folderNode = node;
    }

    @Override
    public ItemTreeNode getItemTreeNode(boolean onlyIfAttached) {
        if (onlyIfAttached && (this.itemNode == null || this.itemNode.getTree() == null)) {
            return null;
        }
        if (this.itemNode == null) {
            this.folderNode.createFileNode(this);
        }
        return this.itemNode;
    }

    @Override
    public void setItemTreeNode(ItemTreeNode itemTreeNode) {
        if (this.itemNode == null) {
            this.itemNode = itemTreeNode;
            return;
        }
        if (itemTreeNode != null) {
            throw new IllegalArgumentException();
        }
    }

    public final synchronized boolean startLoading() {
        if (this.loadedPath != null) {
            return false;
        }
        FileHandle file = this.folderNode.fileHandle;
        if (file == null) {
            return false;
        }
        this.loadedPath = file.child(this.relativePath).path();
        this.loadAsset();
        return true;
    }

    public final synchronized void unload() {
        if (this.loadedPath == null) {
            return;
        }
        this.unloadAsset();
        this.loadedPath = null;
    }

    protected abstract void loadAsset();

    protected abstract void unloadAsset();
}

