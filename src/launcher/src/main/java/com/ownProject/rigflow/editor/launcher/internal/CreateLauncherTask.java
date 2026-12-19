package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;
import com.ownProject.rigflow.editor.launcher.internal.LookAndFeelSetupTask;

final class CreateLauncherTask
implements Runnable {
    private LookAndFeelSetupTask setupTask;

    CreateLauncherTask(LookAndFeelSetupTask lookAndFeelSetupTask) {
        this.setupTask = lookAndFeelSetupTask;
    }

    @Override
    public final void run() {
        new Launcher();
    }
}

