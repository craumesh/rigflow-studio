package org.rigflow.editor.launcher.internal;

import org.rigflow.editor.launcher.Launcher;
import java.io.FileInputStream;

public final class LauncherFontInputStream
extends FileInputStream {
    private Launcher launcher;

    public LauncherFontInputStream(Launcher launcher, String path) throws Exception {
        super(path);
        this.launcher = launcher;
    }
}

