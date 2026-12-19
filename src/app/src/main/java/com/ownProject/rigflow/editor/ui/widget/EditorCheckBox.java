package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Align;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public class EditorCheckBox extends CheckBox {
    public EditorCheckBox(String text, String styleName) {
        super(text, EditorGlobals.skin, styleName);
        this.initCheckBox();
    }

    public EditorCheckBox(String text) {
        super(text, EditorGlobals.skin);
        this.initCheckBox();
    }

    private void initCheckBox() {
        this.padTop(-2.0f);
        this.getImageCell().minWidth(Value.prefWidth);
        this.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                playToggleAnimation();
            }
        });
    }

    public final void playToggleAnimation() {
        if (!EditorGlobals.advancedPrefs.animations) {
            return;
        }
        if (this.isDisabled()) {
            return;
        }
        Actor actor = this.getImage();
        actor.setOrigin(Align.center);
        actor.setScale(1.0f);
        if (this.isChecked()) {
            actor.addAction(Actions.sequence(Actions.scaleTo(1.45f, 1.45f, 0.1f, Interpolation.pow2Out), Actions.scaleTo(1.0f, 1.0f, 0.1f, Interpolation.linear)));
        } else {
            actor.addAction(Actions.sequence(Actions.scaleTo(0.65f, 0.65f, 0.1f, Interpolation.pow2Out), Actions.scaleTo(1.0f, 1.0f, 0.1f, Interpolation.linear)));
        }
    }
}

