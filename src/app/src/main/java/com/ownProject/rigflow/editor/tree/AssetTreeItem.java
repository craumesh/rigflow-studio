package com.ownProject.rigflow.editor.tree;

import com.ownProject.rigflow.editor.model.DrawOrderModel;
import com.ownProject.rigflow.editor.model.NamedItem;

public abstract class AssetTreeItem extends DrawOrderModel implements NamedItem {
    public String parentPath;
    public String name;
    public String extension;
    public String relativePath;
    public final AssetFolderTreeNode assetFolderNode;

    public AssetTreeItem(AssetFolderTreeNode assetFolderNode) {
        this.assetFolderNode = assetFolderNode;
    }

    @Override
    public String getItemName() {
        return this.name;
    }
}

