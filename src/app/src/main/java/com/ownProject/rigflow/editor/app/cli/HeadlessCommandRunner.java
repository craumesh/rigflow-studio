package com.ownProject.rigflow.editor.app.cli;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.PerformanceProfiler;
import com.ownProject.rigflow.editor.export.BinaryExportOperation;
import com.ownProject.rigflow.editor.export.ExportBinary;
import com.ownProject.rigflow.editor.export.ExportJson;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.export.JsonExportOperation;
import com.ownProject.rigflow.editor.importer.SkeletonFileImporter;

/**
 * Executes headless CLI batch operations (clean, info, import, export, pack, unpack).
 */
public final class HeadlessCommandRunner {
    public static void runPendingCommands() {
        if (!EditorGlobals.editor.headlessFlag) {
            return;
        }
        if (!EditorGlobals.commandLine.headless) {
            return;
        }
        try {
            HeadlessCommandRunner.executeAll(EditorGlobals.commandLine);
        } catch (CliBatchSupport.CliError e) {
            EditorGlobals.fatalError(e.getMessage(), e.getCause());
            return;
        }
        EditorGlobals.logInfo("Complete.");
        Runtime.getRuntime().halt(0);
    }

    static void executeAll(EditorCommandLine commandLine) {
        Object command;
        while ((command = CliBatchSupport.pollNextCommand(commandLine)) != null) {
            if (command instanceof CleanCommand) {
                HeadlessCommandRunner.runCleanCommand((CleanCommand)command);
            } else if (command instanceof ProjectInfoCommand) {
                SkeletonFileImporter.printProjectInfo((ProjectInfoCommand)command);
            } else if (command instanceof ImportCommand) {
                SkeletonFileImporter.runImportThrowing((ImportCommand)command);
            } else if (command instanceof ExportCommand) {
                HeadlessCommandRunner.runExportCommand((ExportCommand)command);
            } else if (command instanceof PackCommand) {
                SkeletonFileImporter.runPack((PackCommand)command);
            } else if (command instanceof UnpackCommand) {
                SkeletonFileImporter.runUnpack((UnpackCommand)command);
            } else if (command instanceof ExtendedCliCommand ext) {
                HeadlessCommandRunner.runExtendedCommand(ext);
            }
        }
    }

