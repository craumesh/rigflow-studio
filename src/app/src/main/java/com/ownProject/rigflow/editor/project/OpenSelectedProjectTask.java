package com.ownProject.rigflow.editor.project;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;

final class OpenSelectedProjectTask implements Runnable {
    final FileHandle projectFile;

    OpenSelectedProjectTask(FileHandle fileHandle) {
        this.projectFile = fileHandle;
    }

    @Override
    public void run() {
        Gdx.app.postRunnable(new OpenProjectDelayFrameTask(this));
    }

    static final class OpenProjectDelayFrameTask implements Runnable {
        final OpenSelectedProjectTask selectedProjectTask;

        OpenProjectDelayFrameTask(OpenSelectedProjectTask task) {
            this.selectedProjectTask = task;
        }

        @Override
        public void run() {
            Gdx.app.postRunnable(new Runnable() {
                @Override
                public void run() {
                    Gdx.app.postRunnable(new Runnable() {
                        @Override
                        public void run() {
                            if (EditorGlobals.ui.mainMenu.openProject(OpenProjectDelayFrameTask.this.selectedProjectTask.projectFile)) {
                                EditorGlobals.ui.mainMenu.finishProjectLoad(OpenProjectDelayFrameTask.this.selectedProjectTask.projectFile, false, false);
                            }
                        }
                    });
                }
            });
        }
    }
}
