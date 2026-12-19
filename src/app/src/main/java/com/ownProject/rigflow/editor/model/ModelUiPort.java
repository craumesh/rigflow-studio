package com.ownProject.rigflow.editor.model;

/**
 * Port interface decoupling {@code editor.model} operations from concrete UI/tree/dopesheet/stage implementations.
 * Headless execution uses {@link #NOOP}.
 */
public interface ModelUiPort {
    ModelUiPort NOOP = new ModelUiPort() {
    };

    @FunctionalInterface
    interface ConfirmationCallback {
        void onConfirm(boolean confirmed);
    }

    default void rebuildDopesheetRows() {
    }

    default void updateToolbar() {
    }

    default void showToast(String localizedMessage) {
    }

    default void showStickyToast(String localizedMessage) {
    }

    default void markAnimationTreesDirty(SkeletonModel skeleton) {
    }

    default void markSkinTreesDirty(SkeletonModel skeleton) {
    }

    default void markFolderTreesDirty(TreeFolderModel folder) {
    }

    default void rebuildSkeletonTree(SkeletonModel skeleton, boolean restoreSelection, boolean updateAllAttachments) {
    }

    default void updateDrawOrderNodes(SkeletonModel skeleton) {
    }

    default void syncActiveSlotColor(SkeletonModel skeleton) {
    }

    default void invalidateAudioKeyList() {
    }

    default void notifyDragPreviewResized() {
    }

    default boolean isSteppedPlaybackEnabled() {
        return false;
    }

    default float getDopesheetLoopEndFrame() {
        return -1.0f;
    }

    default boolean isDopesheetTimelineShown(Class<?> timelineClass) {
        return true;
    }

    default boolean isPreviewViewShown() {
        return false;
    }

    default Object getHoveredTreeItem() {
        return null;
    }

    default void confirmRemoveDeformKeys(VertexAttachmentModel attachment, ConfirmationCallback callback) {
        if (callback != null) {
            callback.onConfirm(false);
        }
    }

    default void confirmRemoveWeights(VertexAttachmentModel sourceAttachment, ConfirmationCallback callback) {
        if (callback != null) {
            callback.onConfirm(false);
        }
    }
}
