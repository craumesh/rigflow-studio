package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.Gdx;

public final class EditorSmokeTestThread extends Thread {

    public EditorSmokeTestThread(String threadName) {
        super(threadName);
    }

    @Override
    public void run() {
        EditorGlobals.sleep(1000);
        Gdx.app.postRunnable(new Runnable() {
            @Override
            public void run() {
                EditorGlobals.ui.welcomeScreen.hideWelcome(true, null);
            }
        });
        EditorGlobals.sleep(2000);
        Gdx.app.postRunnable(new Runnable() {
            @Override
            public void run() {
                EditorGlobals.ui.enterAnimateMode();
            }
        });
        EditorGlobals.sleep(1000);
        Gdx.app.postRunnable(new Runnable() {
            @Override
            public void run() {
                EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton.toggle();
            }
        });
        EditorGlobals.sleep(3000);
        EditorGlobals.logInfo("*************** SUCCESS ***************");
        System.out.flush();
        Runtime.getRuntime().halt(0);
    }
}

