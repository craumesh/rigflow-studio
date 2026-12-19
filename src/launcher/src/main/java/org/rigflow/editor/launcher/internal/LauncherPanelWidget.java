package org.rigflow.editor.launcher.internal;

import org.rigflow.editor.launcher.Launcher;
import org.rigflow.editor.launcher.internal.NineSliceImage;

public final class LauncherPanelWidget
extends NineSliceImage {
    private Launcher launcher;

    public LauncherPanelWidget(Launcher launcher, String imageName) {
        super(launcher, imageName);
        this.launcher = launcher;
    }
}

