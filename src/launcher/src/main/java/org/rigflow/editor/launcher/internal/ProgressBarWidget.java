package org.rigflow.editor.launcher.internal;

import org.rigflow.editor.launcher.Launcher;
import org.rigflow.editor.launcher.internal.LauncherButton;

public final class ProgressBarWidget
extends LauncherButton {
    public ProgressBarWidget(Launcher launcher, String text, int x, int y, int width, int height) {
        super(launcher, text, x, y, width, height);
    }

    @Override
    final void activate() {
        Runtime.getRuntime().halt(0);
    }
}

