package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.MeshFreezeChangeListener;
import com.ownProject.rigflow.editor.mesh.MeshWireframeChangeListener;
import com.ownProject.rigflow.editor.mesh.ResetMeshConfirmCallback;
import com.ownProject.rigflow.editor.mesh.trace.MeshImagePathInputListener;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import com.ownProject.rigflow.editor.undo.UndoManager;

public class MeshAttachmentPropertyPanel extends AttachmentPropertyPanel {
    public ImageTextButton resetButton;
    public ImageTextButton freezeButton;
    public CheckBox wireframeCheckBox = new EditorCheckBox(EditorGlobals.localize("Wireframe"));
    public EditorTextField imagePathField;

    public MeshAttachmentPropertyPanel() {
        Cell<Label> cell = (Cell)this.wireframeCheckBox.getLabelCell().fillX().minWidth(0.0f);
        cell.getActor().setEllipsis(true);
        this.imagePathField = new EditorTextField("", "blank");
        this.resetButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Reset"), "reset");
        this.freezeButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Freeze"), "freeze");
        new EditorTooltip(this.wireframeCheckBox, EditorGlobals.localizeTooltip("When checked, the mesh's vertices and edges will always be shown"));
        new EditorTooltip(this.resetButton, EditorGlobals.localizeTooltip("In setup mode, resets the mesh's deformation\nIn animate mode, resets the mesh to the setup pose"), "Mesh - Reset");
        new EditorTooltip(this.freezeButton, EditorGlobals.localizeTooltip("Sets the mesh's current rotation as 0 and scale as 1"), "Mesh - Freeze");
        this.wireframeCheckBox.addListener(new MeshWireframeChangeListener(this));
        this.resetButton.addListener(new MeshResetChangeListener(this));
        this.freezeButton.addListener(new MeshFreezeChangeListener(this));
        this.imagePathField.addListener(new MeshImagePathInputListener(this));
    }

    @Override
    public final void setSelection(Array<ItemTreeNode> selection) {
        ItemTreeNode treeNode = selection.first();
        this.loadMesh((MeshAttachmentModel)treeNode.getValue());
    }

    public void loadMesh(MeshAttachmentModel mesh) {
        this.attachmentModel = mesh;
        this.colorPreviewButton.setColor(mesh.color);
        this.colorPreviewButton.setDisabled(EditorGlobals.editor.animateMode);
        this.exportCheckBox.setChecked(mesh.exportEnabled);
        this.selectCheckBox.setChecked(mesh.selectable);
        this.nameCheckBox.setChecked(mesh.deformEnabled);
        this.setParentButton.setDisabled(EditorGlobals.editor.animateMode);
        this.duplicateButton.setDisabled(EditorGlobals.editor.animateMode);
        this.resetButton.setDisabled(false);
        this.freezeButton.setDisabled(EditorGlobals.editor.animateMode);
        this.imagePathField.setText(mesh.getImagePath());
        String hintText = "<" + mesh.name + ">";
        this.imagePathField.setMessageText(hintText);
        boolean animateMode = EditorGlobals.editor.animateMode;
        this.imagePathField.setDisabled(animateMode);
        this.wireframeCheckBox.setChecked(mesh.showHull);
    }

    public static final class MeshResetChangeListener extends ChangeListener {
        private MeshAttachmentPropertyPanel meshAttachmentPropertyPanel;

        MeshResetChangeListener(MeshAttachmentPropertyPanel panel) {
            this.meshAttachmentPropertyPanel = panel;
        }

        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            MeshAttachmentModel mesh = (MeshAttachmentModel)this.meshAttachmentPropertyPanel.attachmentModel;
            EditorGlobals.editor.cancelMode();
            UndoManager.beginAndRecord(mesh);
            UndoManager.record(mesh.vertices);
            if (EditorGlobals.editor.animateMode) {
                boolean hasSelectedVertices = false;
                int transformCount = EditorGlobals.actions.selectedVertices.size;
                for (int j = 0; j < transformCount; ++j) {
                    VertexSelection transformState = EditorGlobals.actions.selectedVertices.get(j);
                    if (transformState.vertexAttachmentModel != mesh) continue;
                    hasSelectedVertices = true;
                    mesh.weights.resetDeformVertex(transformState.vertexIndex);
                }
                if (hasSelectedVertices) {
                    EditorGlobals.ui.showToast(EditorGlobals.localize("The selected vertices were reset."));
                } else {
                    mesh.resetToSetupPose();
                    EditorGlobals.tree.refreshTree();
                }
                mesh.updateAttachment();
                EditorGlobals.ui.updateToolbar();
                AnimationKeyStateManager.scheduleAutoKey(false);
            } else {
                VertexAttachmentModel.confirmRemoveWeights(mesh, new ResetMeshConfirmCallback(mesh));
            }
        }
    }
}
