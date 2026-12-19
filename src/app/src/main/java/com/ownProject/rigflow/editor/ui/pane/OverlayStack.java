package com.ownProject.rigflow.editor.ui.pane;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Stack;

public final class OverlayStack extends Stack {
    public OverlayStack(Actor child) {
        this.addActor(child);
    }
}

