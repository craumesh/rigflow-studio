package org.rigflow.editor.launcher.internal;

import org.rigflow.editor.launcher.Launcher;
import org.rigflow.editor.launcher.internal.NineSliceImage;

public final class ProgressFrameImage
extends NineSliceImage {
    private Launcher launcher;

    public ProgressFrameImage(Launcher launcher, String prefix) {
        super(launcher, prefix);
        this.launcher = launcher;
    }
}

