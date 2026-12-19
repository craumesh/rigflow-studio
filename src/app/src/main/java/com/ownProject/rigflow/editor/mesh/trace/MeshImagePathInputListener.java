package com.ownProject.rigflow.editor.mesh.trace;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.properties.attachment.MeshAttachmentPropertyPanel;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class MeshImagePathInputListener extends InputListener {
    private MeshAttachmentPropertyPanel meshAttachmentPropertyPanel;

    public MeshImagePathInputListener(MeshAttachmentPropertyPanel panel) {
        this.meshAttachmentPropertyPanel = panel;
    }

    @Override
    public boolean keyDown(InputEvent inputEvent, int keycode) {
        if (keycode == Keys.ENTER || keycode == Keys.TAB) {
            MeshAttachmentModel mesh = (MeshAttachmentModel)this.meshAttachmentPropertyPanel.attachmentModel;
            UndoManager.beginAndRecord(mesh);
            if (mesh.imageFileItem != null) {
                mesh.imageFileItem.isUsed = false;
            }
            mesh.setImagePath(this.meshAttachmentPropertyPanel.imagePathField.getText());
            mesh.updateAttachment();
            if (keycode == Keys.ENTER) {
                EditorGlobals.stage.setKeyboardFocus((Actor)null);
            }
        }
        return true;
    }
}

