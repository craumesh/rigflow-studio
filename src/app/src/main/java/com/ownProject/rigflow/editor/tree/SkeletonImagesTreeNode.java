package com.ownProject.rigflow.editor.tree;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.images.ImageFileItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowserItem;
import java.util.Locale;

public class SkeletonImagesTreeNode extends AssetFolderTreeNode {
    public SkeletonImagesTreeNode(SkeletonModel skeleton) {
        super(skeleton, "icon-image", EditorGlobals.localize("Images"), true, false);
    }

    @Override
    protected final String getFolderPath() {
        return this.skeletonModel.imagesPath;
    }

    @Override
    protected final FileBrowserItem createFileItem() {
        return new ImageFileItem(this);
    }

    @Override
    protected final boolean isLimited() {
        return this.skeletonModel.project.limitImageScanning;
    }

    @Override
    public final boolean acceptsFile(String fileName) {
        String lowerName = fileName.toLowerCase(Locale.ROOT);
        if (!(lowerName.endsWith(".png") || lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg"))) {
            return false;
        }
        String baseName = EditorGlobals.getNameWithoutExtension(lowerName);
        return baseName.length() != 0 && !baseName.equals("__drag");
    }
}

