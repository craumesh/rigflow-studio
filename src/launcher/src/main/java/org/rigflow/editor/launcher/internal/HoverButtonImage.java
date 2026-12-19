package org.rigflow.editor.launcher.internal;

import org.rigflow.editor.launcher.Launcher;
import org.rigflow.editor.launcher.internal.NineSliceImage;

public final class HoverButtonImage
extends NineSliceImage {
    private Launcher launcher;

    public HoverButtonImage(Launcher launcher, String string) {
        super(launcher, string);
        this.launcher = launcher;
    }
}

