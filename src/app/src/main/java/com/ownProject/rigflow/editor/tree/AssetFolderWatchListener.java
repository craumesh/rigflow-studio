package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.FileWatchListener;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowserItem;

final class AssetFolderWatchListener implements FileWatchListener {
    final FileHandle rootFolder;
    final String directoryPath;
    final AssetFolderTreeNode folderNode;

    AssetFolderWatchListener(AssetFolderTreeNode folderNode, FileHandle rootFolder, String path) {
        this.folderNode = folderNode;
        this.rootFolder = rootFolder;
        this.directoryPath = path;
    }

    @Override
    public void onFileCreated(String relativePath) {
        this.onFileModified(relativePath);
    }

    @Override
    public void onFileDeleted(String relativePath) {
        relativePath = relativePath.replace('\\', '/');
        Gdx.app.postRunnable(new AssetFileDeletedTask(this, relativePath));
    }

    @Override
    public void onFileModified(String relativePath) {
        relativePath = relativePath.replace('\\', '/');
        Gdx.app.postRunnable(new AssetFileChangedTask(this, relativePath));
    }

    boolean tryAddFileNode(String parentPath, String relativePath) {
        if (Gdx.files.absolute(parentPath).child(relativePath).isDirectory()) {
            return false;
        }
        if (!this.folderNode.acceptsFile(relativePath)) {
            return false;
        }
        if (this.folderNode.getNodeByPath(this.folderNode.formatName(relativePath)) != null) {
            return false;
        }
        boolean isDirectory = this.rootFolder.child(relativePath).isDirectory();
        String displayName = isDirectory ? relativePath : this.folderNode.formatName(relativePath);
        boolean isFile = !isDirectory;
        ItemTreeNode parentNode = this.folderNode;
        ItemTreeNode newNode;
        if (EditorGlobals.editor.mainThread == Thread.currentThread()) {
            AssetFolderTreeNode.tempPathBuilder.setLength(0);
            newNode = this.folderNode.findParentNode(displayName, isDirectory, isFile, AssetFolderTreeNode.tempPathParts, AssetFolderTreeNode.tempPathBuilder);
        } else {
            newNode = parentNode = this.folderNode.findParentNode(displayName, isDirectory, isFile, new Array<>(), new StringBuilder(128));
        }
        if (newNode == null) {
            return false;
        }
        FileBrowserItem fileBrowserItem = this.folderNode.createFileItem();
        fileBrowserItem.parentPath = EditorGlobals.getParentPath(relativePath);
        if (this.folderNode.keepExtension) {
            fileBrowserItem.name = EditorGlobals.getFileName(relativePath);
            fileBrowserItem.extension = "";
            fileBrowserItem.relativePath = fileBrowserItem.parentPath + fileBrowserItem.name;
        } else {
            fileBrowserItem.name = EditorGlobals.getNameWithoutExtension(relativePath);
            fileBrowserItem.extension = EditorGlobals.getExtension(relativePath);
            fileBrowserItem.relativePath = fileBrowserItem.parentPath + fileBrowserItem.name + fileBrowserItem.extension;
        }
        ItemTreeNode fileNode = this.folderNode.createFileNode(fileBrowserItem);
        parentNode.add(fileNode);
        synchronized (this.folderNode.nodesByPath) {
            this.folderNode.nodesByPath.put(fileBrowserItem.parentPath + fileBrowserItem.name, fileNode);
        }
        this.folderNode.sortNodes(parentNode.getChildren());
        parentNode.beginFilter(true);
        this.folderNode.skeletonModel.updateRuntimeSkeleton(false, false);
        if (this.folderNode.usesAssetManager) {
            EditorGlobals.ui.assetManager.update(150);
        }
        return true;
    }

    static final class AssetFileChangedTask implements Runnable {
        private String relativePath;
        private AssetFolderWatchListener listener;

        AssetFileChangedTask(AssetFolderWatchListener watchListener, String path) {
            this.listener = watchListener;
            this.relativePath = path;
        }

        @Override
        public void run() {
            if (this.listener.rootFolder != this.listener.folderNode.fileHandle) {
                return;
            }
            AssetFolderTreeNode folderNode = this.listener.folderNode;
            String path = this.relativePath;
            FileHandle file = Gdx.files.absolute(this.listener.rootFolder + "/" + path);
            if (file.isDirectory()) {
                String parentPath = Gdx.files.absolute(path).parent().path();
                ItemTreeNode parentNode = parentPath.equals("/") ? folderNode : folderNode.getNodeByPath(parentPath);
                if (parentNode != null && !(parentNode.getValue() instanceof FileBrowserItem) && folderNode.getNodeByPath(path) == null) {
                    folderNode.loadAsync();
                }
                return;
            }
            if (!this.listener.folderNode.acceptsFile(this.relativePath)) {
                return;
            }
            if (!this.listener.tryAddFileNode(this.listener.directoryPath, this.relativePath)) {
                ItemTreeNode fileNode = this.listener.folderNode.getNodeByPath(this.listener.folderNode.formatName(this.relativePath));
                if (fileNode == null || !(fileNode.getValue() instanceof FileBrowserItem)) {
                    return;
                }
                FileBrowserItem fileItem = (FileBrowserItem)fileNode.getValue();
                fileItem.unload();
                fileItem.loadFailed = false;
                this.listener.folderNode.skeletonModel.updateRuntimeSkeleton(false, false);
                if (this.listener.folderNode.usesAssetManager) {
                    EditorGlobals.ui.assetManager.update(150);
                }
            }
        }
    }

    static final class AssetFileDeletedTask implements Runnable {
        private String fileName;
        private AssetFolderWatchListener watchListener;

        AssetFileDeletedTask(AssetFolderWatchListener helper, String name) {
            this.watchListener = helper;
            this.fileName = name;
        }

        @Override
        public void run() {
            if (this.watchListener.rootFolder != this.watchListener.folderNode.fileHandle) {
                return;
            }
            String nodePath = this.watchListener.folderNode.formatName(this.fileName);
            AssetFolderTreeNode folderNode = this.watchListener.folderNode;
            ItemTreeNode removedNode;
            synchronized (folderNode.nodesByPath) {
                removedNode = folderNode.getNodeByPath(nodePath);
                if (removedNode == null) {
                    return;
                }
                if (removedNode.getValue() instanceof FileBrowserItem) {
                    folderNode.nodesByPath.remove(nodePath);
                }
            }
            removedNode.remove();
            folderNode.resetFileItems(removedNode);
            ItemTreeNode parent = (ItemTreeNode)removedNode.getParent();
            while (parent != folderNode && !parent.hasChildren()) {
                parent.remove();
                parent = (ItemTreeNode)parent.getParent();
            }
        }
    }
}
