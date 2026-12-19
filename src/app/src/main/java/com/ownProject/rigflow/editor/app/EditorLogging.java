package com.ownProject.rigflow.editor.app;

/** Logging and fatal error handling extracted from EditorGlobals. */
public final class EditorLogging {
    private EditorLogging() {
    }

    public static void logInfo(String message) {
        ConsoleLog.info(message);
    }

    public static void logDebug(String message) {
    }

    public static void logDebug(String message, Throwable throwable) {
    }

    public static void logWarning(String message) {
        ConsoleLog.warn(message, null);
    }

    public static void logWarning(String message, Throwable throwable) {
        ConsoleLog.warn(message, throwable);
    }

    public static void logError(String message) {
        ConsoleLog.error(message, null);
    }

    public static void logError(String message, Throwable throwable) {
        ConsoleLog.error(message, throwable);
    }

    public static void fatalError(String message) {
        fatalError(message, null);
    }

    public static void fatalError(String message, Throwable cause) {
        ConsoleLog.error(message, cause);
        Runtime.getRuntime().halt(1);
    }
}
