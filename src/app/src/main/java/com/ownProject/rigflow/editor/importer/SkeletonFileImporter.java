package com.ownProject.rigflow.editor.importer;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.TextureAtlasData;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ObjectMap.Values;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.PerformanceProfiler;
import com.ownProject.rigflow.editor.app.cli.CliBatchSupport;
import com.ownProject.rigflow.editor.app.cli.ImportCommand;
import com.ownProject.rigflow.editor.app.cli.PackCommand;
import com.ownProject.rigflow.editor.app.cli.ProjectInfoCommand;
import com.ownProject.rigflow.editor.app.cli.UnpackCommand;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.format.RfbFormat;
import com.ownProject.rigflow.editor.format.SkeletonJsonExporter;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.NamedItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import com.ownProject.rigflow.editor.packer.TextureAtlasUnpacker;
import com.ownProject.rigflow.editor.packer.TexturePackingService;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.tool.RedundantKeyCleaner;
import com.ownProject.rigflow.editor.tree.AssetFolderTreeNode;
import com.ownProject.rigflow.editor.utils.UnstableOrderedMap;

public final class SkeletonFileImporter {
    public static Project loadProjectOrSkeleton(FileHandle fileHandle) {
        String project = fileHandle.path();
        if (project.endsWith(".json") || project.endsWith(RfbFormat.EXTENSION) || project.endsWith(".skel")) {
            Project loadedProject = new Project();
            StringBuilder stringBuilder = new StringBuilder();
            PerformanceProfiler.reportWarnings = false;
            try {
                EditorGlobals.editor.skeletonImporter.importSkeleton(loadedProject, fileHandle, fileHandle.nameWithoutExtension(), 1.0f, stringBuilder);
                if (stringBuilder.length() > 0) {
                    EditorGlobals.logInfo(stringBuilder.toString().trim());
                }
                return loadedProject;
            }
            catch (Throwable e) {
                throw new RuntimeException("Error loading skeleton file: " + fileHandle.path(), e);
            }
        }
        try {
            ProjectIO projectIO = new ProjectIO();
            Project loadedProject = projectIO.loadProject(fileHandle);
            projectIO.logWarnings();
            return loadedProject;
        }
        catch (Throwable e) {
            throw new RuntimeException("Error loading project: " + fileHandle.path(), e);
        }
    }

    public static void runImport(ImportCommand command) {
        try {
            SkeletonFileImporter.runImportThrowing(command);
        } catch (CliBatchSupport.CliError e) {
            EditorGlobals.fatalError(e.getMessage(), e.getCause());
        }
    }

    public static void runImportThrowing(ImportCommand command) {
        for (FileHandle child : CliBatchSupport.resolveImportInputs(new FileHandle(command.inputPath))) {
            SkeletonFileImporter.importFile(command, child.path());
        }
    }

