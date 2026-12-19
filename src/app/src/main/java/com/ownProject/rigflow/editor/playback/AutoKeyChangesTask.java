package com.ownProject.rigflow.editor.playback;

import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;

public final class AutoKeyChangesTask implements Runnable {
    @Override
    public void run() {
        AnimationKeyStateManager.autoKeyChanges();
    }
}

