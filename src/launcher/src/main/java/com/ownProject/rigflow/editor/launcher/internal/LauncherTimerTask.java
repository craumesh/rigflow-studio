package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;
import java.awt.EventQueue;
import java.util.TimerTask;

public final class LauncherTimerTask
extends TimerTask {
    private Runnable runnable;
    private Launcher launcher;

    public LauncherTimerTask(Launcher launcher, Runnable runnable) {
        this.launcher = launcher;
        this.runnable = runnable;
    }

    @Override
    public final void run() {
        try {
            EventQueue.invokeAndWait(this.runnable);
        }
        catch (Throwable throwable) {
            Throwable ignored = throwable;
            throwable.printStackTrace(System.out);
        }
    }
}

