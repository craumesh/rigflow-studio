package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.ownProject.rigflow.editor.properties.attachment.SetAttachmentParentDialog;

public final class ExistingSlotSelectTouchListener extends InputListener {
    private SetAttachmentParentDialog setAttachmentParentDialog;

    public ExistingSlotSelectTouchListener(SetAttachmentParentDialog dialog) {
        this.setAttachmentParentDialog = dialog;
    }

    @Override
    public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
        this.setAttachmentParentDialog.addToExistingSlotRadio.setChecked(true);
        return true;
    }
}

