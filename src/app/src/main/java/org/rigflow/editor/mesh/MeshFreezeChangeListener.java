package org.rigflow.editor.mesh;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.properties.attachment.MeshAttachmentPropertyPanel;
import org.rigflow.editor.undo.UndoManager;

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

