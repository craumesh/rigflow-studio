package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.properties.attachment.ClippingAttachmentPropertyPanel;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class MultiMeshAttachmentPropertyPanel extends ClippingAttachmentPropertyPanel {
    CheckBox wireframeCheckBox = new EditorCheckBox(EditorGlobals.localize("Wireframe"));

    public MultiMeshAttachmentPropertyPanel() {
        Cell<Label> cell = this.wireframeCheckBox.getLabelCell().fillX().minWidth(0.0f);
        cell.getActor().setEllipsis(true);
        this.attachmentPropertyBox.clearChildren();
        this.attachmentPropertyBox.addRow(false, new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options")), this.selectCheckBox, this.exportCheckBox, this.nameCheckBox);
        this.attachmentPropertyBox.addRow(false, null, new OverlayStack(this.wireframeCheckBox));
        this.attachmentPropertyBox.addRow(true, new PropertyGroupHeader("icon-color", EditorGlobals.localize("Color")), this.colorPreviewButton);
        new EditorTooltip(this.wireframeCheckBox, EditorGlobals.localizeTooltip("When checked, the mesh's vertices and edges will always be shown"));
        this.wireframeCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.cancelMode();
                UndoManager.beginGroup();
                for (Object item : items) {
                    UndoManager.record(item);
                    ((MeshAttachmentModel)item).showHull = wireframeCheckBox.isChecked();
                }
                UndoManager.commitGroup();
            }
        });
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selectedNodes) {
        super.setSelection(selectedNodes);
        Boolean allWireframe = null;
        for (ItemTreeNode itemTreeNode : selectedNodes) {
            MeshAttachmentModel meshAttachment = (MeshAttachmentModel)itemTreeNode.getValue();
            if (allWireframe == null) {
                allWireframe = meshAttachment.showHull;
                continue;
            }
            if (allWireframe == meshAttachment.showHull) continue;
            allWireframe = Boolean.FALSE;
        }
        this.wireframeCheckBox.setChecked(allWireframe);
    }
}

