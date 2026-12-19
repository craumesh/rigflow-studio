package com.ownProject.rigflow.editor.app.cli;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.PerformanceProfiler;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.export.ui.ExportDialog;
import com.ownProject.rigflow.editor.importer.SkeletonFileImporter;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.tree.AssetFolderTreeNode;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * Runs the command line commands that need the editor UI (atlas packing or image export, extra clean up, a project file
 * argument) in an editor whose GL window is created but never shown. Each command runs in its own runnable posted with
 * Gdx.app.postRunnable, and the next one is scheduled when the previous one is done. HeadlessCommandRunner runs the
 * commands that need no editor UI, all at once.
 */
public final class WindowedCommandRunner {
    private static final Array<FileHandle> pendingExportFiles = new Array<>();
    private static ExportCommand pendingExportCommand;
    private static final ThreadPoolExecutor threadPoolExecutor = EditorGlobals.createThreadPool(1, 60, "ExportCLI", false, false);

    public static void scheduleNextCommand() {
        if (!EditorGlobals.editor.headlessFlag) {
            return;
        }
        if (EditorGlobals.commandLine.headless) {
            return;
        }
        threadPoolExecutor.submit(new Runnable() {
            @Override
            public void run() {
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        WindowedCommandRunner.processNextCommand();
                    }
                });
            }
        });
    }

    public static void processNextCommand() {
        if (!EditorGlobals.editor.headlessFlag) {
            return;
        }
        if (EditorGlobals.commandLine.headless) {
            return;
        }
        if (pendingExportFiles.notEmpty()) {
            WindowedCommandRunner.exportFile(pendingExportCommand, pendingExportFiles.removeIndex(0));
            return;
        }
        Object nextCommand = CliBatchSupport.pollNextCommand(EditorGlobals.commandLine);
        if (nextCommand instanceof CleanCommand) {
            CleanCommand cleanCommand = (CleanCommand)nextCommand;
            WindowedCommandRunner.resetEditorProject();
            try {
                for (FileHandle child : CliBatchSupport.resolveCleanInputs(new FileHandle(cleanCommand.inputPath))) {
                    CliBatchSupport.cleanSingleProject(child, EditorGlobals.commandLine.extraClean, true);
                }
            } catch (CliBatchSupport.CliError e) {
                EditorGlobals.fatalError(e.getMessage(), e.getCause());
                return;
            }
            WindowedCommandRunner.scheduleNextCommand();
        } else if (nextCommand instanceof ProjectInfoCommand) {
            WindowedCommandRunner.resetEditorProject();
            SkeletonFileImporter.printProjectInfo((ProjectInfoCommand)nextCommand);
            WindowedCommandRunner.scheduleNextCommand();
        } else if (nextCommand instanceof ImportCommand) {
            WindowedCommandRunner.resetEditorProject();
            SkeletonFileImporter.runImport((ImportCommand)nextCommand);
            WindowedCommandRunner.scheduleNextCommand();
        } else if (nextCommand instanceof ExportCommand) {
            WindowedCommandRunner.processExportCommand((ExportCommand)nextCommand);
        } else if (nextCommand instanceof PackCommand) {
            WindowedCommandRunner.resetEditorProject();
            SkeletonFileImporter.runPack((PackCommand)nextCommand);
            WindowedCommandRunner.scheduleNextCommand();
        } else if (nextCommand instanceof UnpackCommand) {
            WindowedCommandRunner.resetEditorProject();
            SkeletonFileImporter.runUnpack((UnpackCommand)nextCommand);
            WindowedCommandRunner.scheduleNextCommand();
        } else {
            EditorGlobals.logInfo("Complete.");
            Runtime.getRuntime().halt(0);
        }
    }

    private static void resetEditorProject() {
        if (EditorGlobals.editor.project != null) {
            EditorGlobals.editor.project.updateSkeletons();
        }
        EditorGlobals.editor.project = Project.createDefault();
    }

    private static void processExportCommand(ExportCommand exportCommand) {
        ExportSettings exportSettings = exportCommand.exportSettings;
        WindowedCommandRunner.resetEditorProject();
        FileHandle file = new FileHandle(exportSettings.project);
        Array<FileHandle> files;
        try {
            files = CliBatchSupport.resolveExportInputs(file);
        } catch (CliBatchSupport.CliError e) {
            EditorGlobals.fatalError(e.getMessage(), e.getCause());
            return;
        }
        if (!file.isDirectory()) {
            WindowedCommandRunner.exportFile(exportCommand, files.first());
        } else {
            pendingExportFiles.addAll(files);
            pendingExportCommand = exportCommand;
            WindowedCommandRunner.scheduleNextCommand();
        }
    }

    private static void exportFile(ExportCommand exportCommand, FileHandle fileHandle) {
        ExportSettings exportSettings = exportCommand.exportSettings;
        try {
            EditorGlobals.editor.project = SkeletonFileImporter.loadProjectOrSkeleton(fileHandle);
        }
        catch (Throwable e) {
            EditorGlobals.fatalError("Unable to export.", e);
        }
        EditorGlobals.editor.updateAllSkeletons();
        AssetFolderTreeNode.reloadAll(1000, 2000);
        if (exportCommand.isClean) {
            int cleanupCount = SkeletonFileImporter.cleanUpProject(EditorGlobals.editor.project);
            if (EditorGlobals.commandLine.extraClean) {
                EditorGlobals.logInfo("Animation (extra) clean up (" + cleanupCount + "): " + fileHandle.name().replaceAll("\\.rigflow$", ""));
            } else {
                EditorGlobals.logInfo("Animation clean up (" + cleanupCount + "): " + fileHandle.name().replaceAll("\\.rigflow$", ""));
            }
        }
        EditorGlobals.logInfo(exportSettings + " export: " + fileHandle.name().replaceAll("\\.rigflow$", ""));
        EditorGlobals.ui.mainMenu.exportButton.toggle();
        ExportDialog exportDialog = EditorGlobals.ui.mainMenu.getExportDialog();
        try {
            exportDialog.applyExportSettings(exportSettings);
        }
        catch (Throwable e) {
            EditorGlobals.fatalError("Invalid export settings:\n" + exportCommand.settingsPath, e);
        }
        PerformanceProfiler.reportWarnings = true;
        exportDialog.hiding = false;
        exportDialog.result(Boolean.TRUE);
    }
}

