package com.ownProject.rigflow.editor.model;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.CharArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.undo.UndoManager;

public class TreeFolderModel extends EditorModelBase implements OrderableModel, DeletableModel, SelectableModel {
    @ModelField(id=1001, group="identity")
    public boolean expanded;
    @ModelField(id=1002, group="identity")
    public String name;
    @ModelField(id=1003, group="identity")
    public SkeletonModel skeleton;
    @ModelField(id=1004, group="identity")
    public TreeFolderModel treeFolderModel;
    @ModelField(id=4001, group="collection")
    public Array<TreeFolderModel> subfolders;
    @ModelField(id=4002, group="collection")
    public Array<HierarchyModel> items;
    public TreeFolderNodeModel treeNodeModel;

    public TreeFolderModel() {
    }

    public TreeFolderModel(String name, SkeletonModel skeleton, TreeFolderModel parentFolder) {
        this.name = name;
        this.skeleton = skeleton;
        this.treeFolderModel = parentFolder;
        this.subfolders = new Array<>(0);
        this.items = new Array<>(1);
    }

    public void recoverIntoRoot(TreeFolderModel targetRoot, String typeName) {
        TreeFolderModel rootCandidate = this;
        while (rootCandidate.name != null && rootCandidate.treeFolderModel != null) {
            rootCandidate = rootCandidate.treeFolderModel;
        }
        if (rootCandidate == targetRoot) {
            return;
        }
        if (rootCandidate.name == null) {
            for (TreeFolderModel subFolder : rootCandidate.subfolders) {
                targetRoot.addFolder(subFolder);
                ProjectIO.addWarning("Recovered " + typeName + " folder: " + EditorGlobals.describeFolder(subFolder));
            }
            for (HierarchyModel recoveredItem : rootCandidate.items) {
                targetRoot.addItem(recoveredItem, false);
                if (recoveredItem instanceof AnimationModel) {
                    ProjectIO.addWarning("Recovered animation with incorrect folder: " + EditorGlobals.describeAnimation((AnimationModel)recoveredItem));
                    continue;
                }
                if (recoveredItem instanceof EventModel) {
                    ProjectIO.addWarning("Recovered event with incorrect folder: " + EditorGlobals.describeEvent((EventModel)recoveredItem));
                    continue;
                }
                if (!(recoveredItem instanceof SkinModel)) continue;
                ProjectIO.addWarning("Recovered skin with incorrect folder: " + EditorGlobals.describeSkin((SkinModel)recoveredItem));
            }
        } else {
            targetRoot.addFolder(rootCandidate);
            ProjectIO.addWarning("Recovered " + typeName + " folder: " + EditorGlobals.describeFolder(rootCandidate));
        }
    }

    public TreeFolderModel getRoot() {
        TreeFolderModel current = this;
        while (current.treeFolderModel != null) {
            current = current.treeFolderModel;
        }
        return current;
    }

    public boolean isRoot() {
        return this.treeFolderModel == null;
    }

    public boolean isDescendantOf(TreeFolderModel ancestor) {
        TreeFolderModel current = this;
        while (current.treeFolderModel != null) {
            if (current == ancestor) {
                return true;
            }
            current = current.treeFolderModel;
        }
        return false;
    }

    @Override
    public String getItemName() {
        return this.name;
    }

    @Override
    public void setItemName(String newName, boolean sortAndNotify) {
        if (this.isRoot()) {
            throw new RuntimeException();
        }
        this.name = newName;
        if (sortAndNotify) {
            EditorGlobals.recordAndSort(this.treeFolderModel.subfolders);
            ModelUiBridge.markFolderTreesDirty(this);
        }
    }

    @Override
    public Array getNameSiblings() {
        if (this.treeFolderModel != null) {
            return this.treeFolderModel.subfolders;
        }
        return EditorGlobals.emptyArray;
    }

    public void addItem(HierarchyModel item, boolean recordUndo) {
        TreeFolderModel oldFolder = item.getFolder();
        if (oldFolder != null) {
            UndoManager.record(oldFolder.items);
            oldFolder.items.removeValue(item, true);
        }
        if (recordUndo) {
            UndoManager.record(item);
        }
        item.setFolder(this);
        UndoManager.record(this.items);
        this.items.add(item);
        if (item.getItemName() != null) {
            EditorGlobals.refreshItemName(item);
        }
        ModelUiBridge.markFolderTreesDirty(this);
    }

    public TreeFolderModel addItemAtPath(String fullPath, HierarchyModel item, boolean recordUndo) {
        FolderPathParts splitPath = new FolderPathParts(fullPath);
        TreeFolderModel targetFolder = this.addItemInFolderPath(splitPath.folderPath, item, recordUndo);
        item.setItemName(splitPath.itemName, true);
        return targetFolder;
    }

