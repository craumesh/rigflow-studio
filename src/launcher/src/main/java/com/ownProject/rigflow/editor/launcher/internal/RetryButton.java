package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;

public final class RetryButton
extends LauncherButton {
    private Launcher launcher;

    public RetryButton(Launcher launcher, String label, int x, int y, int width, int height) {
        super(launcher, label, x, y, width, height);
        this.launcher = launcher;
    }

    @Override
    final void activate() {
        this.launcher.launchLocalEditor();
    }
}
