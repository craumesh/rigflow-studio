package com.ownProject.rigflow.editor.ui.titlebar;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Container;

import com.ownProject.rigflow.editor.ui.theme.UiMetrics;

public final class TitleBarContainer extends Container {

    public TitleBarContainer(Actor content) {
        super(content);
    }

    @Override
    public Actor hit(float x, float y, boolean touchable) {
        if (y >= this.getHeight() - UiMetrics.TITLE_BAR_HEIGHT) {
            return super.hit(x, y, touchable);
        }
        return null;
    }
}

