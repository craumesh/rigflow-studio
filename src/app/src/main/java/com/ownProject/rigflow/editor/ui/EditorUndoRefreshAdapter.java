package com.ownProject.rigflow.editor.ui;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.undo.UndoRefreshListener;

/**
 * UI refresh adapter invoked after {@link com.ownProject.rigflow.editor.undo.UndoManager} restores snapshots,
 * synchronizing selection, async asset loading, dopesheet, tree, weights, graph, and toolbar state.
 */
public final class EditorUndoRefreshAdapter implements UndoRefreshListener {
    private final EditorUi ui;

    public EditorUndoRefreshAdapter(EditorUi ui) {
        this.ui = ui;
    }

    @Override
    public void onAfterUndoOrRedo(Array<Object> changedObjects) {
        if (this.ui == null || EditorGlobals.editor == null || EditorGlobals.editor.headlessFlag || EditorGlobals.editor.project == null) {
            return;
        }
        Array<SkeletonModel> skeletons = EditorGlobals.editor.project.skeletons;
        for (SkeletonModel skeletonModel : skeletons) {
            if (skeletonModel.imagesNode != null) {
                FileHandle imagesFile = skeletonModel.imagesNode.getFile();
                String imagesPath = imagesFile == null ? "" : imagesFile.toString();
                FileHandle loadedImagesFile = skeletonModel.imagesNode.fileHandle;
                String loadedImagesPath = loadedImagesFile == null ? "" : loadedImagesFile.toString();
                if (!imagesPath.equals(loadedImagesPath)) {
                    skeletonModel.imagesNode.loadAsync();
                }
            }
            if (skeletonModel.audioNode != null) {
                FileHandle audioFile = skeletonModel.audioNode.getFile();
                String audioPath = audioFile == null ? "" : audioFile.toString();
                FileHandle loadedAudioFile = skeletonModel.audioNode.fileHandle;
                String loadedAudioPath = loadedAudioFile == null ? "" : loadedAudioFile.toString();
                if (!audioPath.equals(loadedAudioPath)) {
                    skeletonModel.audioNode.loadAsync();
                }
            }
        }
        if (EditorGlobals.editor.selectionMgr != null) {
            Array<Object> validSelection = new Array<>();
            Object[] selectionBuffer = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
            int selectedCount = EditorGlobals.editor.selectionMgr.selected.size;
            for (int j = 0; j < selectedCount; ++j) {
                Object value = selectionBuffer[j];
                for (SkeletonModel skeleton : skeletons) {
                    if (value instanceof BoneModel) {
                        if (!skeleton.bones.contains((BoneModel)value, true)) continue;
                        validSelection.add(value);
                        break;
                    }
                    if (value instanceof AttachmentModel && skeleton.attachments.contains((AttachmentModel)value, true)) {
                        validSelection.add(value);
                        break;
                    }
                }
            }
            EditorGlobals.editor.selectionMgr.selected.clear(64);
            for (Object selectedItem : validSelection) {
                EditorGlobals.editor.selectionMgr.selected.add(selectedItem);
            }
            Array<VertexSelection> validVertices = new Array<>();
            int vertexCount = EditorGlobals.editor.selectionMgr.selectedVertices.size;
            for (int i = 0; i < vertexCount; ++i) {
                VertexSelection transformState = EditorGlobals.editor.selectionMgr.selectedVertices.get(i);
                VertexAttachmentModel vertexAttachment = transformState.vertexAttachmentModel;
                if (transformState.vertexIndex >= vertexAttachment.vertices.size || transformState.edgeIndex != -1 && transformState.edgeIndex >= vertexAttachment.edges.size) continue;
                for (SkeletonModel candidateSkeleton : skeletons) {
                    if (candidateSkeleton.attachments.contains(vertexAttachment, true)) {
                        validVertices.add(transformState);
                        break;
                    }
                }
            }
            EditorGlobals.editor.selectionMgr.selectedVertices.clear();
            EditorGlobals.editor.selectionMgr.selectedVertices.addAll(validVertices);
            EditorGlobals.editor.selectionMgr.onSelectionChanged();
        }
        if (this.ui.dopesheet != null && this.ui.dopesheet.dopesheet != null) {
            if (this.ui.dopesheet.dopesheet.keyCanvas != null) {
                this.ui.dopesheet.dopesheet.keyCanvas.refreshKeys();
                this.ui.dopesheet.dopesheet.keyCanvas.refreshKeyState();
                this.ui.dopesheet.dopesheet.keyCanvas.syncItemListSelection();
            }
        }
        if (this.ui.weightsPanel != null) {
            this.ui.weightsPanel.rebuildBonesList();
        }
        if (EditorGlobals.tree != null) {
            EditorGlobals.tree.rebuildAllTrees();
        }
        int skeletonCount = skeletons.size;
        for (int i = 0; i < skeletonCount; ++i) {
            SkeletonModel skeletonModel = skeletons.get(i);
            EditorGlobals.editor.updateSlotVisibility(skeletonModel);
        }
        if (this.ui.dopesheet != null && this.ui.dopesheet.dopesheet != null) {
            if (this.ui.dopesheet.dopesheet.itemList != null) {
                this.ui.dopesheet.dopesheet.itemList.rebuildRows();
            }
            this.ui.dopesheet.dopesheet.refresh();
        }
        if (this.ui.graphControlsPanel != null) {
            if (this.ui.graphControlsPanel.graphCanvas != null) {
                this.ui.graphControlsPanel.graphCanvas.zoomDelay = 0.0f;
            }
            if (this.ui.graphControlsPanel.presetsList != null && EditorGlobals.prefs != null) {
                this.ui.graphControlsPanel.presetsList.setItems(EditorGlobals.prefs.graphPresets);
            }
        }
        this.ui.updateToolbar();
        if (this.ui.assetManager != null) {
            this.ui.assetManager.update(100);
        }
        if (EditorGlobals.editor.selectionMgr != null) {
            EditorGlobals.editor.selectionMgr.updateHover();
        }
        if (this.ui.animationsListPanel != null && this.ui.animationsListPanel.itemTree != null) {
            this.ui.animationsListPanel.itemTree.needsRebuild = true;
        }
        if (this.ui.skinPanel != null) {
            if (this.ui.skinPanel.skinTree != null) {
                this.ui.skinPanel.skinTree.needsRebuild = true;
            }
            if (this.ui.skinPanel.pinnedSkinTree != null) {
                this.ui.skinPanel.pinnedSkinTree.needsRebuild = true;
            }
        }
        EditorGlobals.editor.activeAnimationsDirty = true;
    }
}
