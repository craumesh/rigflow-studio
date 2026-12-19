package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.utils.Align;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.menu.PopupMenuTable;

public class EditorSelectBox<T> extends SelectBox<T> {
    public static final InputListener keyStopListener = new InputListener() {
        @Override
        public boolean keyDown(InputEvent inputEvent, int keycode) {
            if (!(EditorGlobals.isCtrlKey(keycode) || EditorGlobals.isShiftKey(keycode) || EditorGlobals.isAltKey(keycode))) {
                inputEvent.stop();
                return true;
            }
            return false;
        }

        @Override
        public boolean keyTyped(InputEvent inputEvent, char ch) {
            inputEvent.stop();
            return true;
        }
    };

    public EditorSelectBox(boolean scrollingDisabled, String styleName) {
        super(EditorGlobals.skin, styleName);
        this.setScrollingDisabled(scrollingDisabled);
    }

    public EditorSelectBox(boolean scrollingDisabled) {
        super(EditorGlobals.skin);
        this.setScrollingDisabled(scrollingDisabled);
    }

    @Override
    public final void showScrollPane() {
        super.showScrollPane();
        SelectBox.SelectBoxScrollPane<T> scrollPane = this.getScrollPane();
        float scrollPaneY = scrollPane.localToStageCoordinates(EditorGlobals.tempVec2A.set(0.0f, 0.0f)).y;
        float selectBoxY = this.localToStageCoordinates(EditorGlobals.tempVec2A.set(0.0f, 0.0f)).y;
        scrollPane.moveBy(0.0f, scrollPaneY <= selectBoxY ? 0.0f : -8.0f);
    }

    @Override
    public final void onShow(Actor actor, boolean below) {
        EditorGlobals.stage.addListener(keyStopListener);
        actor.getColor().a = 0.0f;
        if (EditorGlobals.advancedPrefs.animations) {
            actor.setScale(1.0f, 0.0f);
            actor.setOrigin(below ? Align.top : Align.bottom);
            actor.addAction(Actions.parallel(Actions.fadeIn(0.15f, Interpolation.pow2Out), Actions.scaleTo(1.0f, 1.0f, 0.2f, PopupMenuTable.showInterpolation)));
        } else {
            actor.setScale(1.0f);
            actor.addAction(Actions.fadeIn(0.1f, Interpolation.pow2Out));
        }
    }

    @Override
    public final void onHide(Actor actor) {
        EditorGlobals.stage.removeListener(keyStopListener);
        actor.getColor().a = 1.0f;
        actor.setScale(1.0f);
        if (EditorGlobals.advancedPrefs.animations) {
            float duration = 0.2f;
            actor.addAction(Actions.sequence(Actions.parallel(Actions.alpha(0.4f, duration, Interpolation.fade), Actions.scaleTo(1.0f, 0.0f, duration, PopupMenuTable.hideInterpolation)), Actions.removeActor()));
        } else {
            actor.addAction(Actions.sequence(Actions.fadeOut(0.1f, Interpolation.pow2Out), Actions.removeActor()));
        }
    }
}

