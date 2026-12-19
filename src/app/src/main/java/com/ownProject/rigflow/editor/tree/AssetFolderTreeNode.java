package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.scenes.scene2d.ui.Tree;
import com.badlogic.gdx.scenes.scene2d.ui.Tree.Node;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.Sort;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.images.FileLoadFailedOverlayDrawable;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TreeFolderNodeModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowserItem;
import java.io.File;
import java.util.Comparator;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicInteger;

public abstract class AssetFolderTreeNode extends ItemTreeNode {
    static Comparator<Object> nameComparator = new Comparator<Object>() {
        @Override
        public int compare(Object a, Object b) {
            int order = this.getTypeOrder(a) - this.getTypeOrder(b);
            if (order != 0) {
                return order;
            }
            if (a instanceof NamedItem) {
                return ((NamedItem)a).getItemName().compareTo(((NamedItem)b).getItemName());
            }
            return 0;
        }

        private int getTypeOrder(Object item) {
            Class<?> classValue = item.getClass();
            if (classValue == AssetTreeFolderItem.class) {
                return 0;
            }
            if (classValue == FileBrowserItem.class) {
                return 1;
            }
            return 2;
        }
    };
    private static Comparator<Object> nodeComparator = new Comparator<Object>() {
        @Override
        public int compare(Object a, Object b) {
            return AssetFolderTreeNode.nameComparator.compare(((ItemTreeNode)a).getValue(), ((ItemTreeNode)b).getValue());
        }
    };
    static final ObjectMap<Class<?>, AtomicInteger> pendingLoads = new ObjectMap<>();
    private static final ThreadPoolExecutor loadExecutor = EditorGlobals.createThreadPool(1, 300, "Files", true, false);
    static final Array<String> tempPathParts = new Array<>(String.class);
    static final StringBuilder tempPathBuilder = new StringBuilder(256);
    public final SkeletonModel skeletonModel;
    boolean usesAssetManager;
    boolean keepExtension;
    final Drawable drawable;
    final Drawable unusedDrawable;
    private Sort sort = new Sort();
    private int watchId = -1;
    public volatile FileHandle fileHandle;
    int depth;
    int fileCount;
    volatile boolean isLoading;
    public final ObjectMap<String, ItemTreeNode> nodesByPath = new ObjectMap<>();

    public AssetFolderTreeNode(SkeletonModel skeleton, String iconName, String label, boolean waitForAssets, boolean showExtensions) {
        super(EditorGlobals.ui.treePanel, iconName + "Root", new TreeFolderNodeModel(), null, false, label);
        this.skeletonModel = skeleton;
        this.usesAssetManager = waitForAssets;
        this.keepExtension = showExtensions;
        this.drawable = EditorGlobals.skin.getDrawable(iconName);
        this.unusedDrawable = EditorGlobals.skin.getDrawable(iconName + "Unused");
    }

    final void sortNodes(Array<ItemTreeNode> nodes) {
        synchronized (this.sort) {
            // <Object>: Array.items is an Object[] at run time (scene2d creates node arrays without a component type);
            // with T inferred as ItemTreeNode, the JDK 25 javac casts it to ItemTreeNode[] (javac 8 did not), which throws
            // ClassCastException.
            this.sort.<Object>sort(nodes.items, nodeComparator, 0, nodes.size);
        }
    }

    final Array<AssetTreeItem> scanFolder(AssetTreeFolderItem parentFolder, FileHandle root) {
        String folderPath = parentFolder == null ? "" : parentFolder.parentPath + parentFolder.name + "/";
        Array<AssetTreeItem> items = new Array<>();
        for (FileHandle file : Gdx.files.absolute(root + "/" + folderPath).list()) {
            if (root != this.fileHandle) break;
            if (file.isDirectory() && this.depth < this.getMaxDepth()) {
                AssetTreeFolderItem folderItem = new AssetTreeFolderItem(this);
                folderItem.name = file.name();
                folderItem.parentPath = folderPath;
                folderItem.extension = "";
                folderItem.relativePath = folderItem.parentPath + folderItem.name;
                ++this.fileCount;
                ++this.depth;
                folderItem.children.addAll(this.scanFolder(folderItem, root));
                --this.depth;
                if (folderItem.children.notEmpty()) {
                    items.add(folderItem);
                }
            } else {
                if (!this.acceptsFile(file.path())) continue;
                FileBrowserItem fileBrowserItem = this.createFileItem();
                fileBrowserItem.parentPath = folderPath;
                if (this.keepExtension) {
                    fileBrowserItem.name = file.name();
                    fileBrowserItem.extension = "";
                    fileBrowserItem.relativePath = fileBrowserItem.parentPath + fileBrowserItem.name;
                } else {
                    fileBrowserItem.name = file.nameWithoutExtension();
                    fileBrowserItem.extension = EditorGlobals.getExtension(file.name());
                    fileBrowserItem.relativePath = fileBrowserItem.parentPath + fileBrowserItem.name + fileBrowserItem.extension;
                }
                ++this.fileCount;
                items.add(fileBrowserItem);
            }
            if (this.fileCount > this.getMaxFileCount()) break;
        }
        synchronized (this.sort) {
            // <Object>: items.items is an Object[] (new Array<>() has no component type); see sortNodes.
            this.sort.<Object>sort(items.items, nameComparator, 0, items.size);
        }
        return items;
    }

