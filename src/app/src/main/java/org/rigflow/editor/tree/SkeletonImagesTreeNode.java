package org.rigflow.editor.tree;

import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.images.ImageFileItem;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.ui.filebrowser.FileBrowserItem;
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

