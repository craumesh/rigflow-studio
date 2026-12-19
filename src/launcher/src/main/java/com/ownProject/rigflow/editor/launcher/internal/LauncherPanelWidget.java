package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;
import com.ownProject.rigflow.editor.launcher.internal.NineSliceImage;

public final class LauncherPanelWidget
extends NineSliceImage {
    private Launcher launcher;

    public LauncherPanelWidget(Launcher launcher, String imageName) {
        super(launcher, imageName);
        this.launcher = launcher;
    }
}

