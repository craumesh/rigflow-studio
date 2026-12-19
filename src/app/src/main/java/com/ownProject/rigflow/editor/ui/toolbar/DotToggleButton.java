package com.ownProject.rigflow.editor.ui.toolbar;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton.ImageButtonStyle;
import com.badlogic.gdx.utils.Scaling;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class DotToggleButton extends ImageButton {

    public DotToggleButton() {
        super(new ImageButtonStyle());
        this.getImage().setScaling(Scaling.none);
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        this.getStyle().imageUp = this.isDisabled() ? EditorGlobals.ui.dotDisabledDrawable : (this.isChecked() || this.isPressed() ? (this.isOver() ? EditorGlobals.ui.dotOverDrawable : EditorGlobals.ui.dotCheckedDrawable) : EditorGlobals.ui.dotUpDrawable);
        float originalX = this.getX();
        this.setX(originalX - 2.0f);
        super.draw(batch, parentAlpha);
        this.setX(originalX);
    }
}