    public final ItemTreeNode createFileNode(FileBrowserItem fileBrowserItem) {
        return new ItemTreeNode(this.treePanel, new FileLoadFailedOverlayDrawable(new TreeNodeIconDrawable() {
            @Override
            public Drawable getDrawable() {
                return fileBrowserItem.isUsed ? drawable : unusedDrawable;
            }
        }, fileBrowserItem), fileBrowserItem, null, false, fileBrowserItem.name);
    }

    public final void clearItemFlags(ItemTreeNode itemTreeNode) {
        Object data = itemTreeNode.getValue();
        if (itemTreeNode.getValue() instanceof FileBrowserItem) {
            ((FileBrowserItem)data).isUsed = false;
        } else {
            Object[] children = itemTreeNode.getChildren().items;
            int childCount = itemTreeNode.getChildren().size;
            for (int j = 0; j < childCount; ++j) {
                this.clearItemFlags((ItemTreeNode)children[j]);
            }
        }
    }

    protected abstract String getFolderPath();

    public abstract boolean acceptsFile(String path);

    protected abstract FileBrowserItem createFileItem();

    protected abstract boolean isLimited();

    public final FileHandle getFile() {
        return AssetFolderTreeNode.resolveFolder(this.skeletonModel, this.getFolderPath());
    }

    public static FileHandle resolveFolder(SkeletonModel skeleton, String path) {
        FileHandle result = null;
        if (skeleton.project.filePath != null) {
            FileHandle projectRelative = new FileHandle(new File(skeleton.project.filePath).getAbsolutePath()).parent().child(path);
            if (projectRelative.exists()) {
                result = projectRelative;
            }
        }
        if (result == null && path.length() > 0 && EditorGlobals.isAbsolutePath(path)) {
            FileHandle absolute = new FileHandle(new File(path).getAbsolutePath());
            if (absolute.exists()) {
                result = absolute;
            }
        }
        return result;
    }

    public final void reloadAndWait(int timeoutMillis, int assetWaitMillis) {
        this.loadAsync();
        boolean loaded = AssetFolderTreeNode.waitForLoads(timeoutMillis, this.getClass());
        this.skeletonModel.updateRuntimeSkeleton(false, false);
        if (loaded && this.usesAssetManager) {
            EditorGlobals.ui.assetManager.update(assetWaitMillis);
        }
    }

    final String formatName(String fileName) {
        return this.keepExtension ? fileName : EditorGlobals.removeExtension(fileName);
    }

    public final synchronized void loadAsync() {
        if (this.isLoading) {
            return;
        }
        Array<Object> expandedObjects = new Array<>();
        if (this.isExpanded() && !AssetFolderTreeNode.findExpandedValues(this.getChildren(), expandedObjects)) {
            expandedObjects.add(this.getValue());
        }
        this.unload();
        FileHandle file = this.getFile();
        this.fileHandle = file;
        if (file != null) {
            String folderPath = file.path();
            this.watchId = EditorGlobals.editor.fileWatcher.addFolderWatch(this, folderPath, new AssetFolderWatchListener(this, file, folderPath), this.getMaxDepth(), this.getMaxFileCount(), this.isLimited() ? 128 : Integer.MAX_VALUE);
            AtomicInteger pendingCount = pendingLoads.get(this.getClass());
            if (pendingCount == null) {
                pendingCount = new AtomicInteger();
                pendingLoads.put(this.getClass(), pendingCount);
            }
            pendingCount.incrementAndGet();
            this.isLoading = true;
            loadExecutor.execute(new AssetFolderScanTask(this, file, expandedObjects));
        }
    }

