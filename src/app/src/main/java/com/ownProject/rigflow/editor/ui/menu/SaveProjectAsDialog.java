package com.ownProject.rigflow.editor.ui.menu;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.tree.AssetFolderTreeNode;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowseDialog;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.RecentPaths;

final class SaveProjectAsDialog extends FileBrowseDialog {
    final ShowSaveProjectAsDialogTask saveAsTask;
    /** Run after the project is saved; taken once, by the first file chosen. */
    private Runnable afterSaveTask;

    SaveProjectAsDialog(ShowSaveProjectAsDialogTask saveAsTask, Runnable afterSaveTask, String title, String browserTitle, String fileType, String[] fileExtensions, RecentPathType primaryPathType, RecentPathType secondaryPathType, boolean selectFolder, boolean mustExist, String initialPath, boolean autoBrowse) {
        super(title, browserTitle, fileType, fileExtensions, primaryPathType, secondaryPathType, selectFolder, mustExist, initialPath, autoBrowse);
        this.saveAsTask = saveAsTask;
        this.afterSaveTask = afterSaveTask;
    }

    @Override
    public FileHandle acceptFile(FileHandle fileHandle) {
        if (!fileHandle.extension().equals("rigflow")) {
            fileHandle = fileHandle.sibling(fileHandle.name() + ".rigflow");
        }
        return fileHandle;
    }

    @Override
    public void onFileChosen(FileHandle fileHandle) {
        Runnable saveTask = this.afterSaveTask;
        this.afterSaveTask = null;
        saveTask = new SaveProjectAsTask(this, fileHandle, saveTask);
        if (fileHandle.exists()) {
            Gdx.app.postRunnable(new ConfirmOverwriteFileTask(saveTask));
        } else {
            saveTask.run();
        }
    }

    static final class ConfirmOverwriteFileTask implements Runnable {
        final Runnable saveTask;

        ConfirmOverwriteFileTask(Runnable saveTask) {
            this.saveTask = saveTask;
        }

        @Override
        public void run() {
            new EditorDialog(EditorGlobals.localize("Existing File")) {
                @Override
                public void onResult(Object result) {
                    if (result.equals("overwrite")) {
                        saveTask.run();
                    }
                }
            }.text(EditorGlobals.localize("A file already exists at this location.")).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Overwrite"), "save"), "overwrite").button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), "cancel").key(Keys.ESCAPE, "cancel").show(EditorGlobals.stage);
        }
    }

    static final class SaveProjectAsTask implements Runnable {
        final FileHandle projectFile;
        final Runnable afterSaveTask;
        final SaveProjectAsDialog browseDialog;

        SaveProjectAsTask(SaveProjectAsDialog dialog, FileHandle fileHandle, Runnable afterSaveTask) {
            this.browseDialog = dialog;
            this.projectFile = fileHandle;
            this.afterSaveTask = afterSaveTask;
        }

        @Override
        public void run() {
            EditorGlobals.ui.runWithProgressDialog(EditorGlobals.localize("Save Project"), EditorGlobals.localize("Saving project, please wait..."), true, false, new Runnable() {
                @Override
                public void run() {
                    if (!EditorGlobals.editor.animateMode) {
                        int syncCount = EditorGlobals.editor.project.skeletons.size;
                        for (int j = 0; j < syncCount; ++j) {
                            EditorGlobals.editor.project.skeletons.get(j).updateBounds();
                        }
                    }
                    Project project = EditorGlobals.editor.project;
                    // what a failed save puts back: the paths as they were written, not re-resolved
                    String oldFilePath = project.filePath;
                    long oldBackedUpStateHash = project.backedUpStateHash;
                    long oldLastCheckedStateHash = project.lastCheckedStateHash;
                    int skeletonCount = project.skeletons.size;
                    String[] oldImagesPaths = new String[skeletonCount];
                    String[] oldAudioPaths = new String[skeletonCount];
                    for (int index = 0; index < skeletonCount; ++index) {
                        SkeletonModel skeletonModel = project.skeletons.get(index);
                        oldImagesPaths[index] = skeletonModel.imagesPath;
                        oldAudioPaths[index] = skeletonModel.audioPath;
                        FileHandle folder = skeletonModel.imagesNode.getFile();
                        skeletonModel.imagesPath = folder == null ? "" : folder.path();
                        FileHandle file = skeletonModel.audioNode.getFile();
                        skeletonModel.audioPath = file == null ? "" : file.path();
                    }
                    Runnable restore = new Runnable() {
                        @Override
                        public void run() {
                            project.filePath = oldFilePath;
                            project.backedUpStateHash = oldBackedUpStateHash;
                            project.lastCheckedStateHash = oldLastCheckedStateHash;
                            for (int j = 0; j < skeletonCount; ++j) {
                                project.skeletons.get(j).imagesPath = oldImagesPaths[j];
                                project.skeletons.get(j).audioPath = oldAudioPaths[j];
                            }
                        }
                    };
                    project.setFilePath(projectFile.toString());
                    try {
                        if (!EditorGlobals.editor.projectIO.saveProject(project, projectFile, true)) {
                            restore.run();
                            EditorGlobals.ui.showMessageDialog(EditorGlobals.localize("Error saving project"), EditorGlobals.localize("The project file could not be written. Please try saving at a different location."), false, new Runnable() {
                                @Override
                                public void run() {
                                    // the Save As dialog opened next takes the task over
                                    MainMenu mainMenu = SaveProjectAsTask.this.browseDialog.saveAsTask.saveAsListener.mainMenu;
                                    mainMenu.afterSaveTask = afterSaveTask;
                                    mainMenu.saveProjectAsButton.toggle();
                                }
                            });
                            return;
                        }
                    }
                    catch (Throwable e) {
                        restore.run();
                        EditorGlobals.logError("Error saving project:", e);
                        EditorGlobals.ui.showErrorDialog(EditorGlobals.localize("Error saving project"), EditorGlobals.localize("An error occurred while saving the project file."));
                        return;
                    }
                    EditorGlobals.ui.scheduleAutoBackup();
                    RecentPaths.addRecentPath(RecentPathType.projectFile, false, projectFile.toString(), false);
                    UndoManager.markClean();
                    EditorGlobals.ui.titleBarPanel.setProjectTitle(projectFile.nameWithoutExtension());
                    EditorGlobals.ui.showToast(EditorGlobals.localize("Project saved") + ": " + projectFile.nameWithoutExtension());
                    AssetFolderTreeNode.reloadAll(500, 1000);
                    if (afterSaveTask != null) {
                        afterSaveTask.run();
                    }
                }
            });
        }
    }
}
