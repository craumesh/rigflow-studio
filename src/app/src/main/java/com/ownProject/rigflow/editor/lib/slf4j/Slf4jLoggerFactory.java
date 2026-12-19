package com.ownProject.rigflow.editor.lib.slf4j;

import com.ownProject.rigflow.editor.lib.poly2tri.Logger;
import java.io.IOException;
import java.net.URL;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class Slf4jLoggerFactory {
    private static int initializationState = 0;
    private static SubstituteLoggerFactory tempFactory = new SubstituteLoggerFactory();
    private static NopLoggerFactory nopFallbackFactory = new NopLoggerFactory();
    private static final String[] API_COMPATIBILITY_LIST = new String[]{"1.6", "1.7"};
    private static String staticLoggerBinderPath = "org/slf4j/impl/StaticLoggerBinder.class";

    private Slf4jLoggerFactory() {
    }

    private static void bind() {
        try {
            Set<URL> binderPathSet = Slf4jLoggerFactory.findStaticLoggerBinderPaths();
            if (Slf4jLoggerFactory.isAmbiguousBinding(binderPathSet)) {
                Slf4jUtil.report("Class path contains multiple SLF4J bindings.");
                for (URL url : binderPathSet) {
                    Slf4jUtil.report("Found binding in [" + url + "]");
                }
                Slf4jUtil.report("See http://www.slf4j.org/codes.html#multiple_bindings for an explanation.");
            }
            StaticLoggerBinder.getSingleton();
            initializationState = 3;
            if (Slf4jLoggerFactory.isAmbiguousBinding((Set)binderPathSet)) {
                StaticLoggerBinder.getSingleton();
                Slf4jUtil.report("Actual binding is of type [" + StaticLoggerBinder.LOGGER_FACTORY_CLASS_NAME + "]");
            }
            Slf4jLoggerFactory.emitSubstituteLoggerWarning();
        }
        catch (NoClassDefFoundError e) {
            String message = e.getMessage();
            if (message != null && (message.indexOf("org/slf4j/impl/StaticLoggerBinder") != -1 || message.indexOf("org.slf4j.impl.StaticLoggerBinder") != -1)) {
                initializationState = 4;
                Slf4jUtil.report("Failed to load class \"org.slf4j.impl.StaticLoggerBinder\".");
                Slf4jUtil.report("Defaulting to no-operation (NOP) logger implementation");
                Slf4jUtil.report("See http://www.slf4j.org/codes.html#StaticLoggerBinder for further details.");
            }
            Slf4jLoggerFactory.failedBinding(e);
            throw e;
        }
        catch (NoSuchMethodError e) {
            String message = e.getMessage();
            if (message != null && message.indexOf("org.slf4j.impl.StaticLoggerBinder.getSingleton()") != -1) {
                initializationState = 2;
                Slf4jUtil.report("slf4j-api 1.6.x (or later) is incompatible with this binding.");
                Slf4jUtil.report("Your binding is version 1.5.5 or earlier.");
                Slf4jUtil.report("Upgrade your binding to version 1.6.x.");
            }
            throw e;
        }
        catch (Exception e) {
            Slf4jLoggerFactory.failedBinding(e);
            throw new IllegalStateException("Unexpected initialization failure", e);
        }
        if (initializationState == 3) {
            Slf4jLoggerFactory.versionSanityCheck();
        }
    }

    private static void failedBinding(Throwable cause) {
        initializationState = 2;
        Slf4jUtil.report("Failed to instantiate SLF4J LoggerFactory", cause);
    }

    private static void emitSubstituteLoggerWarning() {
        List<String> list = tempFactory.getLoggerNames();
        if (list.size() == 0) {
            return;
        }
        Slf4jUtil.report("The following loggers will not work because they were created");
        Slf4jUtil.report("during the default configuration phase of the underlying logging system.");
        Slf4jUtil.report("See also http://www.slf4j.org/codes.html#substituteLogger");
        for (int j = 0; j < list.size(); ++j) {
            String loggerName = list.get(j);
            Slf4jUtil.report(loggerName);
        }
    }

    private static void versionSanityCheck() {
        try {
            String requestedVersion = StaticLoggerBinder.requestedApiVersion;
            boolean isMatch = false;
            for (int j = 0; j < API_COMPATIBILITY_LIST.length; ++j) {
                if (!requestedVersion.startsWith(API_COMPATIBILITY_LIST[j])) continue;
                isMatch = true;
            }
            if (!isMatch) {
                Slf4jUtil.report("The requested version " + requestedVersion + " by your slf4j binding is not compatible with " + Arrays.asList(API_COMPATIBILITY_LIST).toString());
                Slf4jUtil.report("See http://www.slf4j.org/codes.html#version_mismatch for further details.");
            }
        }
        catch (NoSuchFieldError ignored) {
            // bindings older than 1.6 have no requestedApiVersion
        }
        catch (Throwable e) {
            Slf4jUtil.report("Unexpected problem occured during version sanity check", e);
        }
    }

    private static Set<URL> findStaticLoggerBinderPaths() {
        LinkedHashSet<URL> linkedHashSet = new LinkedHashSet<URL>();
        try {
            ClassLoader resources = Slf4jLoggerFactory.class.getClassLoader();
            Enumeration<URL> paths = resources == null ? ClassLoader.getSystemResources(staticLoggerBinderPath) : resources.getResources(staticLoggerBinderPath);
            while (paths.hasMoreElements()) {
                URL url = paths.nextElement();
                linkedHashSet.add(url);
            }
        }
        catch (IOException e) {
            Slf4jUtil.report("Error getting resources from path", e);
        }
        return linkedHashSet;
    }

    private static boolean isAmbiguousBinding(Set<URL> paths) {
        return paths.size() > 1;
    }

    public static Logger getLogger(Class<?> cls) {
        String name = cls.getName();
        if (initializationState == 0) {
            initializationState = 1;
            Slf4jLoggerFactory.bind();
        }
        ILoggerFactory loggerFactory;
        switch (initializationState) {
            case 3:
                StaticLoggerBinder binder = StaticLoggerBinder.getSingleton();
                loggerFactory = binder.loggerFactory;
                break;
            case 4:
                loggerFactory = nopFallbackFactory;
                break;
            case 2:
                throw new IllegalStateException("org.slf4j.LoggerFactory could not be successfully initialized. See also http://www.slf4j.org/codes.html#unsuccessfulInit");
            case 1:
                loggerFactory = tempFactory;
                break;
            default:
                throw new IllegalStateException("Unreachable code");
        }
        return loggerFactory.getLogger(name);
    }
}

