package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;
import java.awt.EventQueue;
import java.awt.Window;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import com.ownProject.rigflow.editor.launcher.internal.LauncherUncaughtExceptionHandler;
import com.ownProject.rigflow.editor.launcher.internal.LauncherExceptionTask;
import com.ownProject.rigflow.editor.launcher.internal.LauncherOutputStream;
import com.ownProject.rigflow.editor.launcher.internal.LauncherPlatform;

public final class LauncherErrorHandler {
    public static boolean reportPending;
    private static boolean handlingError;
    static boolean fallbackEnabled;
    static final Object lock;
    static volatile Class externalHandlerClass;

    public static void install() {
        Thread.setDefaultUncaughtExceptionHandler(new LauncherUncaughtExceptionHandler());
        try {
            FileOutputStream logFile = new FileOutputStream(LauncherPlatform.getDataFile("rigflow.log", false));
            // rigflow.log gets UTF-8; the console gets the same text in its own charset (stdout.encoding).
            System.setOut(new PrintStream(new LauncherOutputStream(new ConsoleTranscoder(System.out), logFile), true, StandardCharsets.UTF_8));
            System.setErr(new PrintStream(new LauncherOutputStream(new ConsoleTranscoder(System.err), logFile), true, StandardCharsets.UTF_8));
        }
        catch (Throwable throwable) {
            System.out.println("ERROR: Unable to set log streams.");
            throwable.printStackTrace(System.out);
        }
        System.out.println("Rigflow Launcher 1.0.0");
        System.out.println("RigFlow");
    }

    public static void handle(Throwable error) {
        if (externalHandlerClass != null) {
            try {
                externalHandlerClass.getMethod("uncaught", Throwable.class).invoke(null, error);
                return;
            }
            catch (Throwable throwable) {
            }
        }
        synchronized (lock) {
            if (handlingError) {
                return;
            }
            handlingError = true;
        }
        System.out.println("ERROR: An unexpected error has occurred:");
        error.printStackTrace(System.out);
        if (Launcher.options.commandLineMode) {
            Runtime.getRuntime().halt(1);
        }
        String launchVersion = Launcher.launchVersion;
        EventQueue.invokeLater(new LauncherExceptionTask(error, launchVersion));
    }

    public static void submit(String message, Throwable error, String version, boolean halt) {
        if (externalHandlerClass != null) {
            try {
                externalHandlerClass.getMethod("submit", String.class, Throwable.class, Boolean.TYPE).invoke(null, message, error, halt);
                return;
            }
            catch (Throwable ignored) {
            }
        }
        if (halt) {
            Runtime.getRuntime().halt(1);
        }
    }

    static {
        reportPending = true;
        fallbackEnabled = true;
        lock = new Object();
    }
}

