package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;

public final class LaunchVersionTask
implements Runnable {
    private String version;
    private long expectedLength;
    private Launcher launcher;

    public LaunchVersionTask(Launcher launcher, String version, long expectedLength) {
        this.launcher = launcher;
        this.version = version;
        this.expectedLength = expectedLength;
    }

    @Override
    public final void run() {
        this.launcher.launchVersion(this.version, this.expectedLength);
    }
}

