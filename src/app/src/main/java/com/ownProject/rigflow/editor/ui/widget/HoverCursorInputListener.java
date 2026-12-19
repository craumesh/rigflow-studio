package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public class HoverCursorInputListener extends InputListener {
    private EditorCursor editorCursor;

    public HoverCursorInputListener(EditorCursor cursor) {
        this.editorCursor = cursor;
    }

    @Override
    public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor fromActor) {
        if (pointer == -1) {
            EditorGlobals.editor.setCursor(this.editorCursor);
        }
    }

    @Override
    public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor toActor) {
        if (pointer == -1) {
            EditorGlobals.editor.setCursor(EditorCursor.none);
        }
    }
}

