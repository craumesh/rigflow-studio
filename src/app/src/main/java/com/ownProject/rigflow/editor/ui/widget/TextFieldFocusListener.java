package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener.FocusEvent;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.ui.FocusChangedRefreshTask;
import com.ownProject.rigflow.editor.ui.find.SelectAllSearchTextTask;

public final class TextFieldFocusListener extends FocusListener {
    public final EditorUi editorUi;

    public TextFieldFocusListener(EditorUi ui) {
        this.editorUi = ui;
    }

    @Override
    public void keyboardFocusChanged(FocusEvent focusEvent, Actor actor, boolean focused) {
        if (actor instanceof TextField) {
            if (focused) {
                if (this.editorUi.selectSearchOnFocus && actor instanceof NumericTextField) {
                    Gdx.app.postRunnable(new SelectAllSearchTextTask(actor));
                }
            } else {
                Gdx.app.postRunnable(new FocusChangedRefreshTask(this, actor));
            }
        }
    }
}

