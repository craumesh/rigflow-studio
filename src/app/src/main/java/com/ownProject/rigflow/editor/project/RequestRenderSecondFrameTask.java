package com.ownProject.rigflow.editor.project;

import com.badlogic.gdx.Gdx;

public final class RequestRenderSecondFrameTask implements Runnable {
    private Runnable nextFrameTask = new Runnable() {
        @Override
        public void run() {
            Gdx.graphics.requestRendering();
        }
    };

    @Override
    public void run() {
        Gdx.graphics.requestRendering();
        Gdx.app.postRunnable(this.nextFrameTask);
    }
}