    private int getMaxFileCount() {
        return this.isLimited() ? 2000 : Integer.MAX_VALUE;
    }

    private int getMaxDepth() {
        return this.isLimited() ? 16 : Integer.MAX_VALUE;
    }

    @Override
    public final void updateWidgets() {
        super.updateWidgets();
        FileHandle folder = this.fileHandle;
        if (folder != null) {
            if (folder.exists()) {
                return;
            }
            this.unload();
        }
        if (EditorGlobals.editor.project.filePath != null && Gdx.files.absolute(new File(EditorGlobals.editor.project.filePath).getAbsolutePath()).parent().child(this.getFolderPath()).exists()) {
            this.loadAsync();
            return;
        }
        if (this.fileHandle == null && Gdx.files.absolute(new File(this.getFolderPath()).getAbsolutePath()).exists()) {
            this.loadAsync();
        }
    }

    public final ItemTreeNode getNodeByPath(String path) {
        synchronized (this.nodesByPath) {
            return this.nodesByPath.get(path);
        }
    }

    ItemTreeNode findParentNode(String path, boolean matchFolders, boolean matchFiles, Array<String> parts, StringBuilder pathBuilder) {
        ItemTreeNode existing = this.getNodeByPath(path);
        if (existing != null) {
            return existing;
        }
        parts.clear();
        int segmentStart = 0;
        int limit = path.length();
        for (int j = 0; j < limit; ++j) {
            if (path.charAt(j) != '/') continue;
            parts.add(path.substring(segmentStart, j));
            segmentStart = j + 1;
        }
        if (segmentStart != limit) {
            parts.add(path.substring(segmentStart, limit));
        }
        if (parts.size == 1) {
            return this;
        }
        Object[] partItems = parts.items;
        ItemTreeNode node = this;
        int partCount = parts.size;
        for (int partIndex = 0; partIndex < partCount; ++partIndex) {
            String part = (String)partItems[partIndex];
            if (part.equals(".")) continue;
            boolean isLast = partIndex == partCount - 1;
            if (isLast && !this.keepExtension) {
                part = EditorGlobals.getNameWithoutExtension(path);
            }
            Array<ItemTreeNode> childNodes = node.getChildren();
            Object[] children = childNodes.items;
            int childCount = childNodes.size;
            ItemTreeNode matchingChild = null;
            for (int j = 0; j < childCount; ++j) {
                ItemTreeNode itemTreeNode = (ItemTreeNode)children[j];
                Object value = itemTreeNode.getValue();
                String childName = null;
                if (isLast && value instanceof FileBrowserItem) {
                    if (!matchFiles) continue;
                    childName = ((FileBrowserItem)value).name;
                }
                if (value instanceof AssetTreeFolderItem) {
                    if (isLast && !matchFolders) continue;
                    childName = ((AssetTreeFolderItem)value).name;
                }
                if (!part.equals(childName)) continue;
                if (partIndex == partCount - 2) {
                    return itemTreeNode;
                }
                matchingChild = itemTreeNode;
                break;
            }
            if (matchingChild != null) {
                node = matchingChild;
                continue;
            }
            if (partIndex > 0) {
                pathBuilder.append("/");
            }
            AssetTreeFolderItem folderItem = new AssetTreeFolderItem(this);
            folderItem.name = part;
            folderItem.parentPath = pathBuilder.toString();
            folderItem.extension = "";
            folderItem.relativePath = folderItem.parentPath + folderItem.name;
            ItemTreeNode folderNode = new ItemTreeNode(this.treePanel, "icon-folder", folderItem, null, false, folderItem.name);
            node.add(folderNode);
            synchronized (this.nodesByPath) {
                this.nodesByPath.put(folderItem.parentPath + folderItem.name, folderNode);
            }
            this.sortNodes(node.getChildren());
            node.beginFilter(true);
            if (partIndex == partCount - 2) {
                return folderNode;
            }
            pathBuilder.append(part);
            node = folderNode;
        }
        return null;
    }

    public final void unload() {
        if (this.watchId != -1) {
            EditorGlobals.editor.fileWatcher.removeFolderWatch(this.watchId);
            this.watchId = -1;
            Gdx.graphics.requestRendering();
        }
        this.fileHandle = null;
        this.resetFileItems(this);
        this.clearChildren();
        synchronized (this.nodesByPath) {
            this.nodesByPath.clear(512);
        }
    }

