package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.project.OpenForwardedProjectTask;

/**
 * Event-driven daemon listener that receives authenticated loopback IPC open-project
 * requests from secondary RigFlow instances with zero disk polling.
 */
public final class InstanceIpcListenerThread extends Thread {

    public InstanceIpcListenerThread(String threadName) {
        super(threadName);
        this.setDaemon(true);
    }

    @Override
    public void run() {
        while (true) {
            if (!InstanceLockManager.isServerActive()) {
                EditorGlobals.sleep(1000);
                continue;
            }
            final String forwardedPath = InstanceLockManager.acceptForwardedPath();
            if (forwardedPath == null || forwardedPath.isEmpty()) {
                continue;
            }
            Gdx.app.postRunnable(new Runnable() {
                @Override
                public void run() {
                    try {
                        FileHandle projectFile = new FileHandle(forwardedPath);
                        if (projectFile.exists()) {
                            Editor.window.restoreFromMinimized();
                            EditorGlobals.ui.runIfSaved(new OpenForwardedProjectTask(projectFile));
                        }
                    } catch (Throwable e) {
                        EditorGlobals.logWarning("Unable to open forwarded project: " + forwardedPath, e);
                    }
                }
            });
            Gdx.graphics.requestRendering();
        }
    }
}
