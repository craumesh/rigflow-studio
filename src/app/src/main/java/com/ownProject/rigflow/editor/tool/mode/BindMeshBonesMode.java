package com.ownProject.rigflow.editor.tool.mode;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.weights.AutoWeightOnBindTask;
import com.ownProject.rigflow.editor.mesh.weights.WeightsPanel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class BindMeshBonesMode extends BoneSelectMode {
    public VertexAttachmentModel vertexAttachmentModel;
    private boolean wasWeighted;
    public final WeightsPanel weightsPanel;

    public BindMeshBonesMode(WeightsPanel panel, VertexAttachmentModel sourceAttachment) {
        this.weightsPanel = panel;
        this.selectViaAttachments = false;
        this.vertexAttachmentModel = EditorGlobals.getSourceAttachment(sourceAttachment);
        this.wasWeighted = this.vertexAttachmentModel.weighted;
    }

    @Override
    public boolean isValidTarget(Object candidate) {
        if (!(candidate instanceof BoneModel)) {
            return false;
        }
        BoneModel boneModel = (BoneModel)candidate;
        if (boneModel.skeleton != this.vertexAttachmentModel.getActiveSkeleton()) {
            return false;
        }
        return !this.vertexAttachmentModel.weighted || !this.vertexAttachmentModel.weights.hasBone(boneModel);
    }

    @Override
    public boolean applyTarget(Object selected) {
        BoneModel boneModel = (BoneModel)selected;
        UndoManager.beginGroup();
        if (!this.vertexAttachmentModel.weighted) {
            BoneModel bone = this.vertexAttachmentModel.weights.bones.first();
            UndoManager.record(this.vertexAttachmentModel);
            this.vertexAttachmentModel.setDeformEnabled(true);
            this.vertexAttachmentModel.weights.addBone(boneModel, 1.0f, true);
            this.vertexAttachmentModel.weights.removeBone(bone);
            this.vertexAttachmentModel.weights.convertDeformBone(bone, boneModel);
        } else {
            this.vertexAttachmentModel.weights.addDeformBone(boneModel);
            this.vertexAttachmentModel.weights.addBone(boneModel, 0.0f, true);
        }
        if (this.vertexAttachmentModel instanceof MeshAttachmentModel) {
            ((MeshAttachmentModel)this.vertexAttachmentModel).updateTriangleOrder();
        }
        UndoManager.commitGroup();
        this.weightsPanel.rebuildBonesList();
        ItemTreeNode itemTreeNode = EditorGlobals.selectionHistory.findNode(this.vertexAttachmentModel.getActiveSkeleton());
        if (itemTreeNode != null) {
            this.dimInvalidNodes(Array.with(itemTreeNode));
        }
        return false;
    }

    @Override
    public void onFinish() {
        this.weightsPanel.bindButton.setChecked(false);
        if (!this.wasWeighted && this.vertexAttachmentModel.weighted && this.vertexAttachmentModel.weights.bones.size > 1 && this.vertexAttachmentModel instanceof MeshAttachmentModel) {
            EditorGlobals.ui.runWithProgressDialog(EditorGlobals.localize("Auto Weight"), EditorGlobals.localize("Calculating weights, please wait..."), true, false, new AutoWeightOnBindTask(this));
        }
    }

    @Override
    public String getTitle() {
        return EditorGlobals.localize("Weights") + ": " + EditorGlobals.localize("Bind Bones");
    }
}