    final void resetFileItems(ItemTreeNode root) {
        Object value = root.getValue();
        if (value instanceof FileBrowserItem) {
            ((FileBrowserItem)value).unload();
        }
        Array<ItemTreeNode> children = root.getChildren();
        int childCount = children.size;
        for (int j = 0; j < childCount; ++j) {
            ItemTreeNode child = children.get(j);
            this.resetFileItems(child);
        }
    }

    @Override
    public final void unlinkModels() {
    }

    @Override
    public final void beginFilter(boolean expanded) {
        if (expanded) {
            this.saveChildren(true);
        }
    }

    public static void reloadAll(int timeoutMillis, int assetWaitMillis) {
        Project project = EditorGlobals.editor.project;
        int skeletonCount = project.skeletons.size;
        for (int i = 0; i < skeletonCount; ++i) {
            SkeletonModel imagesSkeleton = project.skeletons.get(i);
            if (!imagesSkeleton.visible) continue;
            imagesSkeleton.imagesNode.loadAsync();
        }
        boolean loaded = AssetFolderTreeNode.waitForLoads(timeoutMillis, SkeletonImagesTreeNode.class);
        skeletonCount = project.skeletons.size;
        for (int i = 0; i < skeletonCount; ++i) {
            SkeletonModel visibleSkeleton = project.skeletons.get(i);
            if (!visibleSkeleton.visible) continue;
            project.skeletons.get(i).updateRuntimeSkeleton(false, false);
        }
        if (loaded) {
            EditorGlobals.ui.assetManager.update(assetWaitMillis);
        }
        skeletonCount = project.skeletons.size;
        for (int i = 0; i < skeletonCount; ++i) {
            SkeletonModel audioSkeleton = project.skeletons.get(i);
            if (!audioSkeleton.visible) continue;
            audioSkeleton.audioNode.loadAsync();
        }
    }

    public static boolean waitForLoads(int timeoutMillis, Class<?> nodeClass) {
        AtomicInteger pendingCount = pendingLoads.get(nodeClass);
        if (pendingCount == null) {
            Editor.window.executeRunnables();
            return true;
        }
        long deadline = System.currentTimeMillis() + timeoutMillis;
        boolean loaded = true;
        while (pendingCount.get() != 0) {
            long remaining = deadline - System.currentTimeMillis();
            if (remaining <= 0L) {
                loaded = false;
                break;
            }
            try {
                Thread.sleep(Math.min(remaining, 50L));
            }
            catch (InterruptedException ignored) {
                // keep polling until the loads finish or the deadline passes
            }
        }
        Editor.window.executeRunnables();
        return loaded;
    }

    /** Same as libGDX's package-private {@code Tree.findExpandedValues(Array, Array)}. */
    private static boolean findExpandedValues(Array<Tree.Node> nodes, Array<Object> values) {
        for (int i = 0, n = nodes.size; i < n; i++) {
            Node node = nodes.get(i);
            if (node.isExpanded() && !findExpandedValues(node.getChildren(), values)) {
                values.add(node.getValue());
            }
        }
        return false;
    }

    static final class AssetFolderScanTask implements Runnable {
        final FileHandle folderHandle;
        final Array<Object> expandedValues;
        final AssetFolderTreeNode folderNode;

        AssetFolderScanTask(AssetFolderTreeNode folderNode, FileHandle folderHandle, Array<Object> expandedValues) {
            this.folderNode = folderNode;
            this.folderHandle = folderHandle;
            this.expandedValues = expandedValues;
        }

        @Override
        public void run() {
            this.folderNode.depth = 0;
            this.folderNode.fileCount = 0;
            Array<AssetTreeItem> scannedItems = this.folderNode.scanFolder(null, this.folderHandle);
            AssetFolderTreeNode.pendingLoads.get(this.folderNode.getClass()).decrementAndGet();
            Gdx.app.postRunnable(new Runnable() {
                @Override
                public void run() {
                    if (folderHandle == folderNode.fileHandle) {
                        Object[] itemArray = scannedItems.items;
                        int itemCount = scannedItems.size;
                        for (int j = 0; j < itemCount; ++j) {
                            AssetTreeItem item = (AssetTreeItem)itemArray[j];
                            ItemTreeNode itemTreeNode = item.getItemTreeNode(false);
                            folderNode.add(itemTreeNode);
                            folderNode.nodesByPath.put(item.parentPath + item.name, itemTreeNode);
                        }
                        folderNode.beginFilter(true);
                        folderNode.restoreExpandedValues(expandedValues);
                    }
                    folderNode.isLoading = false;
                }
            });
        }
    }
}