    private static void importFile(ImportCommand command, String inputPath) {
        FileHandle inputFile = new FileHandle(inputPath);
        FileHandle outputFile = new FileHandle(command.outputPath);
        EditorGlobals.logInfo("Project import: " + inputFile.name().replaceAll("\\.rigflow$", "") + " into " + outputFile.name().replaceAll("\\.rigflow$", ""));
        Project outputProject;
        if (outputFile.exists()) {
            try {
                outputProject = SkeletonFileImporter.loadProjectOrSkeleton(outputFile);
            }
            catch (Throwable e) {
                throw new CliBatchSupport.CliError("Unable to read output project.", e);
            }
        } else {
            outputProject = Project.createDefault();
            outputProject.skeletons.clear();
        }
        if (inputPath.endsWith(".json") || inputPath.endsWith(RfbFormat.EXTENSION) || inputPath.endsWith(".skel")) {
            String source = command.skeletonName;
            if (source == null || source.length() == 0) {
                source = inputFile.nameWithoutExtension();
            }
            String imported = EditorGlobals.uniqueName(source, outputProject.skeletons, null);
            if (!imported.equals(source)) {
                EditorGlobals.logInfo("Skeleton renamed: " + source + " -> " + imported);
            }
            StringBuilder stringBuilder = new StringBuilder();
            try {
                EditorGlobals.editor.skeletonImporter.importSkeleton(outputProject, inputFile, imported, command.scale, stringBuilder);
            }
            catch (Throwable e) {
                throw new CliBatchSupport.CliError("Unable to import skeleton.", e);
            }
            if (stringBuilder.length() > 0) {
                EditorGlobals.logInfo(stringBuilder.toString().trim());
            }
        } else {
            Project project;
            try {
                project = SkeletonFileImporter.loadProjectOrSkeleton(inputFile);
            }
            catch (Throwable e) {
                throw new CliBatchSupport.CliError("Unable to read input project.", e);
            }
            if (project.skeletons.size == 1) {
                SkeletonModel skeletonModel = new SkeletonModel(project.skeletons.first(), outputProject);
                String skeletonName = command.skeletonName;
                if (skeletonName == null || skeletonName.length() == 0) {
                    skeletonName = skeletonModel.name;
                }
                skeletonModel.name = EditorGlobals.uniqueName(skeletonName, outputProject.skeletons, null);
                if (!skeletonModel.name.equals(skeletonName)) {
                    EditorGlobals.logInfo("Skeleton renamed: " + skeletonName + " -> " + skeletonModel.name);
                }
                outputProject.skeletons.add(skeletonModel);
            } else {
                for (SkeletonModel sourceSkeleton : project.skeletons) {
                    SkeletonModel skeletonModel = new SkeletonModel(sourceSkeleton, outputProject);
                    String originalName = skeletonModel.name;
                    String uniqueName = EditorGlobals.uniqueName(originalName, outputProject.skeletons, null);
                    if (!originalName.equals(uniqueName)) {
                        EditorGlobals.logInfo("Skeleton renamed: " + originalName + " -> " + uniqueName);
                    }
                    skeletonModel.name = uniqueName;
                    outputProject.skeletons.add(skeletonModel);
                }
            }
        }
        try {
            if (!new ProjectIO().saveProject(outputProject, outputFile, true)) {
                throw new CliBatchSupport.CliError("Error saving project: " + outputFile.file().getAbsolutePath());
            }
        }
        catch (CliBatchSupport.CliError e) {
            throw e;
        }
        catch (Throwable e) {
            throw new CliBatchSupport.CliError("Error saving project: " + outputFile.path(), e);
        }
    }

