package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;
import com.ownProject.rigflow.editor.launcher.internal.NineSliceImage;

public final class ProgressFrameImage
extends NineSliceImage {
    private Launcher launcher;

    public ProgressFrameImage(Launcher launcher, String prefix) {
        super(launcher, prefix);
        this.launcher = launcher;
    }
}

