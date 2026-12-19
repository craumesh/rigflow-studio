package com.ownProject.rigflow.editor.lib.slf4j;

public final class StaticLoggerBinder {
    private static final StaticLoggerBinder SINGLETON = new StaticLoggerBinder();
    public static String requestedApiVersion = "1.6.99";
    public static final String LOGGER_FACTORY_CLASS_NAME = NopLoggerFactory.class.getName();
    public final ILoggerFactory loggerFactory = new NopLoggerFactory();

    public static StaticLoggerBinder getSingleton() {
        return SINGLETON;
    }

    private StaticLoggerBinder() {
    }
}

