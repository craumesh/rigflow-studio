package com.ownProject.rigflow.editor.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.RemoveDeformKeysDialog;
import com.ownProject.rigflow.editor.mesh.weights.RemoveWeightsDialog;
import com.ownProject.rigflow.editor.model.ModelUiPort;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TreeFolderModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.properties.slot.SlotEditPanel;
import com.ownProject.rigflow.editor.ui.pane.EditorView;
import com.ownProject.rigflow.editor.ui.widget.ToggleCallback;

/**
 * Live UI adapter implementing {@link ModelUiPort} over {@link EditorUi}, {@link EditorGlobals#tree}, and
 * {@link EditorGlobals#stage}.
 */
public final class EditorUiModelAdapter implements ModelUiPort {
    private final EditorUi ui;

    public EditorUiModelAdapter(EditorUi ui) {
        this.ui = ui;
    }

    private boolean isUiActive() {
        return this.ui != null && (EditorGlobals.editor == null || !EditorGlobals.editor.headlessFlag);
    }

    @Override
    public void rebuildDopesheetRows() {
        if (this.isUiActive() && this.ui.dopesheet != null && this.ui.dopesheet.dopesheet != null && this.ui.dopesheet.dopesheet.itemList != null) {
            this.ui.dopesheet.dopesheet.itemList.rebuildRows();
        }
    }

    @Override
    public void updateToolbar() {
        if (this.isUiActive()) {
            this.ui.updateToolbar();
        }
    }

    @Override
    public void showToast(String localizedMessage) {
        if (this.isUiActive()) {
            this.ui.showToast(localizedMessage);
        }
    }

    @Override
    public void showStickyToast(String localizedMessage) {
        if (this.isUiActive()) {
            this.ui.showStickyToast(localizedMessage);
        }
    }

    @Override
    public void markAnimationTreesDirty(SkeletonModel skeleton) {
        if (skeleton != null && this.isUiActive()) {
            this.ui.markAnimationTreesDirty(skeleton);
        }
    }

    @Override
    public void markSkinTreesDirty(SkeletonModel skeleton) {
        if (skeleton != null && this.isUiActive()) {
            this.ui.markSkinTreesDirty(skeleton);
        }
    }

    @Override
    public void markFolderTreesDirty(TreeFolderModel folder) {
        if (folder != null && this.isUiActive()) {
            this.ui.markFolderTreesDirty(folder);
        }
    }

    @Override
    public void rebuildSkeletonTree(SkeletonModel skeleton, boolean restoreSelection, boolean updateAllAttachments) {
        if (skeleton != null && this.isUiActive() && EditorGlobals.tree != null) {
            EditorGlobals.tree.rebuildSkeletonTree(skeleton, restoreSelection, updateAllAttachments);
        }
    }

    @Override
    public void updateDrawOrderNodes(SkeletonModel skeleton) {
        if (skeleton != null && this.isUiActive() && EditorGlobals.tree != null) {
            EditorGlobals.tree.updateDrawOrderNodes(skeleton);
        }
    }

    @Override
    public void syncActiveSlotColor(SkeletonModel skeleton) {
        if (skeleton == null || !this.isUiActive() || EditorGlobals.tree == null) {
            return;
        }
        TreePropertyContainer propertyContainer = EditorGlobals.tree.treePropertyContainer;
        if (propertyContainer instanceof SlotEditPanel) {
            SlotEditPanel slotEditPanel = (SlotEditPanel)propertyContainer;
            SlotModel slotModel = slotEditPanel.slotModel;
            if (slotModel != null && slotModel.skeleton == skeleton) {
                slotEditPanel.slotColorButton.setColor(slotModel.animateColor);
                slotEditPanel.slotDarkColorButton.setColor(slotModel.animatedDarkColor);
            }
        }
    }

    @Override
    public void invalidateAudioKeyList() {
        if (this.isUiActive() && this.ui.audioPanel != null && this.ui.audioPanel.keyList != null) {
            this.ui.audioPanel.keyList.invalidateHierarchy();
        }
    }

    @Override
    public void notifyDragPreviewResized() {
        if (this.isUiActive() && EditorGlobals.stage != null && Gdx.input != null) {
            EditorGlobals.stage.touchDragged(Gdx.input.getX(), Gdx.input.getY(), 0);
        }
    }

    @Override
    public boolean isSteppedPlaybackEnabled() {
        return this.isUiActive() && this.ui.playbackPanel != null && this.ui.playbackPanel.steppedButton != null && this.ui.playbackPanel.steppedButton.isChecked();
    }

    @Override
    public float getDopesheetLoopEndFrame() {
        return this.isUiActive() && this.ui.dopesheet != null ? this.ui.dopesheet.loopEndFrame : -1.0f;
    }

    @Override
    public boolean isDopesheetTimelineShown(Class<?> timelineClass) {
        if (!this.isUiActive() || this.ui.dopesheet == null || this.ui.dopesheet.dopesheet == null || this.ui.dopesheet.dopesheet.dopesheetFilterPanel == null) {
            return true;
        }
        return this.ui.dopesheet.dopesheet.dopesheetFilterPanel.isTimelineShown(timelineClass);
    }

    @Override
    public boolean isPreviewViewShown() {
        return this.isUiActive() && EditorView.preview.isShown();
    }

    @Override
    public Object getHoveredTreeItem() {
        return this.isUiActive() && EditorGlobals.tree != null ? EditorGlobals.tree.getOverItem() : null;
    }

    @Override
    public void confirmRemoveDeformKeys(VertexAttachmentModel attachment, ModelUiPort.ConfirmationCallback callback) {
        if (!this.isUiActive() || EditorGlobals.stage == null) {
            if (callback != null) {
                callback.onConfirm(false);
            }
            return;
        }
        ToggleCallback toggleCallback = callback != null ? callback::onConfirm : confirmed -> {};
        new RemoveDeformKeysDialog(EditorGlobals.localize("Deformed"), toggleCallback, attachment)
                .text(EditorGlobals.localize("This attachment has been deformed in animations.\n\nPerforming this operation will remove all deformation keys for this attachment in all animations."))
                .button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Remove keys"), "ok"), Boolean.TRUE)
                .button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), Boolean.FALSE)
                .key(Keys.ENTER, Boolean.FALSE)
                .key(Keys.SPACE, Boolean.FALSE)
                .key(Keys.ESCAPE, Boolean.FALSE)
                .show(EditorGlobals.stage);
    }

    @Override
    public void confirmRemoveWeights(VertexAttachmentModel sourceAttachment, ModelUiPort.ConfirmationCallback callback) {
        if (!this.isUiActive() || EditorGlobals.stage == null) {
            if (callback != null) {
                callback.onConfirm(false);
            }
            return;
        }
        ToggleCallback toggleCallback = callback != null ? callback::onConfirm : confirmed -> {};
        RemoveWeightsDialog removeWeightsDialog = new RemoveWeightsDialog(EditorGlobals.localize("Attachment weights"), toggleCallback, sourceAttachment);
        removeWeightsDialog.getContentTable().padTop(2.0f);
        removeWeightsDialog.text(EditorGlobals.localize("This attachment has weights.\n\nPerforming this operation will remove all weights for this attachment."))
                .button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Remove weights"), "ok"), Boolean.TRUE)
                .button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), Boolean.FALSE)
                .key(Keys.ENTER, Boolean.FALSE)
                .key(Keys.SPACE, Boolean.FALSE)
                .key(Keys.ESCAPE, Boolean.FALSE)
                .show(EditorGlobals.stage);
    }
}
