package com.ownProject.rigflow.editor.launcher.internal;

import com.ownProject.rigflow.editor.launcher.Launcher;
import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import com.ownProject.rigflow.editor.launcher.internal.LauncherErrorHandler;
import com.ownProject.rigflow.editor.launcher.internal.LaunchProgressCurve;
import com.ownProject.rigflow.editor.launcher.internal.LauncherPlatform;

public final class EditorLaunchTask
implements Runnable {
    private LaunchProgressCurve progressCurve = new LaunchProgressCurve(2.0f, 3.0f);
    private boolean launchReady;
    private String version;
    private long startTime;
    private String statusPrefix;
    private String displayVersion;
    private File editorJar;
    private long expectedLength;
    private Launcher launcher;

    public EditorLaunchTask(Launcher launcher, String version, long startTime, String statusPrefix, String displayVersion, File file, long expectedLength) {
        this.launcher = launcher;
        this.version = version;
        this.startTime = startTime;
        this.statusPrefix = statusPrefix;
        this.displayVersion = displayVersion;
        this.editorJar = file;
        this.expectedLength = expectedLength;
    }

    @Override
    public final void run() {
        float progress;
        Launcher launcher = this.launcher;
        float timeScale = 1.0f;
        float elapsed = (float)(System.currentTimeMillis() - this.startTime) / timeScale;
        LaunchProgressCurve curve = this.progressCurve;
        if (elapsed <= curve.riseDuration) {
            progress = (1.0f - ((float)Math.pow(curve.base, -curve.exponent * elapsed / curve.riseDuration) - curve.decay) * curve.normalization) * curve.riseDuration;
        } else {
            elapsed = ((float)Math.pow(curve.base, curve.exponent * ((elapsed - curve.riseDuration) / curve.fallDuration - 1.0f)) - curve.decay) * curve.normalization * curve.fallDuration + curve.riseDuration;
            progress = LauncherPlatform.clamp(elapsed, 0.0f, 1.0f);
        }
        float currentProgress = this.launcher.progress = progress;
        this.launcher.setStatus(null, null, this.statusPrefix + Math.min(100, (int)(currentProgress * 100.0f)) + "%");
        if (currentProgress >= 1.0f) {
            this.launcher.progress = 1.0f;
            this.launcher.animationTime = 0.0f;
            this.launcher.setStatus(null, null, "Starting: " + this.displayVersion + "...");
            this.launcher.controlsVisible = false;
            if (this.launchReady) {
                this.launcher.cancelScheduledTask();
                Method method = null;
                URLClassLoader classLoader = null;
                Launcher.launchVersion = this.version;
                if (this.launcher.editorLaunchStarted) {
                    return;
                }
                this.launcher.editorLaunchStarted = true;
                try {
                    classLoader = new URLClassLoader(new URL[]{this.editorJar.toURI().toURL()}, Launcher.class.getClassLoader());
                    Launcher.editorClass = Class.forName("com.ownProject.rigflow.editor.Editor", true, classLoader);
                    LauncherErrorHandler.externalHandlerClass = Class.forName("com.ownProject.rigflow.editor.utils.EditorErrors", true, classLoader);
                    try {
                        Launcher.editorClass.getField("launcherBuildNum").set(null, 16);
                    }
                    catch (Throwable throwable) {
                    }
                    try {
                        Launcher.editorClass.getField("launcherObjectRef").set(null, this.launcher);
                    }
                    catch (Throwable throwable) {
                    }
                    try {
                        Launcher.editorClass.getField("launcherWindowRef").set(null, this.launcher.window);
                    }
                    catch (Throwable throwable) {
                    }
                    try {
                        Launcher.editorClass.getField("launcherVersionRef").set(null, "1.0.0");
                    }
                    catch (Throwable throwable) {
                    }
                    method = Launcher.editorClass.getMethod("main", String[].class);
                }
                catch (Throwable throwable) {
                    Launcher.logError("Error reading editor archive to start: " + this.displayVersion, throwable);
                    try {
                        if (classLoader != null) {
                            classLoader.close();
                        }
                    }
                    catch (IOException iOException) {
                    }
                    LauncherErrorHandler.handle(throwable);
                    return;
                }
                try {
                    method.invoke(null, new Object[]{Launcher.options.arguments});
                    if (this.launcher.window != null) { // no window with --version
                        this.launcher.window.dispose();
                    }
                }
                catch (Throwable throwable) {
                    Launcher.logError("Unable to start: " + this.displayVersion, throwable);
                    try {
                        if (classLoader != null) {
                            classLoader.close();
                        }
                    }
                    catch (IOException iOException) {
                    }
                    LauncherErrorHandler.handle(throwable);
                    return;
                }
            }
            this.launchReady = true;
        } else {
            this.launcher.animationTime += 0.016f;
            this.launcher.animationPhase = -1;
        }
        this.launcher.repaint();
    }
}

