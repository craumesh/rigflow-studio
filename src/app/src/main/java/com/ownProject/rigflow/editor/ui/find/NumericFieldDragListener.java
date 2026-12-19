package com.ownProject.rigflow.editor.ui.find;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputEvent.Type;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.utils.DragListener;
import com.badlogic.gdx.utils.Pools;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.widget.NumericTextField;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class NumericFieldDragListener extends DragListener {
    private float dragStartY;
    private float dragStartValue;
    private boolean isDragging;
    private float dragStep;
    final NumericTextField searchTextField;

    public NumericFieldDragListener(NumericTextField searchTextField, float dragStep) {
        this.searchTextField = searchTextField;
        this.dragStep = dragStep;
    }

    @Override
    public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor fromActor) {
        inputEvent.getStage().setScrollFocus(this.searchTextField);
    }

    @Override
    public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor toActor) {
        inputEvent.getStage().setScrollFocus(null);
    }

    @Override
    public boolean scrolled(InputEvent inputEvent, float x, float y, float amountX, float amountY) {
        int amount = (int)amountY;
        if (EditorGlobals.editor.isPlayingAnimation()) {
            return true;
        }
        float increment = this.searchTextField.scrollIncrement;
        if (EditorGlobals.isShiftDown() && this.dragStep > 0.5f) {
            increment *= 0.1f;
        }
        if (this.searchTextField.isInteger && increment < 1.0f) {
            increment = 1.0f;
        }
        float currentValue;
        try {
            currentValue = Float.parseFloat(this.searchTextField.getText());
        }
        catch (NumberFormatException e) {
            return true;
        }
        boolean previousProgrammaticEvents = this.searchTextField.getProgrammaticChangeEvents();
        this.searchTextField.setProgrammaticChangeEvents(true);
        float newValue = currentValue + this.dragStep * (-amount) * increment;
        if (newValue < this.searchTextField.minValue) {
            newValue = this.searchTextField.minValue;
        }
        if (this.searchTextField.isInteger) {
            this.searchTextField.setText(Integer.toString((int)EditorGlobals.floorSnap(newValue)));
        } else {
            this.searchTextField.setText(Float.toString(newValue));
        }
        this.searchTextField.setProgrammaticChangeEvents(previousProgrammaticEvents);
        if (this.searchTextField.fireEnterOnChange) {
            InputEvent enterEvent = Pools.obtain(InputEvent.class);
            enterEvent.setStage(EditorGlobals.stage);
            enterEvent.setType(Type.keyDown);
            enterEvent.setKeyCode(Keys.ENTER);
            this.searchTextField.fire(enterEvent);
            Pools.free(enterEvent);
        }
        return true;
    }

    @Override
    public void dragStart(InputEvent inputEvent, float x, float y, int pointer) {
        if (EditorGlobals.editor.isPlayingAnimation()) {
            this.cancel();
            return;
        }
        this.isDragging = false;
        UndoManager.setBatching(true);
        inputEvent.getStage().setScrollFocus(this.searchTextField);
        this.dragStartY = y;
        try {
            this.dragStartValue = Float.parseFloat(this.searchTextField.getText());
        }
        catch (NumberFormatException ignored) {
            // not a number: keep the previous start value
        }
    }

    @Override
    public void drag(InputEvent inputEvent, float x, float y, int pointer) {
        if (!this.isDragging) {
            if (Math.abs(this.getTouchDownX() - x) > this.getTapSquareSize()) {
                return;
            }
            if (Math.abs(this.getTouchDownY() - y) > 25.0f) {
                this.isDragging = true;
            }
            this.isDragging = true;
        }
        try {
            float increment = this.searchTextField.dragIncrement;
            if (EditorGlobals.isShiftDown() && this.dragStep > 0.5f) {
                increment = 0.1f;
            }
            if (this.searchTextField.isInteger && increment < 1.0f) {
                increment = 1.0f;
            }
            boolean previousProgrammaticEvents = this.searchTextField.getProgrammaticChangeEvents();
            this.searchTextField.setProgrammaticChangeEvents(true);
            float newValue = this.dragStartValue + (y - this.dragStartY) * this.dragStep / 2.0f * increment;
            if (newValue < this.searchTextField.minValue) {
                newValue = this.searchTextField.minValue;
            }
            if (this.searchTextField.isInteger) {
                this.searchTextField.setText(Integer.toString((int)EditorGlobals.floorSnap(newValue)));
            } else {
                this.searchTextField.setText(Float.toString(newValue));
            }
            this.searchTextField.setProgrammaticChangeEvents(previousProgrammaticEvents);
            if (this.searchTextField.fireEnterOnChange) {
                InputEvent enterEvent = Pools.obtain(InputEvent.class);
                enterEvent.setStage(EditorGlobals.stage);
                enterEvent.setType(Type.keyDown);
                enterEvent.setKeyCode(Keys.ENTER);
                this.searchTextField.fire(enterEvent);
                Pools.free(enterEvent);
            }
        }
        catch (Throwable e) {
            EditorGlobals.logWarning("Unable to drag numeric text field.", e);
        }
    }

    @Override
    public void dragStop(InputEvent inputEvent, float x, float y, int pointer) {
        UndoManager.setBatching(false);
    }

    @Override
    public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
        super.touchDown(inputEvent, x, y, pointer, button);
        return true;
    }

    @Override
    public void touchUp(InputEvent inputEvent, float x, float y, int pointer, int button) {
        super.touchUp(inputEvent, x, y, pointer, button);
        Stage stage = inputEvent.getStage();
        Gdx.app.postRunnable(new Runnable() {
            @Override
            public void run() {
                stage.setScrollFocus(searchTextField);
            }
        });
    }
}

