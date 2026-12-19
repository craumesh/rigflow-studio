package com.ownProject.rigflow.editor.ui.find;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.ownProject.rigflow.editor.ui.widget.NumericTextField;

public final class SelectAllSearchTextTask implements Runnable {
    private Actor actor;

    public SelectAllSearchTextTask(Actor target) {
        this.actor = target;
    }

    @Override
    public void run() {
        ((NumericTextField)this.actor).selectAll();
    }
}

