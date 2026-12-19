package org.rigflow.editor.playback;

import com.badlogic.gdx.Gdx;
import org.rigflow.editor.project.RequestRenderSecondFrameTask;

public final class RequestRenderFramesTask implements Runnable {
    private Runnable nextFrameTask = new RequestRenderSecondFrameTask();

    @Override
    public void run() {
        Gdx.graphics.requestRendering();
        Gdx.app.postRunnable(this.nextFrameTask);
    }
}

