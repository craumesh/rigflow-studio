package com.ownProject.rigflow.editor.app.cli;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.importer.SkeletonFileImporter;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import java.util.Comparator;
import java.util.Locale;

/**
 * Shared command polling, deterministic input discovery, and project clean-up helper for
 * {@link HeadlessCommandRunner} and {@link WindowedCommandRunner}.
 */
public final class CliBatchSupport {
    private static final Comparator<FileHandle> FILE_NAME_ORDER = Comparator.comparing(FileHandle::name);

    private CliBatchSupport() {
    }

    /** Error raised during CLI batch execution before halting the JVM at the runner boundary. */
    public static final class CliError extends RuntimeException {
        public CliError(String message) {
            super(message);
        }

        public CliError(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /**
     * Removes and returns the next queued CLI command in the single canonical execution order:
     * clean, info, import, export, pack, unpack; or {@code null} when all queues are empty.
     */
    public static Object pollNextCommand(EditorCommandLine cli) {
        if (cli.cleanCommands.notEmpty()) {
            return cli.cleanCommands.removeIndex(0);
        }
        if (cli.infoCommands.notEmpty()) {
            return cli.infoCommands.removeIndex(0);
        }
        if (cli.importCommands.notEmpty()) {
            return cli.importCommands.removeIndex(0);
        }
        if (cli.exportCommands.notEmpty()) {
            return cli.exportCommands.removeIndex(0);
        }
        if (cli.packCommands.notEmpty()) {
            return cli.packCommands.removeIndex(0);
        }
        if (cli.unpackCommands.notEmpty()) {
            return cli.unpackCommands.removeIndex(0);
        }
        if (cli.extendedCommands.notEmpty()) {
            return cli.extendedCommands.removeIndex(0);
        }
        return null;
    }

    public static Array<FileHandle> resolveExportInputs(FileHandle input) {
        if (!input.exists()) {
            throw new CliError("Input file for export does not exist: " + input.file().getAbsolutePath());
        }
        Array<FileHandle> result = new Array<>();
        if (!input.isDirectory()) {
            result.add(input);
            return result;
        }
        for (FileHandle child : input.list()) {
            String ext = child.extension().toLowerCase(Locale.ROOT);
            if (!ext.equals("rigflow") && !ext.equals("json") && !ext.equals("rfb") && !ext.equals("skel")) continue;
            result.add(child);
        }
        result.sort(FILE_NAME_ORDER);
        if (result.isEmpty()) {
            throw new CliError("No project, JSON, or binary files found for export in folder: " + input.file().getAbsolutePath());
        }
        return result;
    }

    public static Array<FileHandle> resolveCleanInputs(FileHandle input) {
        if (!input.exists()) {
            throw new CliError("Input file for animation clean up does not exist: " + input.file().getAbsolutePath());
        }
        Array<FileHandle> result = new Array<>();
        if (!input.isDirectory()) {
            result.add(input);
            return result;
        }
        for (FileHandle child : input.list()) {
            if (!child.extension().toLowerCase(Locale.ROOT).equals("rigflow")) continue;
            result.add(child);
        }
        result.sort(FILE_NAME_ORDER);
        return result;
    }

    public static Array<FileHandle> resolveImportInputs(FileHandle input) {
        if (!input.exists()) {
            throw new CliError("Input file for project import does not exist: " + input.file().getAbsolutePath());
        }
        Array<FileHandle> result = new Array<>();
        if (!input.isDirectory()) {
            result.add(input);
            return result;
        }
        for (FileHandle child : input.list()) {
            String ext = child.extension().toLowerCase(Locale.ROOT);
            if (!ext.equals("rigflow") && !ext.equals("json") && !ext.equals("rfb") && !ext.equals("skel")) continue;
            result.add(child);
        }
        result.sort(FILE_NAME_ORDER);
        return result;
    }

    public static int cleanSingleProject(FileHandle fileHandle, boolean extraClean, boolean setEditorProject) {
        ProjectIO projectIO = new ProjectIO();
        Project project;
        try {
            project = projectIO.loadProject(fileHandle);
            projectIO.logWarnings();
        } catch (Throwable e) {
            throw new CliError("Error loading project: " + fileHandle.path(), e);
        }
        if (setEditorProject) {
            EditorGlobals.editor.project = project;
        }
        int cleaned = SkeletonFileImporter.cleanUpProject(project);
        String label = extraClean ? "Animation (extra) clean up (" : "Animation clean up (";
        EditorGlobals.logInfo(label + cleaned + "): " + fileHandle.name().replaceAll("\\.rigflow$", ""));
        try {
            if (!projectIO.saveProject(project, fileHandle, true)) {
                throw new CliError("Error saving project: " + fileHandle.file().getAbsolutePath());
            }
        } catch (CliError e) {
            throw e;
        } catch (Throwable e) {
            throw new CliError("Error saving project: " + fileHandle.path(), e);
        }
        return cleaned;
    }
}
