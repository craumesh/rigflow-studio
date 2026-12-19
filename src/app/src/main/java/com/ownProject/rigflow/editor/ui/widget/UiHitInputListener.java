package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.EditorUi;

public final class UiHitInputListener extends InputListener {
    private EditorUi editorUi;

    public UiHitInputListener(EditorUi ui) {
        this.editorUi = ui;
    }

    @Override
    public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
        if (!(event.getTarget() instanceof TextField)) {
            EditorGlobals.stage.setKeyboardFocus(this.editorUi.getTopDialog());
        }
        return EditorGlobals.stage.hit(x, y, true) != null;
    }

    @Override
    public void touchDragged(InputEvent event, float x, float y, int pointer) {
        if (EditorGlobals.stage.hit(x, y, true) != null) {
            event.handle();
        }
    }

    @Override
    public boolean mouseMoved(InputEvent event, float x, float y) {
        Vector2 screenPos = EditorGlobals.stage.stageToScreenCoordinates(EditorGlobals.tempVec2(event.getStageX(), event.getStageY()));
        this.editorUi.topBar.viewportZoomPanel.onMouseMoved(screenPos.x, screenPos.y);
        if (EditorGlobals.stage.hit(x, y, true) != null) {
            event.handle();
            EditorGlobals.editor.viewportInput.mouseMoved(Integer.MAX_VALUE, Integer.MAX_VALUE);
        } else {
            EditorGlobals.stage.setScrollFocus((Actor)null);
        }
        return super.mouseMoved(event, x, y);
    }

    @Override
    public boolean keyDown(InputEvent event, int keycode) {
        if (keycode == Keys.ENTER) {
            if (event.getTarget() instanceof NumericTextField) {
                NumericTextField target = (NumericTextField)event.getTarget();
                if (target.restoreDefaultOnEnter && target.getText().length() == 0) {
                    target.setValue(target.defaultValue);
                }
            }
        }
        return false;
    }
}

