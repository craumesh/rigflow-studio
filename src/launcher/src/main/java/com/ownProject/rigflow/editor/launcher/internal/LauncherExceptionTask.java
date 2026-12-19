package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;
import java.awt.Desktop;
import java.io.IOException;
import javax.swing.JOptionPane;
import com.ownProject.rigflow.editor.launcher.internal.LauncherErrorHandler;
import com.ownProject.rigflow.editor.launcher.internal.LauncherPlatform;

final class LauncherExceptionTask
implements Runnable {
    private Throwable error;
    private String version;

    LauncherExceptionTask(Throwable error, String version) {
        this.error = error;
        this.version = version;
    }

    @Override
    public final void run() {
        try {
            int submitChoice = JOptionPane.showOptionDialog(null, "Sorry, an unexpected error has occurred.\nWould you like to submit the error to ownProject?", "Rigflow - Unexpected Error", 0, 0, null, new Object[]{"Submit Error", "Close"}, null);
            if (submitChoice == 0) {
                try {
                    Thread.sleep(350L);
                }
                catch (InterruptedException interruptedException) {
                }
                if (Desktop.isDesktopSupported()) {
                    int logChoice = JOptionPane.showOptionDialog(null, "The Rigflow log file may contain helpful information about the crash.", "Rigflow Error", 0, 1, null, new Object[]{"Open Log", "Close"}, null);
                    if (logChoice == 0) {
                        try {
                            Desktop.getDesktop().open(LauncherPlatform.getDataFile("rigflow.log", false).getCanonicalFile());
                        }
                        catch (IOException iOException) {}
                    }
                } else {
                    JOptionPane.showOptionDialog(null, "The Rigflow log file may contain helpful information about the crash:\n" + LauncherPlatform.getDataFile("rigflow.log", false), "Rigflow Error", 0, 1, null, new Object[]{"Close"}, null);
                }
            }
        }
        catch (Throwable throwable) {
            System.out.println("ERROR: An unexpected error has occurred attempting to show a dialog:");
            throwable.printStackTrace(System.out);
        }
        finally {
            if (Launcher.instance.window != null) { // no window with --version
                Launcher.instance.window.dispose();
            }
        }
        LauncherErrorHandler.submit("Uncaught", this.error, this.version, true);
    }
}

