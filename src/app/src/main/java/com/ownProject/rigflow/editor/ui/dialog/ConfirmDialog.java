package com.ownProject.rigflow.editor.ui.dialog;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Dialog;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public class ConfirmDialog extends EditorDialog {
    public ConfirmDialog(String title) {
        super(title);
        this.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Yes"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("No"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.SPACE, Boolean.TRUE).key(Keys.Y, Boolean.TRUE).key(Keys.N, Boolean.FALSE).key(Keys.ESCAPE, Boolean.FALSE);
        this.getContentTable().padBottom(6.0f).padTop(2.0f);
    }

    @Override
    public Dialog show(Stage stage) {
        if (!EditorGlobals.isShiftDown() && !EditorGlobals.advancedPrefs.deleteConfirm) {
            this.result(Boolean.TRUE);
            return this;
        }
        return super.show(stage);
    }
}