    public static int cleanUpProject(Project project) {
        int removedCount = 0;
        int skeletonCount = project.skeletons.size;
        for (int skeletonIndex = 0; skeletonIndex < skeletonCount; ++skeletonIndex) {
            SkeletonModel skeletonModel = project.skeletons.get(skeletonIndex);
            int animationCount = skeletonModel.animations.size;
            for (int j = 0; j < animationCount; ++j) {
                RedundantKeyCleaner snapshot = new RedundantKeyCleaner(false);
                snapshot.cleanUp(skeletonModel.animations.get(j));
                removedCount += snapshot.removedCount;
            }
        }
        if (EditorGlobals.commandLine != null && EditorGlobals.commandLine.extraClean) {
            skeletonCount = project.skeletons.size;
            for (int skeletonIndex = 0; skeletonIndex < skeletonCount; ++skeletonIndex) {
                SkeletonModel skeletonModel = project.skeletons.get(skeletonIndex);
                skeletonModel.expanded = true;
                for (BoneModel bone : skeletonModel.bones) {
                    bone.expanded = false;
                }
                for (SlotModel slotModel : skeletonModel.slots) {
                    slotModel.visible = true;
                    slotModel.expanded = false;
                }
                for (AttachmentModel attachment : skeletonModel.attachments) {
                    if (!(attachment instanceof SkinPlaceholderModel)) continue;
                    ((SkinPlaceholderModel)attachment).expanded = false;
                }
                for (AnimationModel animation : skeletonModel.animations) {
                    for (TimelineGroupModel timelineGroup : animation.timelineGroups) {
                        timelineGroup.expanded = true;
                    }
                }
                for (SkinModel skinModel : skeletonModel.skins) {
                    skinModel.expanded = false;
                }
                skeletonModel.slotsNode.expanded = false;
                skeletonModel.attachmentsNode.expanded = false;
                skeletonModel.constraintsNode.expanded = false;
                skeletonModel.drawOrderNode.expanded = false;
                skeletonModel.skinsNode.expanded = false;
                skeletonModel.animationsNode.expanded = false;
                skeletonModel.eventsNode.expanded = false;
                skeletonModel.animationsRoot.collapseAll();
                skeletonModel.skinsRoot.collapseAll();
                skeletonModel.eventsRoot.collapseAll();
                if (skeletonModel.getSelectedAnimation(false) == null) {
                    throw new RuntimeException("Skeleton has no animation active: " + skeletonModel.name);
                }
                if (skeletonModel.pinnedSkins.notEmpty()) {
                    throw new RuntimeException("Skeleton has applied skins: " + skeletonModel.name + ", " + skeletonModel.pinnedSkins);
                }
                if (EditorGlobals.isAbsolutePath(skeletonModel.imagesPath)) {
                    throw new RuntimeException("Skeleton has absolute images path: " + skeletonModel.name + ", " + skeletonModel.imagesPath);
                }
                if (AssetFolderTreeNode.resolveFolder(skeletonModel, skeletonModel.imagesPath) == null) {
                    throw new RuntimeException("Skeleton images path doesn't exist: " + skeletonModel.name + ", " + skeletonModel.imagesPath);
                }
                if (EditorGlobals.isAbsolutePath(skeletonModel.audioPath)) {
                    throw new RuntimeException("Skeleton has absolute audio path: " + skeletonModel.name + ", " + skeletonModel.audioPath);
                }
                if (AssetFolderTreeNode.resolveFolder(skeletonModel, skeletonModel.audioPath) == null) {
                    throw new RuntimeException("Skeleton audio path doesn't exist: " + skeletonModel.name + ", " + skeletonModel.audioPath);
                }
                skeletonModel.updateWorldTransform();
            }
            float[] bounds = EditorGlobals.editor.computeSelectionBounds(project.skeletons, false, true, true, true, true, true);
            project.viewportCameraPosition.set(bounds[0] + bounds[2] / 2.0f - 4.0f, bounds[1] + bounds[3] / 2.0f - 11.0f, 0.0f);
            project.viewportCameraZoom = 1.42f;
            project.recentDirsByType.clear(16);
            project.recentFilesByType.clear(16);
            ObjectMap.Values<ExportSettings> values = project.savedExportSettings.values();
            while (values.hasNext()) {
                ExportSettings exportSettings = values.next();
                exportSettings.project = "";
                exportSettings.output = "";
            }
        }
        return removedCount;
    }

    public static void runPack(PackCommand command) {
        EditorGlobals.logInfo("Pack: " + command.packName);
        RigflowPackerSettings rigflowPackerSettings = new RigflowPackerSettings();
        if (command.settingsPath != null) {
            FileHandle packData = new FileHandle(command.settingsPath);
            try {
                EditorGlobals.createPrefsJson().readFields(rigflowPackerSettings, new JsonReader().parse(packData));
                rigflowPackerSettings.normalizeLoaded();
            }
            catch (Throwable e) {
                EditorGlobals.fatalError("Error reading pack settings:\n" + packData.path(), e);
            }
        }
        UnstableOrderedMap<String, FloatArray> meshPolygons = new UnstableOrderedMap<>();
        for (String projectPath : command.projectPaths) {
            FileHandle fileHandle = new FileHandle(projectPath);
            if (!fileHandle.exists()) {
                EditorGlobals.fatalError("Input file for texture packing project does not exist: " + fileHandle.file().getAbsolutePath());
            }
            Project project;
            try {
                project = SkeletonFileImporter.loadProjectOrSkeleton(fileHandle);
            }
            catch (Throwable e) {
                EditorGlobals.fatalError("Unable to texture packing project: " + fileHandle.file().getAbsolutePath(), e);
                return;
            }
            EditorGlobals.logInfo("Project: " + fileHandle.name());
            ((ObjectMap<String, FloatArray>)meshPolygons).putAll(TexturePackingService.collectMeshPolygons(project.skeletons));
            rigflowPackerSettings.currentProject = true;
        }
        String packName = rigflowPackerSettings.name != null ? rigflowPackerSettings.name : command.packName;
        TexturePackingService.packFolder(null, rigflowPackerSettings, command.inputPath, command.outputPath, meshPolygons, packName, null);
    }

