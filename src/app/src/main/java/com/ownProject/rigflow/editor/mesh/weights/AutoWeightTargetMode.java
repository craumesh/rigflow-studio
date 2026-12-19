package com.ownProject.rigflow.editor.mesh.weights;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class AutoWeightTargetMode extends AutoWeightMode {
    private final SkeletonModel skeleton;
    private final Array<BoneModel> bones;
    final WeightsPanel weightsPanel;

    public AutoWeightTargetMode(WeightsPanel panel, SkeletonModel skeleton, Array<BoneModel> bones) {
        this.weightsPanel = panel;
        this.skeleton = skeleton;
        this.bones = bones;
    }

    @Override
    public boolean isValidTarget(Object target) {
        if (!(target instanceof VertexAttachmentModel)) {
            return false;
        }
        VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)target;
        if (vertexAttachmentModel.getActiveSkeleton() != this.skeleton) {
            return false;
        }
        int boundCount = 0;
        int boneCount = this.bones.size;
        for (int j = 0; j < boneCount; ++j) {
            if (!vertexAttachmentModel.weights.hasBone(this.bones.get(j))) continue;
            ++boundCount;
        }
        return boundCount < this.bones.size;
    }

    @Override
    public boolean applyTarget(Object target) {
        VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)target;
        UndoManager.beginGroup();
        VertexAttachmentModel sourceAttachment = EditorGlobals.getSourceAttachment(vertexAttachmentModel);
        boolean wasDeformEnabled = sourceAttachment.weighted;
        int boneCount = this.bones.size;
        for (int j = 0; j < boneCount; ++j) {
            BoneModel bone = this.bones.get(j);
            if (sourceAttachment.weights.hasBone(bone)) continue;
            if (!sourceAttachment.weighted) {
                BoneModel existingBone = sourceAttachment.weights.bones.first();
                UndoManager.record(sourceAttachment);
                sourceAttachment.setDeformEnabled(true);
                sourceAttachment.weights.addBone(bone, 1.0f, true);
                sourceAttachment.weights.removeBone(existingBone);
                sourceAttachment.weights.convertDeformBone(existingBone, bone);
                continue;
            }
            sourceAttachment.weights.addDeformBone(bone);
            sourceAttachment.weights.addBone(bone, 0.0f, true);
        }
        if (!wasDeformEnabled && sourceAttachment.weighted && sourceAttachment.weights.bones.size > 1 && sourceAttachment instanceof MeshAttachmentModel) {
            EditorGlobals.ui.runWithProgressDialog(EditorGlobals.localize("Auto Weight"), EditorGlobals.localize("Calculating weights, please wait..."), true, false, new Runnable() {
                @Override
                public void run() {
                    weightsPanel.bonesList.getSelection().clear();
                    weightsPanel.computeAutoWeights((MeshAttachmentModel)sourceAttachment, (MeshAttachmentModel)sourceAttachment, false);
                }
            });
        }
        if (sourceAttachment instanceof MeshAttachmentModel) {
            ((MeshAttachmentModel)sourceAttachment).updateTriangleOrder();
        }
        UndoManager.commitGroup();
        this.weightsPanel.rebuildBonesList();
        EditorGlobals.actions.selectOnly(vertexAttachmentModel);
        this.shouldRestoreSelection = false;
        return true;
    }

    @Override
    public void onFinish() {
        this.weightsPanel.bindButton.setChecked(false);
    }

    @Override
    public String getTitle() {
        return EditorGlobals.localize("Weights") + ": " + EditorGlobals.localize("Bind Bones");
    }
}

