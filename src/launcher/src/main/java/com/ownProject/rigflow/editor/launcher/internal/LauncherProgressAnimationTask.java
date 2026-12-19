package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;

public final class LauncherProgressAnimationTask
implements Runnable {
    private float framesPerSecond;
    private Launcher launcher;

    public LauncherProgressAnimationTask(Launcher launcher, float framesPerSecond) {
        this.launcher = launcher;
        this.framesPerSecond = framesPerSecond;
    }

    @Override
    public final void run() {
        this.launcher.advanceProgressAnimation(this.framesPerSecond);
        this.launcher.animationPhase = 1;
        this.launcher.repaint();
    }
}

