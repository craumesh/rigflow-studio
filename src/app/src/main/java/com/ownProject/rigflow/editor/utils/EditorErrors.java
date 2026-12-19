package com.ownProject.rigflow.editor.utils;

import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.DiagnosticContext;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.ErrorDialogTask;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.undo.UndoManager;
import java.awt.EventQueue;
import java.nio.file.InvalidPathException;

public class EditorErrors {
    public static boolean submitEnabled = true;
    private static Object errorLock = new Object();
    private static boolean errorHandled;
    public static volatile boolean captureOutput = false;
    private static String lastMemoryUsage;

    public static void uncaught(Throwable error) {
        lastMemoryUsage = null;
        if (EditorGlobals.hasCause(error, OutOfMemoryError.class)) {
            lastMemoryUsage = DiagnosticContext.getMemoryInfo();
            EditorGlobals.logWarning("Memory usage:\n" + lastMemoryUsage);
            UndoManager.clearHistory();
            EditorGlobals.forceGarbageCollection();
        }
        if (EditorGlobals.getCauseMessage(error, InvalidPathException.class).contains("Malformed input or input contains unmappable")) {
            error = new RuntimeException("Likely the locale has not been setup on this computer. For example:\nexport LANG=\"en_US.UTF-8\"\nexport LC_ALL=\"en_US.UTF-8\"", error);
        }
        String message = error.getMessage();
        if (EditorGlobals.getCauseMessage(error, InvalidPathException.class).contains("Should not get here")) {
            return;
        }
        Throwable nullError = EditorGlobals.findCause(error, NullPointerException.class);
        if (nullError != null) {
            StackTraceElement[] stackTrace = nullError.getStackTrace();
            if (stackTrace.length > 1 && stackTrace[0].getClassName().equals("sun.lwawt.macosx.CFileDialog$Task") && stackTrace[0].getMethodName().equals("run")) {
                return;
            }
        }
        synchronized (errorLock) {
            if (errorHandled) {
                return;
            }
            errorHandled = true;
        }
        if (message != null && message.contains("OpenGL is not supported by the video driver")) {
            EditorGlobals.logError("Sorry, OpenGL is not supported by your video driver.");
            EditorGlobals.logError("Please ensure your graphics card drivers are up to date.");
            EditorGlobals.logError("Graphics information:");
            EditorGlobals.logError(EditorErrors.afterColon(message));
        } else if (message != null && message.contains("OpenGL 2.0 or higher with the FBO extension is required")) {
            EditorGlobals.logError("Sorry, your video driver must support OpenGL 2.0 or higher with the FBO extension.");
            EditorGlobals.logError("Please ensure your graphics card drivers are up to date.");
            EditorGlobals.logError("Graphics information:");
            EditorGlobals.logError("OpenGL version: " + EditorErrors.afterColon(message));
        } else if (message != null && message.contains("Error compiling shader:")) {
            EditorGlobals.logError("Sorry, your graphics card driver was unable to compile a shader.");
            EditorGlobals.logError("Please ensure your graphics card drivers are up to date.", error);
        } else {
            EditorGlobals.logError("An unexpected error has occurred:", error);
        }
        if (message != null && message.contains("Please note libxrandr is required")) {
            EditorUi.exit(1);
        }
        Editor.disposeLauncherFrame();
        EventQueue.invokeLater(new ErrorDialogTask(error, message));
    }

    static String afterColon(String text) {
        int colonIndex = text.indexOf(':');
        if (colonIndex == -1) {
            return "";
        }
        return text.substring(colonIndex + 1).trim();
    }

    public static void submit(boolean fatal) {
        if (fatal) {
            EditorUi.exit(1);
        }
    }
}

