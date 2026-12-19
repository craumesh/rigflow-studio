package com.ownProject.rigflow.editor.properties.attachment;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.tree.ClippingMeshToggleListener;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;

public final class ClippingMeshPropertyPanel extends ClippingAttachmentPropertyPanel {
    public CheckBox meshCheckBox = new EditorCheckBox(EditorGlobals.localize("Mesh"));

    public ClippingMeshPropertyPanel() {
        Cell<Label> cell = (Cell)this.meshCheckBox.getLabelCell().fillX().minWidth(0.0f);
        cell.getActor().setEllipsis(true);
        this.attachmentPropertyBox.clearChildren();
        Actor[] actors = new Actor[]{this.selectCheckBox, this.exportCheckBox, this.nameCheckBox};
        Actor actor = new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options"));
        this.attachmentPropertyBox.addRow(false, actor, actors);
        actors = new Actor[]{new OverlayStack(this.meshCheckBox)};
        actor = null;
        this.attachmentPropertyBox.addRow(false, actor, actors);
        actors = new Actor[]{this.colorPreviewButton};
        actor = new PropertyGroupHeader("icon-color", EditorGlobals.localize("Color"));
        this.attachmentPropertyBox.addRow(true, actor, actors);
        this.meshCheckBox.addListener(new ClippingMeshToggleListener(this));
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selectedNodes) {
        super.setSelection(selectedNodes);
        this.meshCheckBox.setChecked(false);
        this.meshCheckBox.setDisabled(EditorGlobals.editor.animateMode);
        this.colorPreviewButton.setDisabled(EditorGlobals.editor.animateMode);
    }
}

