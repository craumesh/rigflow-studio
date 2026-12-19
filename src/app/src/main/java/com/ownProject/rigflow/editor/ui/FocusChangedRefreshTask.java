package com.ownProject.rigflow.editor.ui;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputEvent.Type;
import com.badlogic.gdx.utils.Pools;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.widget.NumericTextField;
import com.ownProject.rigflow.editor.ui.widget.TextFieldFocusListener;

public final class FocusChangedRefreshTask implements Runnable {
    private Actor focusedActor;
    private TextFieldFocusListener focusListener;

    public FocusChangedRefreshTask(TextFieldFocusListener listener, Actor actor) {
        this.focusListener = listener;
        this.focusedActor = actor;
    }

    @Override
    public void run() {
        if (this.focusedActor instanceof NumericTextField) {
            InputEvent keyEvent = Pools.obtain(InputEvent.class);
            keyEvent.setStage(EditorGlobals.stage);
            keyEvent.setType(Type.keyDown);
            keyEvent.setKeyCode(Keys.TAB);
            this.focusedActor.fire(keyEvent);
            Pools.free(keyEvent);
        }
        this.focusListener.editorUi.updateToolbar();
        this.focusListener.editorUi.dopesheet.updateFrameFields();
        this.focusListener.editorUi.treePanel.syncSelectionState();
    }
}

