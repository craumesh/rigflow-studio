package com.ownProject.rigflow.editor.lib.slf4j;

public final class Slf4jUtil {
    public static void report(String message, Throwable throwable) {
        System.err.println(message);
        System.err.println("Reported exception:");
        throwable.printStackTrace();
    }

    public static void report(String message) {
        System.err.println("SLF4J: " + message);
    }
}

