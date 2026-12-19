package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.EditorModelBase;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.properties.attachment.ClippingMeshPropertyPanel;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

public final class ClippingMeshToggleListener extends ChangeListener {
    final ClippingMeshPropertyPanel clippingPropertyPanel;

    public ClippingMeshToggleListener(ClippingMeshPropertyPanel panel) {
        this.clippingPropertyPanel = panel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        if (!this.clippingPropertyPanel.meshCheckBox.isChecked()) {
            return;
        }
        UndoManager.beginGroup();
        for (Object item : this.clippingPropertyPanel.items) {
            RegionAttachmentModel region = (RegionAttachmentModel)item;
            if (region.hasSkinPlaceholder()) {
                region.skinPlaceholder.slot.setCurrentAttachment(region.skinPlaceholder, true);
            } else {
                region.slot.setCurrentAttachment(region, true);
            }
            region.getActiveSkeleton().updateWorldTransform();
        }
        Gdx.app.postRunnable(new Runnable() {
            @Override
            public void run() {
                Array<EditorModelBase> createdMeshes = new Array<>();
                UnstableOrderedSet<SkeletonModel> affectedSkeletons = new UnstableOrderedSet<>();
                EditorGlobals.editor.selectionMgr.clearSelection();
                EditorGlobals.tree.saveAndSyncSelection();
                for (Object item : clippingPropertyPanel.items) {
                    RegionAttachmentModel regionAttachmentModel = (RegionAttachmentModel)item;
                    affectedSkeletons.add(regionAttachmentModel.getActiveSkeleton());
                    MeshAttachmentModel mesh = new MeshAttachmentModel(regionAttachmentModel);
                    regionAttachmentModel.getActiveSkeleton().replaceAttachment(regionAttachmentModel, mesh);
                    mesh.slot.setCurrentAttachment(mesh, true);
                    createdMeshes.add(mesh);
                }
                for (SkeletonModel skeleton : affectedSkeletons) {
                    EditorGlobals.tree.rebuildSkeletonTree(skeleton, true, true);
                }
                for (EditorModelBase createdMesh : createdMeshes) {
                    EditorGlobals.editor.selectionMgr.addFirst(createdMesh);
                    EditorGlobals.tree.addSelectedItem(createdMesh);
                }
                EditorGlobals.tree.syncSelectionState();
                EditorGlobals.ui.updateToolbar();
            }
        });
    }
}

