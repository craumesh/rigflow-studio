package com.ownProject.rigflow.editor.properties.slot;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener.FocusEvent;
import com.ownProject.rigflow.editor.properties.attachment.SetAttachmentParentDialog;

public final class NewSlotNameFocusListener extends FocusListener {
    private SetAttachmentParentDialog setAttachmentParentDialog;

    public NewSlotNameFocusListener(SetAttachmentParentDialog dialog) {
        this.setAttachmentParentDialog = dialog;
    }

    @Override
    public void keyboardFocusChanged(FocusEvent focusEvent, Actor actor, boolean focused) {
        if (focused) {
            this.setAttachmentParentDialog.createANewSlotRadio.setChecked(true);
            this.setAttachmentParentDialog.textField.selectAll();
        }
    }
}