    public static void runUnpack(UnpackCommand command) {
        FileHandle atlas = new FileHandle(command.atlasPath);
        EditorGlobals.logInfo("Unpack: " + atlas.nameWithoutExtension());
        TextureAtlasUnpacker textureAtlasUnpacker = new TextureAtlasUnpacker();
        TextureAtlas.TextureAtlasData textureAtlasData = new TextureAtlasData(atlas, new FileHandle(command.inputPath), false);
        textureAtlasUnpacker.splitAtlas(textureAtlasData, command.outputPath);
    }

    public static void printProjectInfo(ProjectInfoCommand command) {
        FileHandle inputFile = new FileHandle(command.inputPath);
        if (!inputFile.exists()) {
            EditorGlobals.fatalError("Input file for project info does not exist: " + inputFile.file().getAbsolutePath());
        }
        Project project;
        try {
            project = SkeletonFileImporter.loadProjectOrSkeleton(inputFile);
        }
        catch (Throwable e) {
            EditorGlobals.fatalError("Unable to read project info.", e);
            return;
        }
        EditorGlobals.logInfo("Project info: " + project.filePath);
        EditorGlobals.logInfo("  Rigflow version: " + project.lastExportPath);
        EditorGlobals.logInfo("  Dopesheet FPS: " + SkeletonJsonExporter.roundNumber(project.fps, 2));
        Array.ArrayIterator skeletonIterator = project.skeletons.iterator();
        while (skeletonIterator.hasNext()) {
            SkeletonModel skeleton = (SkeletonModel)skeletonIterator.next();
            skeleton.setToSetupPose();
            EditorGlobals.logInfo("  Skeleton: " + skeleton.name);
            float[] bounds = skeleton.boundsData;
            if (skeleton.boundsData == null || bounds[2] == 0.0f || bounds[3] == 0.0f) {
                EditorGlobals.logInfo("    Size: <unknown>");
            } else {
                EditorGlobals.logInfo("    Size: " + SkeletonJsonExporter.roundNumber(bounds[2], 2) + " x " + SkeletonJsonExporter.roundNumber(bounds[3], 2));
            }
            EditorGlobals.logInfo("    Bones (" + skeleton.bones.size + "): " + SkeletonFileImporter.joinNames(skeleton.bones));
            if (skeleton.slots.notEmpty()) {
                EditorGlobals.logInfo("    Slots (" + skeleton.slots.size + "): " + SkeletonFileImporter.joinNames(skeleton.slots));
            }
            if (skeleton.skins.notEmpty()) {
                EditorGlobals.logInfo("    Skins (" + skeleton.skins.size + "): " + SkeletonFileImporter.joinNames(skeleton.skins));
            }
            if (skeleton.events.notEmpty()) {
                EditorGlobals.logInfo("    Events (" + skeleton.events.size + "): " + SkeletonFileImporter.joinNames(skeleton.events));
            }
            if (skeleton.ikConstraints.notEmpty()) {
                EditorGlobals.logInfo("    IK constraints (" + skeleton.ikConstraints.size + "): " + SkeletonFileImporter.joinNames(skeleton.ikConstraints));
            }
            if (skeleton.transformConstraints.notEmpty()) {
                EditorGlobals.logInfo("    Transform constraints (" + skeleton.transformConstraints.size + "): " + SkeletonFileImporter.joinNames(skeleton.transformConstraints));
            }
            if (skeleton.pathConstraints.notEmpty()) {
                EditorGlobals.logInfo("    Path constraints (" + skeleton.pathConstraints.size + "): " + SkeletonFileImporter.joinNames(skeleton.pathConstraints));
            }
            if (!skeleton.animations.notEmpty()) continue;
            EditorGlobals.logInfo("    Animations (" + skeleton.animations.size + "): " + SkeletonFileImporter.joinNames(skeleton.animations));
        }
    }

    private static String joinNames(Array<? extends NamedItem> items) {
        StringBuilder stringBuilder = new StringBuilder();
        int count = items.size;
        for (int j = 0; j < count; ++j) {
            if (j > 0) {
                stringBuilder.append(", ");
            }
            Object item = items.get(j);
            if (item instanceof NamedItem) {
                stringBuilder.append(((NamedItem)item).getItemName());
                continue;
            }
            stringBuilder.append(item.toString());
        }
        return stringBuilder.toString();
    }
}

