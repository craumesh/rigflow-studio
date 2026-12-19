package com.ownProject.rigflow.editor.mesh;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.EditorModelBase;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.properties.attachment.RegionAttachmentPropertyPanel;
import com.ownProject.rigflow.editor.tree.TreePanel;
import com.ownProject.rigflow.editor.ui.widget.ToggleCallback;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class MeshToRegionToggleListener extends ChangeListener {
    final RegionAttachmentPropertyPanel regionPanel;

    public MeshToRegionToggleListener(RegionAttachmentPropertyPanel regionPanel) {
        this.regionPanel = regionPanel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        EditorGlobals.editor.cancelMode();
        if (this.regionPanel.meshCheckBox.isChecked()) {
            return;
        }
        MeshAttachmentModel mesh = (MeshAttachmentModel)this.regionPanel.attachmentModel;
        UndoManager.beginAndRecord(mesh);
        UndoManager.record(mesh.vertices);
        VertexAttachmentModel.confirmRemoveDeformKeys(mesh, new MeshToRegionConfirmCallback(this, mesh));
    }

    static final class MeshToRegionConfirmCallback implements ToggleCallback {
        private MeshAttachmentModel meshAttachmentModel;
        private MeshToRegionToggleListener toggleListener;

        MeshToRegionConfirmCallback(MeshToRegionToggleListener listener, MeshAttachmentModel mesh) {
            this.toggleListener = listener;
            this.meshAttachmentModel = mesh;
        }

        @Override
        public void onToggle(boolean confirmed) {
            if (!confirmed) {
                this.toggleListener.regionPanel.meshCheckBox.setChecked(true);
                return;
            }
            this.meshAttachmentModel.deleteLinkedMeshes(true);
            RegionAttachmentModel regionAttachmentModel = new RegionAttachmentModel(this.meshAttachmentModel);
            this.meshAttachmentModel.getActiveSkeleton().replaceAttachment(this.meshAttachmentModel, regionAttachmentModel);
            EditorModelBase model = this.meshAttachmentModel.getActiveSkeleton();
            TreePanel treePanel = EditorGlobals.tree;
            treePanel.rebuildSkeletonTree((SkeletonModel)model, true, true);
            EditorGlobals.editor.selectionMgr.selectOnly(regionAttachmentModel);
            model = regionAttachmentModel;
            treePanel = EditorGlobals.tree;
            treePanel.selectItem(model, true);
            EditorGlobals.ui.updateToolbar();
        }
    }
}
