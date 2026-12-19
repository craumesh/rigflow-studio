package com.ownProject.rigflow.editor.mesh;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.properties.attachment.MeshAttachmentPropertyPanel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class MeshFreezeChangeListener extends ChangeListener {
    private MeshAttachmentPropertyPanel meshAttachmentPropertyPanel;

    public MeshFreezeChangeListener(MeshAttachmentPropertyPanel panel) {
        this.meshAttachmentPropertyPanel = panel;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        EditorGlobals.editor.cancelMode();
        MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)this.meshAttachmentPropertyPanel.attachmentModel;
        UndoManager.beginAndRecord(meshAttachmentModel);
        meshAttachmentModel.rotation = 0.0f;
        meshAttachmentModel.scaleX = 1.0f;
        meshAttachmentModel.setupScaleY = 1.0f;
        EditorGlobals.ui.updateToolbar();
    }
}

