package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;

public final class ShowLauncherWindowTask
implements Runnable {
    private Launcher launcher;

    public ShowLauncherWindowTask(Launcher launcher) {
        this.launcher = launcher;
    }

    @Override
    public final void run() {
        if (this.launcher.window != null) {
            this.launcher.window.setVisible(true);
        }
    }
}

