package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.ui.widget.ToggleCallback;
import com.ownProject.rigflow.editor.undo.UndoManager;

final class LinkedMeshInheritDeformListener extends ChangeListener {
    final LinkedMeshPropertyPanel panel;

    LinkedMeshInheritDeformListener(LinkedMeshPropertyPanel panel) {
        this.panel = panel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        MeshAttachmentModel mesh = (MeshAttachmentModel)this.panel.attachmentModel;
        if (mesh.inheritDeform == this.panel.inheritDeformCheckBox.isChecked()) {
            return;
        }
        UndoManager.beginGroup();
        InheritDeformConfirmCallback toggleCallback = new InheritDeformConfirmCallback(this, mesh);
        if (this.panel.inheritDeformCheckBox.isChecked()) {
            VertexAttachmentModel.confirmRemoveDeformKeys(mesh, toggleCallback);
        } else {
            toggleCallback.onToggle(true);
        }
        UndoManager.commitGroup();
    }

    static final class InheritDeformConfirmCallback implements ToggleCallback {
        private MeshAttachmentModel meshAttachmentModel;
        private LinkedMeshInheritDeformListener inheritDeformListener;

        InheritDeformConfirmCallback(LinkedMeshInheritDeformListener inheritDeformListener, MeshAttachmentModel mesh) {
            this.inheritDeformListener = inheritDeformListener;
            this.meshAttachmentModel = mesh;
        }

        @Override
        public void onToggle(boolean confirmed) {
            if (!confirmed) {
                this.inheritDeformListener.panel.inheritDeformCheckBox.setChecked(false);
                return;
            }
            UndoManager.record(this.meshAttachmentModel);
            this.meshAttachmentModel.inheritDeform = this.inheritDeformListener.panel.inheritDeformCheckBox.isChecked();
            if (this.meshAttachmentModel.parentMesh != null) {
                this.meshAttachmentModel.meshWeights.shareWeightsWith(this.meshAttachmentModel.parentMesh.meshWeights);
            }
            EditorGlobals.ui.dopesheet.dopesheet.itemList.rebuildRows();
        }
    }
}
