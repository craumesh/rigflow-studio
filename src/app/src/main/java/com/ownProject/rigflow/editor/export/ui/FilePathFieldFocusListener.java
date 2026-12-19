package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener.FocusEvent;
import com.ownProject.rigflow.editor.ui.filebrowser.FilePathField;

public final class FilePathFieldFocusListener extends FocusListener {
    private FilePathField pathField;

    public FilePathFieldFocusListener(FilePathField field) {
        this.pathField = field;
    }

    @Override
    public void keyboardFocusChanged(FocusEvent focusEvent, Actor actor, boolean focused) {
        if (focused) {
            return;
        }
        this.pathField.setPath(this.pathField.normalizePath(this.pathField.textField.getText().trim()));
    }
}

