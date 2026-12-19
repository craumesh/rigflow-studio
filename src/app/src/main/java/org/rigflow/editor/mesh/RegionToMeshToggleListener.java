package org.rigflow.editor.mesh;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.EditorModelBase;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.properties.attachment.RegionPropertyPanel;
import org.rigflow.editor.tree.TreePanel;
import org.rigflow.editor.undo.UndoManager;

public final class RegionToMeshToggleListener extends ChangeListener {
    final RegionPropertyPanel panel;

    public RegionToMeshToggleListener(RegionPropertyPanel regionPanel) {
        this.panel = regionPanel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        if (!this.panel.meshCheckBox.isChecked()) {
            return;
        }
        UndoManager.beginGroup();
        RegionAttachmentModel region = (RegionAttachmentModel)this.panel.attachmentModel;
        if (region.hasSkinPlaceholder()) {
            region.skinPlaceholder.slot.setCurrentAttachment(region.skinPlaceholder, true);
        } else {
            region.slot.setCurrentAttachment(region, true);
        }
        region.getActiveSkeleton().updateWorldTransform();
        Gdx.app.postRunnable(new ConvertRegionToMeshTask(this, region));
    }

    static final class ConvertRegionToMeshTask implements Runnable {
        private RegionAttachmentModel regionAttachmentModel;
        private RegionToMeshToggleListener listener;

        ConvertRegionToMeshTask(RegionToMeshToggleListener changeListener, RegionAttachmentModel region) {
            this.listener = changeListener;
            this.regionAttachmentModel = region;
        }

        @Override
        public void run() {
            MeshAttachmentModel mesh = new MeshAttachmentModel(this.regionAttachmentModel);
            this.listener.panel.attachmentModel.getActiveSkeleton().replaceAttachment(this.regionAttachmentModel, mesh);
            mesh.slot.setCurrentAttachment(mesh, true);
            EditorModelBase model = this.regionAttachmentModel.getActiveSkeleton();
            TreePanel treePanel = EditorGlobals.tree;
            treePanel.rebuildSkeletonTree((SkeletonModel)model, true, true);
            EditorGlobals.editor.selectionMgr.selectOnly(mesh);
            model = mesh;
            treePanel = EditorGlobals.tree;
            treePanel.selectItem(model, true);
            EditorGlobals.ui.updateToolbar();
        }
    }
}
