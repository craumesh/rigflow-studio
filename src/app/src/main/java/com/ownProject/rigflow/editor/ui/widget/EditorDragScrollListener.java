package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.utils.DragScrollListener;

public final class EditorDragScrollListener extends DragScrollListener {
    public EditorDragScrollListener(ScrollPane scrollPane) {
        super(scrollPane);
        float rampSeconds = 1.66f;
        float tickSeconds = 0.05f;
        float maxSpeed = 75.0f;
        this.setup(20.0f, maxSpeed, tickSeconds, rampSeconds);
    }
}

