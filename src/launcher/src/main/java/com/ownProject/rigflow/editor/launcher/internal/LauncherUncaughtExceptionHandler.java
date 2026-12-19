package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;
import com.ownProject.rigflow.editor.launcher.internal.LauncherErrorHandler;

final class LauncherUncaughtExceptionHandler
implements Thread.UncaughtExceptionHandler {
    LauncherUncaughtExceptionHandler() {
    }

    @Override
    public final void uncaughtException(Thread thread, Throwable error) {
        try {
            LauncherErrorHandler.handle((Throwable)error);
        }
        catch (Throwable throwable) {
            error = (Throwable)LauncherErrorHandler.lock;
            synchronized (error) {
                if (!LauncherErrorHandler.fallbackEnabled) {
                    return;
                }
                LauncherErrorHandler.fallbackEnabled = false;
                LauncherErrorHandler.reportPending = true;
                LauncherErrorHandler.externalHandlerClass = null;
                System.out.println("ERROR: Error during error handling.");
                throwable.printStackTrace(System.out);
                LauncherErrorHandler.submit("Error during error handling.", throwable, Launcher.launchVersion, true);
            }
        }
    }
}

