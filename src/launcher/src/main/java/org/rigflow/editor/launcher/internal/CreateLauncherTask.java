package org.rigflow.editor.launcher.internal;

import org.rigflow.editor.launcher.Launcher;
import org.rigflow.editor.launcher.internal.LookAndFeelSetupTask;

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