    static void runExtendedCommand(ExtendedCliCommand cmd) {
        try {
            switch (cmd.kind) {
                case IMPORT_PSD -> {
                    java.nio.file.Path src = java.nio.file.Path.of(cmd.inputPath);
                    com.ownProject.rigflow.editor.importer.layered.LayeredDocument doc =
                            com.ownProject.rigflow.editor.ui.StudioFileActions.readLayeredDocument(src);
                    com.ownProject.rigflow.editor.project.Project proj = ensureHeadlessProject();
                    com.ownProject.rigflow.editor.model.SkeletonModel sk = ensureHeadlessSkeleton(proj);
                    java.nio.file.Path outDir = (cmd.targetPath != null && !cmd.targetPath.isBlank())
                            ? java.nio.file.Path.of(cmd.targetPath)
                            : src.toAbsolutePath().getParent().resolve(src.getFileName().toString() + "_layers");
                    var rep = com.ownProject.rigflow.editor.importer.layered.LayeredSkeletonBuilder.importToProject(doc, outDir, sk, true);
                    EditorGlobals.logInfo("Imported PSD/KRA: layers=" + rep.layersImported() + " pngs=" + rep.pngsWritten());
                }
                case IMPORT_SVG -> {
                    com.ownProject.rigflow.editor.project.Project proj = ensureHeadlessProject();
                    com.ownProject.rigflow.editor.model.SkeletonModel sk = ensureHeadlessSkeleton(proj);
                    int n = com.ownProject.rigflow.editor.ui.StudioFileActions.importSvgIntoSkeleton(
                            java.nio.file.Path.of(cmd.inputPath), sk, 6);
                    EditorGlobals.logInfo("Imported SVG shapes: " + n);
                }
                case EXPORT_GLTF -> {
                    loadInputIfProvided(cmd.inputPath);
                    com.ownProject.rigflow.editor.model.SkeletonModel sk = ensureHeadlessSkeleton(ensureHeadlessProject());
                    java.nio.file.Path out = java.nio.file.Path.of(cmd.targetPath);
                    if (out.getParent() != null) java.nio.file.Files.createDirectories(out.getParent());
                    if (out.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".gltf")) {
                        java.nio.file.Files.writeString(out,
                                com.ownProject.rigflow.editor.export.gltf.Gltf2DExporter.exportGltfJson(
                                        sk, com.ownProject.rigflow.editor.export.gltf.Gltf2DExporter.ExportOptions.defaults()),
                                java.nio.charset.StandardCharsets.UTF_8);
                    } else {
                        java.nio.file.Files.write(out,
                                com.ownProject.rigflow.editor.export.gltf.Gltf2DExporter.exportGlb(
                                        sk, com.ownProject.rigflow.editor.export.gltf.Gltf2DExporter.ExportOptions.defaults()));
                    }
                    EditorGlobals.logInfo("Exported glTF: " + out);
                }
                case EXPORT_INOCHI -> {
                    loadInputIfProvided(cmd.inputPath);
                    com.ownProject.rigflow.editor.model.SkeletonModel sk = ensureHeadlessSkeleton(ensureHeadlessProject());
                    java.nio.file.Path out = java.nio.file.Path.of(cmd.targetPath);
                    if (out.getParent() != null) java.nio.file.Files.createDirectories(out.getParent());
                    if (out.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".inx")) {
                        java.nio.file.Files.writeString(out,
                                com.ownProject.rigflow.editor.export.inochi2d.Inochi2DExporter.exportInxJson(sk, "RigFlow"),
                                java.nio.charset.StandardCharsets.UTF_8);
                    } else {
                        java.nio.file.Files.write(out,
                                com.ownProject.rigflow.editor.export.inochi2d.Inochi2DExporter.exportInp(
                                        sk, "RigFlow", java.util.List.of()));
                    }
                    EditorGlobals.logInfo("Exported Inochi2D: " + out);
                }
                case SAVE_BUNDLE -> {
                    loadInputIfProvided(cmd.inputPath);
                    var sum = com.ownProject.rigflow.editor.project.io.SplitProjectBundleIO.saveBundle(
                            ensureHeadlessProject(), java.nio.file.Path.of(cmd.targetPath), false);
                    EditorGlobals.logInfo("Saved bundle: " + sum.bundleDir() + " (" + sum.fileCount() + " files)");
                }
                case LOAD_BUNDLE -> {
                    var loaded = com.ownProject.rigflow.editor.project.io.SplitProjectBundleIO.loadBundle(
                            java.nio.file.Path.of(cmd.inputPath), true);
                    if (EditorGlobals.editor != null) {
                        EditorGlobals.editor.project = loaded.project();
                    }
                    EditorGlobals.logInfo("Loaded bundle skeletons: " + loaded.project().skeletons.size);
                }
                case MCP_STDIO, MCP_HTTP, RUN_TOOL, RUN_WORKFLOW, EXPORT_TOOL_SCHEMAS -> invokeAgentCliHook(cmd);
            }
        } catch (CliBatchSupport.CliError e) {
            throw e;
        } catch (Throwable e) {
            throw new CliBatchSupport.CliError("Extended CLI command failed (" + cmd.kind + "): " + e.getMessage(), e);
        }
    }

    private static void invokeAgentCliHook(ExtendedCliCommand cmd) throws Exception {
        Class<?> cls = Class.forName("com.ownProject.rigflow.editor.agent.AgentCliDispatcher");
        cls.getMethod("dispatch", ExtendedCliCommand.class).invoke(null, cmd);
    }

    private static void loadInputIfProvided(String inputPath) throws Exception {
        if (inputPath != null && !inputPath.isBlank()) {
            FileHandle fh = new FileHandle(inputPath);
            if (fh.isDirectory()) {
                EditorGlobals.editor.project = com.ownProject.rigflow.editor.project.io.SplitProjectBundleIO
                        .loadBundle(fh.file().toPath(), true).project();
            } else {
                EditorGlobals.editor.project = SkeletonFileImporter.loadProjectOrSkeleton(fh);
            }
        }
    }

    private static com.ownProject.rigflow.editor.project.Project ensureHeadlessProject() {
        if (EditorGlobals.editor.project == null) {
            EditorGlobals.editor.project = new com.ownProject.rigflow.editor.project.Project();
        }
        return EditorGlobals.editor.project;
    }

    private static com.ownProject.rigflow.editor.model.SkeletonModel ensureHeadlessSkeleton(
            com.ownProject.rigflow.editor.project.Project proj) {
        if (proj.skeletons.isEmpty()) {
            com.ownProject.rigflow.editor.model.SkeletonModel sk = new com.ownProject.rigflow.editor.model.SkeletonModel();
            sk.project = proj;
            sk.name = "skeleton";
            com.ownProject.rigflow.editor.model.BoneModel root = new com.ownProject.rigflow.editor.model.BoneModel();
            root.skeleton = sk;
            root.name = "root";
            sk.bones.add(root);
            proj.skeletons.add(sk);
        }
        return proj.skeletons.first();
    }

    private static void runExportCommand(ExportCommand exportCmd) {
        for (FileHandle file : CliBatchSupport.resolveExportInputs(new FileHandle(exportCmd.exportSettings.project))) {
            HeadlessCommandRunner.exportSingleFile(exportCmd, file);
        }
    }

    private static void exportSingleFile(ExportCommand exportCmd, FileHandle fileHandle) {
        ExportSettings settings = exportCmd.exportSettings;
        if (EditorGlobals.editor.project != null) {
            EditorGlobals.editor.project.updateSkeletons();
        }
        try {
            EditorGlobals.editor.project = SkeletonFileImporter.loadProjectOrSkeleton(fileHandle);
        } catch (Throwable e) {
            throw new CliBatchSupport.CliError("Error loading input for export: " + fileHandle.path(), e);
        }
        try {
            if (exportCmd.isClean) {
                int cleaned = SkeletonFileImporter.cleanUpProject(EditorGlobals.editor.project);
                EditorGlobals.logInfo("Animation clean up (" + cleaned + "): " + fileHandle.name().replaceAll("\\.rigflow$", ""));
            }
            EditorGlobals.logInfo(settings + " export: " + fileHandle.name().replaceAll("\\.rigflow$", ""));
            PerformanceProfiler.reportWarnings = true;
            StringBuilder warnings = new StringBuilder(256);
            if (settings instanceof ExportJson) {
                new JsonExportOperation((ExportJson)settings).runExport(warnings);
            } else if (settings instanceof ExportBinary) {
                new BinaryExportOperation((ExportBinary)settings).runExport(warnings);
            } else {
                throw new CliBatchSupport.CliError("Invalid export for headless: " + settings.getClass());
            }
            String summary = warnings.toString().trim();
            if (summary.length() > 0) {
                EditorGlobals.logInfo(summary);
            }
        } finally {
            if (EditorGlobals.editor.project != null) {
                EditorGlobals.editor.project.updateSkeletons();
                EditorGlobals.editor.project = null;
            }
        }
    }

    private static void runCleanCommand(CleanCommand cleanCmd) {
        if (EditorGlobals.editor.project != null) {
            EditorGlobals.editor.project.updateSkeletons();
        }
        for (FileHandle file : CliBatchSupport.resolveCleanInputs(new FileHandle(cleanCmd.inputPath))) {
            CliBatchSupport.cleanSingleProject(file, false, false);
        }
    }
}
