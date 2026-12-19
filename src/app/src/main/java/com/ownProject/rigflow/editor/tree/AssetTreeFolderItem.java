package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.utils.Array;

class AssetTreeFolderItem extends AssetTreeItem {
    final Array<AssetTreeItem> children;
    private ItemTreeNode folderTreeNode;
    private AssetFolderTreeNode folderNode;

    AssetTreeFolderItem(AssetFolderTreeNode rootNode) {
        super(rootNode);
        this.folderNode = rootNode;
        this.children = new Array<>(0);
    }

    @Override
    public ItemTreeNode getItemTreeNode(boolean onlyIfAttached) {
        if (onlyIfAttached && (this.folderTreeNode == null || this.folderTreeNode.getTree() == null)) {
            return null;
        }
        if (this.folderTreeNode == null) {
            this.folderTreeNode = new ItemTreeNode(this.folderNode.treePanel, "icon-folder", this, null, false, this.name);
            synchronized (this.folderNode.nodesByPath) {
                Object[] childArray = this.children.items;
                int childCount = this.children.size;
                for (int j = 0; j < childCount; ++j) {
                    AssetTreeItem child = (AssetTreeItem)childArray[j];
                    String key = child.parentPath + child.name;
                    ItemTreeNode itemTreeNode = child.getItemTreeNode(false);
                    this.folderTreeNode.add(itemTreeNode);
                    this.folderNode.nodesByPath.put(key, itemTreeNode);
                }
                this.folderTreeNode.beginFilter(true);
            }
        }
        return this.folderTreeNode;
    }

    @Override
    public void setItemTreeNode(ItemTreeNode itemTreeNode) {
        if (this.folderTreeNode == null) {
            this.folderTreeNode = itemTreeNode;
            return;
        }
        if (itemTreeNode != null) {
            throw new IllegalArgumentException();
        }
    }

    public int hashCode() {
        int seed = 1;
        int hash = seed * 31 + this.assetFolderNode.hashCode();
        hash = hash * 31 + this.parentPath.hashCode();
        hash = hash * 31 + this.name.hashCode();
        hash = hash * 31 + this.extension.hashCode();
        return hash;
    }

    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null) {
            return false;
        }
        if (this.getClass() != other.getClass()) {
            return false;
        }
        AssetTreeFolderItem otherItem = (AssetTreeFolderItem)other;
        if (this.folderNode != otherItem.assetFolderNode) {
            return false;
        }
        if (!this.parentPath.equals(otherItem.parentPath)) {
            return false;
        }
        if (!this.name.equals(otherItem.name)) {
            return false;
        }
        return this.extension.equals(otherItem.extension);
    }
}

