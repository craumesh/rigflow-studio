package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;
import java.util.Timer;
import javax.swing.JFrame;

public final class LauncherWindow
extends JFrame {
    private Launcher launcher;

    public LauncherWindow(Launcher launcher, String title) {
        super(title);
        this.launcher = launcher;
    }

    @Override
    public final void dispose() {
        try {
            Timer timer = this.launcher.timer;
            synchronized (timer) {
                this.launcher.timerClosed = true;
                this.launcher.timer.cancel();
            }
        }
        catch (Throwable throwable) {
        }
        super.dispose();
    }
}

