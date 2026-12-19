package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.EditorUi;

public final class EscapeTabFocusListener extends InputListener {
    private EditorUi editorUi;

    public EscapeTabFocusListener(EditorUi ui) {
        this.editorUi = ui;
    }

    @Override
    public boolean keyDown(InputEvent event, int keycode) {
        if (keycode == Keys.ESCAPE && event.getTarget() instanceof TextField) {
            EditorGlobals.stage.setKeyboardFocus(null);
        }
        return false;
    }

    @Override
    public boolean keyTyped(InputEvent event, char character) {
        if (character == '\t' && !EditorGlobals.isCtrlDown() && !(event.getTarget() instanceof TextField) && !this.editorUi.isDialogOpen()) {
            EditorGlobals.stage.setKeyboardFocus(EditorGlobals.ui.mainToolbar.rotateField);
        }
        return false;
    }
}

