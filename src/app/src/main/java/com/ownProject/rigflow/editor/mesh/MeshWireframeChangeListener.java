package com.ownProject.rigflow.editor.mesh;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.properties.attachment.MeshAttachmentPropertyPanel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class MeshWireframeChangeListener extends ChangeListener {
    private MeshAttachmentPropertyPanel meshAttachmentPropertyPanel;

    public MeshWireframeChangeListener(MeshAttachmentPropertyPanel panel) {
        this.meshAttachmentPropertyPanel = panel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        EditorGlobals.editor.cancelMode();
        UndoManager.beginAndRecord(this.meshAttachmentPropertyPanel.attachmentModel);
        ((MeshAttachmentModel)this.meshAttachmentPropertyPanel.attachmentModel).showHull = this.meshAttachmentPropertyPanel.wireframeCheckBox.isChecked();
        UndoManager.commitGroup();
    }
}

