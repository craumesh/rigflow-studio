package com.ownProject.rigflow.editor.app;

import java.io.PrintWriter;
import java.io.StringWriter;

public final class ConsoleLog {
    public static String integrityFailedMessage = "Rigflow integrity check failed.";

    public static void info(String message) {
        System.out.println(message);
    }

    public static void warn(String message, Throwable throwable) {
        String text = "WARNING: " + message + ConsoleLog.getStackTraceText(throwable);
        if (text.endsWith("\n")) {
            System.out.print(text);
        } else {
            System.out.println(text);
        }
    }

    public static void error(String message, Throwable throwable) {
        String text = "ERROR: " + message + ConsoleLog.getStackTraceText(throwable);
        if (text.endsWith("\n")) {
            System.out.print(text);
        } else {
            System.out.println(text);
        }
    }

    private static String getStackTraceText(Throwable throwable) {
        if (throwable == null) {
            return "";
        }
        StringWriter stringWriter = new StringWriter(512);
        stringWriter.append("\n");
        throwable.printStackTrace(new PrintWriter(stringWriter));
        return stringWriter.toString();
    }
}

