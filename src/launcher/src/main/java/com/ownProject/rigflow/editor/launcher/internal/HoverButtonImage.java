package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;
import com.ownProject.rigflow.editor.launcher.internal.NineSliceImage;

public final class HoverButtonImage
extends NineSliceImage {
    private Launcher launcher;

    public HoverButtonImage(Launcher launcher, String string) {
        super(launcher, string);
        this.launcher = launcher;
    }
}

