package com.ownProject.rigflow.editor.images;

import com.badlogic.gdx.assets.AssetLoaderParameters;
import com.badlogic.gdx.graphics.Texture;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.tree.SkeletonImagesTreeNode;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowserItem;

public class ImageFileItem extends FileBrowserItem {
    public final ImageFileTextureDrawable imageFileItemDrawable;
    public RegionAttachmentModel regionAttachmentModel;
    private SkeletonImagesTreeNode skeletonModelImagesTreeNode;

    public ImageFileItem(SkeletonImagesTreeNode imagesNode) {
        super(imagesNode);
        this.skeletonModelImagesTreeNode = imagesNode;
        this.imageFileItemDrawable = new ImageFileTextureDrawable(this);
    }

    @Override
    protected final void loadAsset() {
        ImageFileLoadParameters loadParams = new ImageFileLoadParameters();
        loadParams.imageFileItem = this;
        EditorGlobals.ui.assetManager.load(this.loadedPath, Texture.class, (AssetLoaderParameters)loadParams);
        synchronized (this.skeletonModelImagesTreeNode.skeletonModel.loadedImages) {
            if (!this.skeletonModelImagesTreeNode.skeletonModel.loadedImages.contains(this, true)) {
                this.skeletonModelImagesTreeNode.skeletonModel.loadedImages.add(this);
            }
        }
    }

    @Override
    protected final void unloadAsset() {
        try {
            EditorGlobals.ui.assetManager.unload(this.loadedPath);
        }
        catch (Throwable ignored) {
            // not loaded or already unloaded: nothing to release
        }
        synchronized (this.skeletonModelImagesTreeNode.skeletonModel.loadedImages) {
            if (!this.skeletonModelImagesTreeNode.skeletonModel.unloadingImages) {
                this.skeletonModelImagesTreeNode.skeletonModel.loadedImages.removeValue(this, true);
            }
        }
    }

    public final AttachmentModel createRootAttachmentModel() {
        return this.createAttachmentModel(this.skeletonModelImagesTreeNode.skeletonModel.bones.first());
    }

    public final AttachmentModel createAttachmentModel(BoneModel bone) {
        this.regionAttachmentModel = new RegionAttachmentModel();
        this.regionAttachmentModel.imageFileItem = this;
        this.regionAttachmentModel.name = "__drag";
        this.regionAttachmentModel.setImagePath(this.parentPath + this.name);
        this.regionAttachmentModel.slot = new SlotModel();
        this.regionAttachmentModel.slot.skeleton = this.skeletonModelImagesTreeNode.skeletonModel;
        this.regionAttachmentModel.slot.name = "__drag";
        this.regionAttachmentModel.slot.bone = bone;
        this.regionAttachmentModel.slot.activeAttachment = this.regionAttachmentModel;
        this.regionAttachmentModel.slot.syncRuntimeSlot();
        this.regionAttachmentModel.updateAttachment();
        return this.regionAttachmentModel;
    }
}

