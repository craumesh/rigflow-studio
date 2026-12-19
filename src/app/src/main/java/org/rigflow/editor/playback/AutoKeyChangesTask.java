package org.rigflow.editor.playback;

import org.rigflow.editor.model.AnimationKeyStateManager;

public final class AutoKeyChangesTask implements Runnable {
    @Override
    public void run() {
        AnimationKeyStateManager.autoKeyChanges();
    }
}

