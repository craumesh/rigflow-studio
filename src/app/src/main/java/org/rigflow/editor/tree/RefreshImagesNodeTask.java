package org.rigflow.editor.tree;

import org.rigflow.editor.images.ImagesPropertyContainerRefreshChangeListener;

public final class RefreshImagesNodeTask implements Runnable {
    private ImagesPropertyContainerRefreshChangeListener refreshListener;

    public RefreshImagesNodeTask(ImagesPropertyContainerRefreshChangeListener listener) {
        this.refreshListener = listener;
    }

    @Override
    public void run() {
        this.refreshListener.imagesPropertyContainer.skeletonModelImagesTreeNode.reloadAndWait(150, 250);
    }
}