    public TreeFolderModel addItemInFolderPath(String folderPath, HierarchyModel item, boolean recordUndo) {
        if (!this.isRoot()) {
            throw new RuntimeException();
        }
        TreeFolderModel currentFolder = this;
        if (!folderPath.isEmpty()) {
            String[] segments = folderPath.split("/");
            int segmentCount = segments.length;
            for (int j = 0; j < segmentCount; ++j) {
                String segmentName = segments[j];
                TreeFolderModel childFolder = currentFolder.findFolder(segmentName);
                if (childFolder == null) {
                    childFolder = new TreeFolderModel(segmentName, this.skeleton, currentFolder);
                    currentFolder.addFolder(childFolder);
                }
                currentFolder = childFolder;
            }
        }
        currentFolder.addItem(item, recordUndo);
        return currentFolder;
    }

    public void removeItem(HierarchyModel item) {
        UndoManager.record(this.items);
        this.items.removeValue(item, true);
        ModelUiBridge.markFolderTreesDirty(this);
    }

    public void addFolder(TreeFolderModel folder) {
        UndoManager.record(folder.treeFolderModel.subfolders);
        folder.treeFolderModel.subfolders.removeValue(folder, true);
        UndoManager.record(folder);
        folder.treeFolderModel = this;
        UndoManager.record(this.subfolders);
        this.subfolders.add(folder);
        EditorGlobals.refreshItemName(folder);
        ModelUiBridge.markFolderTreesDirty(this);
    }

    @Override
    public void delete() {
        if (this.isRoot()) {
            throw new RuntimeException();
        }
        try (ModelChangeScope scope = ModelChangeScope.begin()) {
            UndoManager.record(this.treeFolderModel.subfolders);
            this.treeFolderModel.subfolders.removeValue(this, true);
            for (TreeFolderModel subFolder : new Array<TreeFolderModel>(this.subfolders)) {
                subFolder.delete();
            }
            for (HierarchyModel childItem : new Array<HierarchyModel>(this.items)) {
                childItem.delete();
            }
            ModelUiBridge.markFolderTreesDirty(this);
        }
    }

    public TreeFolderModel findFolder(String folderName) {
        for (TreeFolderModel subFolder : this.subfolders) {
            if (!subFolder.name.equals(folderName)) continue;
            return subFolder;
        }
        return null;
    }

    public TreeFolderModel findFolderForPath(String itemPath) {
        FolderPathParts pathParts = new FolderPathParts(itemPath);
        TreeFolderModel currentFolder = this;
        if (!pathParts.folderPath.isEmpty()) {
            String[] segments = pathParts.folderPath.split("/");
            int segmentCount = segments.length;
            for (int j = 0; j < segmentCount; ++j) {
                String segmentName = segments[j];
                currentFolder = currentFolder.findFolder(segmentName);
                if (currentFolder != null) continue;
                return null;
            }
        }
        return currentFolder;
    }

    public HierarchyModel findItem(String itemName) {
        for (HierarchyModel item : this.items) {
            if (!item.getItemName().equals(itemName)) continue;
            return item;
        }
        return null;
    }

    public HierarchyModel findItemByPath(String itemPath) {
        FolderPathParts splitPath = new FolderPathParts(itemPath);
        TreeFolderModel currentFolder = this;
        if (!splitPath.folderPath.isEmpty()) {
            String[] segments = splitPath.folderPath.split("/");
            int segmentCount = segments.length;
            for (int j = 0; j < segmentCount; ++j) {
                String segmentName = segments[j];
                currentFolder = currentFolder.findFolder(segmentName);
                if (currentFolder != null) continue;
                return null;
            }
        }
        return currentFolder.findItem(splitPath.itemName);
    }

    @Override
    public SkeletonModel getActiveSkeleton() {
        return this.skeleton;
    }

    public String getPath() {
        CharArray builder = new CharArray(32);
        this.appendPath(builder);
        return builder.toString();
    }

    private void appendPath(CharArray builder) {
        if (this.treeFolderModel == null) {
            return;
        }
        if (this.treeFolderModel.treeFolderModel != null) {
            this.treeFolderModel.appendPath(builder);
        }
        String folderName = this.name;
        builder.append(folderName);
        char separator = '/';
        builder.append(separator);
    }

    @Override
    public boolean isExpanded() {
        return this.expanded;
    }

    @Override
    public void setExpanded(boolean expanded) {
        this.expanded = expanded;
    }

    public void collapseAll() {
        this.setExpanded(false);
        for (TreeFolderModel subFolder : this.subfolders) {
            subFolder.collapseAll();
        }
    }

    public static TreeFolderModel createRoot(SkeletonModel skeleton, TreeFolderNodeModel nodeModel) {
        TreeFolderModel rootFolder = new TreeFolderModel();
        rootFolder.skeleton = skeleton;
        rootFolder.subfolders = new Array<>();
        rootFolder.items = new Array<>();
        rootFolder.treeNodeModel = nodeModel;
        return rootFolder;
    }
}

