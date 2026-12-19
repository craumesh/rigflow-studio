package com.ownProject.rigflow.editor.model;

/**
 * Central static bridge used by {@code editor.model} classes to interact with the active {@link ModelUiPort},
 * coalescing eligible invalidations and notifications when a {@link ModelChangeScope} is active.
 */
public final class ModelUiBridge {
    private static volatile ModelUiPort port = ModelUiPort.NOOP;

    private ModelUiBridge() {
    }

    public static ModelUiPort getPort() {
        return port;
    }

    public static ModelUiPort setPort(ModelUiPort newPort) {
        ModelUiPort previous = port;
        port = newPort != null ? newPort : ModelUiPort.NOOP;
        return previous;
    }

    public static void rebuildDopesheetRows() {
        if (ModelChangeScope.isActive()) {
            ModelChangeScope.markDopesheetRowsDirty();
        } else {
            port.rebuildDopesheetRows();
        }
    }

    public static void updateToolbar() {
        if (ModelChangeScope.isActive()) {
            ModelChangeScope.markToolbarDirty();
        } else {
            port.updateToolbar();
        }
    }

    public static void showToast(String localizedMessage) {
        if (ModelChangeScope.isActive()) {
            ModelChangeScope.queueToast(localizedMessage);
        } else {
            port.showToast(localizedMessage);
        }
    }

    public static void showStickyToast(String localizedMessage) {
        if (ModelChangeScope.isActive()) {
            ModelChangeScope.queueStickyToast(localizedMessage);
        } else {
            port.showStickyToast(localizedMessage);
        }
    }

    public static void markAnimationTreesDirty(SkeletonModel skeleton) {
        if (ModelChangeScope.isActive()) {
            ModelChangeScope.queueAnimationTreeDirty(skeleton);
        } else {
            port.markAnimationTreesDirty(skeleton);
        }
    }

    public static void markSkinTreesDirty(SkeletonModel skeleton) {
        if (ModelChangeScope.isActive()) {
            ModelChangeScope.queueSkinTreeDirty(skeleton);
        } else {
            port.markSkinTreesDirty(skeleton);
        }
    }

    public static void markFolderTreesDirty(TreeFolderModel folder) {
        if (ModelChangeScope.isActive()) {
            ModelChangeScope.queueFolderTreeDirty(folder);
        } else {
            port.markFolderTreesDirty(folder);
        }
    }

    public static void invalidateAudioKeyList() {
        if (ModelChangeScope.isActive()) {
            ModelChangeScope.markAudioKeyListDirty();
        } else {
            port.invalidateAudioKeyList();
        }
    }

    public static void rebuildSkeletonTree(SkeletonModel skeleton, boolean restoreSelection, boolean updateAllAttachments) {
        port.rebuildSkeletonTree(skeleton, restoreSelection, updateAllAttachments);
    }

    public static void updateDrawOrderNodes(SkeletonModel skeleton) {
        port.updateDrawOrderNodes(skeleton);
    }

    public static void syncActiveSlotColor(SkeletonModel skeleton) {
        port.syncActiveSlotColor(skeleton);
    }

    public static void notifyDragPreviewResized() {
        port.notifyDragPreviewResized();
    }

    public static boolean isSteppedPlaybackEnabled() {
        return port.isSteppedPlaybackEnabled();
    }

    public static float getDopesheetLoopEndFrame() {
        return port.getDopesheetLoopEndFrame();
    }

    public static boolean isDopesheetTimelineShown(Class<?> timelineClass) {
        return port.isDopesheetTimelineShown(timelineClass);
    }

    public static boolean isPreviewViewShown() {
        return port.isPreviewViewShown();
    }

    public static Object getHoveredTreeItem() {
        return port.getHoveredTreeItem();
    }

    public static void confirmRemoveDeformKeys(VertexAttachmentModel attachment, ModelUiPort.ConfirmationCallback callback) {
        port.confirmRemoveDeformKeys(attachment, callback);
    }

    public static void confirmRemoveWeights(VertexAttachmentModel sourceAttachment, ModelUiPort.ConfirmationCallback callback) {
        port.confirmRemoveWeights(sourceAttachment, callback);
    }
}
