package com.ownProject.rigflow.editor.ui.menu;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.EditorErrors;
import com.ownProject.rigflow.editor.utils.RecentPaths;

final class MainMenuSaveProjectListener extends ChangeListener {
    final MainMenu mainMenu;

    MainMenuSaveProjectListener(MainMenu mainMenu) {
        this.mainMenu = mainMenu;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        this.mainMenu.hideMenu();
        EditorGlobals.editor.cancelMode();
        if (EditorGlobals.editor.project.filePath == null) {
            this.mainMenu.saveProjectAsButton.toggle();
            return;
        }
        FileHandle file = Gdx.files.absolute(EditorGlobals.editor.project.filePath);
        if (!file.exists()) {
            this.mainMenu.saveProjectAsButton.toggle();
            return;
        }
        EditorGlobals.ui.welcomeScreen.hideWelcome(false, null);
        // This save owns the task to run after saving from here on, so cancelling the version warning drops it
        // instead of leaving it for a later save. (Save As above takes it over itself.)
        Runnable afterSaveTask = this.mainMenu.afterSaveTask;
        this.mainMenu.afterSaveTask = null;
        EditorGlobals.ui.confirmNewerVersionSave(new MainMenuSaveAndContinueTask(this, file, afterSaveTask));
    }

    static final class MainMenuSaveAndContinueTask implements Runnable {
        final FileHandle projectFile;
        final MainMenuSaveProjectListener saveListener;
        private final Runnable afterSaveTask;

        MainMenuSaveAndContinueTask(MainMenuSaveProjectListener saveListener, FileHandle fileHandle, Runnable afterSaveTask) {
            this.saveListener = saveListener;
            this.projectFile = fileHandle;
            this.afterSaveTask = afterSaveTask;
        }

        @Override
        public void run() {
            EditorGlobals.ui.runWithProgressDialog(EditorGlobals.localize("Save Project"), EditorGlobals.localize("Saving project, please wait..."), true, false, new Runnable() {
                @Override
                public void run() {
                    try {
                        if (!EditorGlobals.editor.animateMode) {
                            int skeletonCount = EditorGlobals.editor.project.skeletons.size;
                            for (int j = 0; j < skeletonCount; ++j) {
                                EditorGlobals.editor.project.skeletons.get(j).updateBounds();
                            }
                        }
                    }
                    catch (Throwable e) {
                        EditorGlobals.logError("Error saving project:", e);
                        EditorErrors.submit(false);
                        EditorGlobals.ui.showErrorDialog(EditorGlobals.localize("Error saving project"), EditorGlobals.localize("An error occurred while saving the project file."));
                        return;
                    }
                    try {
                        if (!EditorGlobals.editor.projectIO.saveProject(EditorGlobals.editor.project, projectFile, true)) {
                            EditorGlobals.ui.showMessageDialog(EditorGlobals.localize("Error saving project"), EditorGlobals.localize("The project file could not be written. Please try saving at a different location."), false, new Runnable() {
                                @Override
                                public void run() {
                                    // the Save As dialog opened next takes the task over
                                    MainMenu mainMenu = MainMenuSaveAndContinueTask.this.saveListener.mainMenu;
                                    mainMenu.afterSaveTask = afterSaveTask;
                                    mainMenu.saveProjectAsButton.toggle();
                                }
                            });
                            return;
                        }
                    }
                    catch (Throwable e) {
                        EditorGlobals.logError("Error saving project:", e);
                        EditorGlobals.ui.showErrorDialog(EditorGlobals.localize("Error saving project"), EditorGlobals.localize("An error occurred while saving the project file."));
                        return;
                    }
                    EditorGlobals.ui.scheduleAutoBackup();
                    RecentPaths.addRecentPath(RecentPathType.projectFile, false, EditorGlobals.editor.project.filePath, false);
                    UndoManager.markClean();
                    EditorGlobals.editor.project.backedUpStateHash = UndoManager.getStateHash();
                    EditorGlobals.editor.project.lastCheckedStateHash = UndoManager.getStateHash();
                    EditorGlobals.ui.showToast(EditorGlobals.localize("Project saved") + ": " + projectFile.nameWithoutExtension());
                    if (afterSaveTask != null) {
                        afterSaveTask.run();
                    }
                }
            });
        }
    }
}
