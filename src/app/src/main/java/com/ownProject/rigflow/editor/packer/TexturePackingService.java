package com.ownProject.rigflow.editor.packer;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ui.MessageDetailsDialog;
import com.ownProject.rigflow.editor.files.FileProcessorEntry;
import com.ownProject.rigflow.editor.files.MultiOutputStream;
import com.ownProject.rigflow.editor.geometry.PolygonClipper;
import com.ownProject.rigflow.editor.images.ImageFileProcessor;
import com.ownProject.rigflow.editor.images.SkeletonImageFileProcessor;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.RenamableItem;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.packer.ui.ShowPackingDebugLogTask;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;
import com.ownProject.rigflow.editor.utils.UnstableOrderedMap;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.util.regex.Pattern;

public final class TexturePackingService {
    private static void runPackingJob(RigflowPackerSettings settings, String packName, PackingJob job) {
        if (!EditorGlobals.editor.headlessFlag) {
            EditorGlobals.assertBackgroundThread();
        }
        // The packer's output is copied into the log; the previous streams are restored afterwards.
        PrintStream prevOut = System.out;
        PrintStream prevErr = System.err;
        ByteArrayOutputStream logBuffer = new ByteArrayOutputStream();
        // The bytes go to prevOut/prevErr as they are, so they are encoded the way prevOut expects (UTF-8 under the
        // launcher); the buffer holds one charset for both streams and is decoded with it.
        Charset logCharset = prevOut.charset();
        if (!EditorGlobals.editor.headlessFlag) {
            System.setOut(new PrintStream(new MultiOutputStream(prevOut, logBuffer), true, logCharset));
            System.setErr(new PrintStream(new MultiOutputStream(prevErr, logBuffer), true, logCharset));
        }
        Throwable error = null;
        boolean completed = false;
        try {
            completed = job.pack();
        }
        catch (Throwable e) {
            error = e;
            if (EditorGlobals.editor.headlessFlag) {
                EditorGlobals.fatalError("Error packing images:", error);
            }
        }
        finally {
            System.setOut(prevOut);
            System.setErr(prevErr);
        }
        if (error != null) {
            EditorGlobals.logWarning("Error packing images:", error);
            if (completed) {
                return;
            }
            OutputStreamWriter logWriter = new OutputStreamWriter(logBuffer, logCharset);
            try {
                while (error != null && error.getCause() != error) {
                    if (error.getMessage() == null) {
                        logWriter.write(EditorGlobals.localize("Error:") + " " + error.getClass().getSimpleName() + "\n");
                    } else {
                        logWriter.write(EditorGlobals.localize("Error:") + " " + error.getMessage() + "\n");
                    }
                    error = error.getCause();
                }
                logWriter.close();
            }
            catch (IOException e) {
                EditorGlobals.logWarning("Error writing log:", e);
            }
            Gdx.app.postRunnable(new Runnable() {
                @Override
                public void run() {
                    new MessageDetailsDialog(EditorGlobals.localize("Error packing images"), EditorGlobals.localize("An error occurred while packing the images") + (packName.equals("pack") ? "." : ": " + packName), logBuffer.toString(logCharset).trim(), true, true).show(EditorGlobals.stage);
                }
            });
        } else if (settings.debug) {
            Gdx.app.postRunnable(new ShowPackingDebugLogTask(logBuffer, logCharset));
        }
    }

    public static void packFolder(EditorDialog dialog, RigflowPackerSettings settings, String inputDir, String outputDir, UnstableOrderedMap<String, FloatArray> meshPolygons, String packName, ProgressTracker progress) {
        if (!EditorGlobals.editor.headlessFlag) {
            EditorGlobals.assertBackgroundThread();
        }
        TexturePackingService.runPackingJob(settings, packName, new FolderPackingJob(packName, settings, outputDir, progress, dialog, meshPolygons, inputDir));
    }

    public static void packProject(Project project, RigflowPackerSettings settings, boolean packAttachmentsOnly, boolean singleAtlas, FileHandle outputDir, ProgressTracker progress) {
        if (!EditorGlobals.editor.headlessFlag) {
            EditorGlobals.assertBackgroundThread();
        }
        if (outputDir.path().equals("")) {
            outputDir = new FileHandle(".");
        }
        TexturePackingService.runPackingJob(settings, "pack", new ProjectPackingJob(project, outputDir, singleAtlas, settings, progress, packAttachmentsOnly));
    }

    static void packAttachmentsPerSkeleton(RigflowPackerSettings settings, FileHandle outputDir, Array<SkeletonModel> skeletons, ProgressTracker progress) {
        int skeletonCount = skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeleton = skeletons.get(j);
            progress.start(1.0f / skeletonCount);
            progress.setMessage(skeleton.name);
            FileHandle imagesDir = skeleton.imagesNode.getFile();
            Array<File> imageFiles = TexturePackingService.collectAttachmentImages(skeleton, imagesDir);
            if (imageFiles.notEmpty()) {
                UnstableOrderedMap<String, FloatArray> meshPolygons = TexturePackingService.collectMeshPolygons(Array.with(skeleton));
                EditorTexturePacker editorTexturePacker = new EditorTexturePacker(imagesDir.file(), settings, meshPolygons);
                editorTexturePacker.skeletonModel = skeleton;
                UnstableOrderedSet seenFiles = new UnstableOrderedSet();
                for (File file : imageFiles) {
                    if (seenFiles.contains(file)) continue;
                    seenFiles.add(file);
                    editorTexturePacker.addImage(file);
                }
                editorTexturePacker.progressTracker = progress;
                editorTexturePacker.pack(outputDir.file(), EditorGlobals.sanitizeFileName(skeleton.name));
            }
            if (progress.isCancelled()) {
                return;
            }
            progress.end();
        }
    }

    static void packAttachmentsCombined(RigflowPackerSettings settings, FileHandle outputDir, String packName, Array<SkeletonModel> skeletons, ProgressTracker progress) {
        UnstableOrderedMap<String, FloatArray> meshPolygons = TexturePackingService.collectMeshPolygons(skeletons);
        EditorTexturePacker packer = new EditorTexturePacker(null, settings, meshPolygons);
        int skeletonCount = skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeleton = skeletons.get(j);
            progress.start(1.0f / skeletonCount);
            progress.setMessage(skeleton.name);
            FileHandle imagesDir = skeleton.imagesNode.getFile();
            Array<File> imageFiles = TexturePackingService.collectAttachmentImages(skeleton, imagesDir);
            packer.setRootDir(imagesDir.file());
            packer.skeletonModel = skeleton;
            UnstableOrderedSet seenFiles = new UnstableOrderedSet();
            for (File file : imageFiles) {
                if (seenFiles.contains(file)) continue;
                seenFiles.add(file);
                packer.addImage(file);
            }
            if (progress.isCancelled()) {
                return;
            }
            progress.end();
        }
        packer.progressTracker = progress;
        packer.pack(outputDir.file(), packName);
    }

    static void packFoldersPerSkeleton(RigflowPackerSettings settings, FileHandle outputDir, Array<SkeletonModel> skeletons, ProgressTracker progress) {
        int skeletonCount = skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            progress.start(1.0f / skeletonCount);
            SkeletonModel skeleton = skeletons.get(j);
            FileHandle imagesDir = skeleton.imagesNode.getFile();
            UnstableOrderedMap<String, FloatArray> meshPolygons = TexturePackingService.collectMeshPolygons(Array.with(skeleton));
            try {
                SkeletonImagePackingProcessor texturePackingServiceImage = new SkeletonImagePackingProcessor(settings, EditorGlobals.sanitizeFileName(skeleton.name), progress, meshPolygons, skeleton);
                texturePackingServiceImage.process(imagesDir.file(), outputDir.file());
            }
            catch (Throwable e) {
                throw new RuntimeException("Error packing images.", e);
            }
            if (progress.isCancelled()) {
                return;
            }
            progress.end();
        }
    }

    static void packFoldersCombined(RigflowPackerSettings settings, FileHandle outputDir, String packName, Array<SkeletonModel> skeletons, ProgressTracker progress) {
        UnstableOrderedMap<String, FloatArray> meshPolygons = TexturePackingService.collectMeshPolygons(skeletons);
        int skeletonCount = skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            progress.start(1.0f / skeletonCount);
            SkeletonModel skeleton = skeletons.get(j);
            FileHandle imagesDir = skeleton.imagesNode.getFile();
            try {
                SkeletonImageFileProcessor skeletonImageFileProcessor = new SkeletonImageFileProcessor(settings, packName, progress, meshPolygons, skeleton);
                skeletonImageFileProcessor.process(imagesDir.file(), outputDir.file());
            }
            catch (Throwable e) {
                throw new RuntimeException("Error packing images.", e);
            }
            if (progress.isCancelled()) {
                return;
            }
            progress.end();
        }
    }

    static void packFoldersSharedPacker(RigflowPackerSettings settings, FileHandle outputDir, String packName, Array<SkeletonModel> skeletons, ProgressTracker progress) {
        UnstableOrderedMap<String, FloatArray> meshPolygons = TexturePackingService.collectMeshPolygons(skeletons);
        EditorTexturePacker editorTexturePacker = new EditorTexturePacker(null, settings, meshPolygons);
        ImageFileProcessor processor = new ImageFileProcessor(settings, packName, progress) {
            @Override
            protected TexturePacker newTexturePacker(File file, RigflowPackerSettings settings) {
                editorTexturePacker.setRootDir(file);
                return editorTexturePacker;
            }

            @Override
            protected RigflowPackerSettings newSettings(RigflowPackerSettings settings) {
                return new RigflowPackerSettings(settings);
            }

            @Override
            protected void pack(TexturePacker texturePacker, FileProcessorEntry entry) {
            }
        };
        int skeletonCount = skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            progress.start(1.0f / skeletonCount);
            SkeletonModel skeleton = skeletons.get(j);
            FileHandle imagesDir = skeleton.imagesNode.getFile();
            editorTexturePacker.skeletonModel = skeleton;
            try {
                processor.process(imagesDir.file(), outputDir.file());
            }
            catch (Throwable e) {
                throw new RuntimeException("Error packing images.", e);
            }
            if (progress.isCancelled()) {
                return;
            }
            progress.end();
        }
        editorTexturePacker.progressTracker = progress;
        editorTexturePacker.pack(outputDir.file(), packName);
    }

    public static UnstableOrderedMap<String, FloatArray> collectMeshPolygons(Array<SkeletonModel> skeletons) {
        UnstableOrderedMap<String, FloatArray> polygonsByPath = new UnstableOrderedMap<>();
        int skeletonCount = skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeleton = skeletons.get(j);
            int attachmentCount = skeleton.attachments.size;
            for (int k = 0; k < attachmentCount; ++k) {
                AttachmentModel attachment = skeleton.attachments.get(k);
                if (!(attachment instanceof MeshAttachmentModel)) continue;
                MeshAttachmentModel mesh = (MeshAttachmentModel)attachment;
                if (mesh.isLinkedMesh()) continue;
                FloatArray polygon = new FloatArray();
                float hullLength = mesh.hullLength;
                for (int v = 0; v < hullLength; v += 2) {
                    polygon.add(mesh.regionUvs.get(v) * mesh.x);
                    polygon.add((1.0f - mesh.regionUvs.get(v + 1)) * mesh.y);
                }
                String imagePath = mesh.getResolvedImagePath();
                FloatArray existingPolygon = polygonsByPath.get(imagePath);
                if (existingPolygon != null) {
                    if (polygon.equals(existingPolygon)) continue;
                    polygon = PolygonClipper.union(polygon, existingPolygon);
                    if (polygon == null) {
                        EditorGlobals.logWarning("Unable to merge UVs: " + EditorGlobals.describeAttachment(attachment));
                    }
                }
                polygonsByPath.put(imagePath, polygon);
            }
        }
        return polygonsByPath;
    }

    private static Array<File> collectAttachmentImages(SkeletonModel skeleton, FileHandle imagesDir) {
        Array<File> files = new Array<>();
        int attachmentCount = skeleton.attachments.size;
        for (int j = 0; j < attachmentCount; ++j) {
            AttachmentModel attachment = skeleton.attachments.get(j);
            if (attachment.isSkinPlaceholder() || !attachment.isExported() || !(attachment instanceof RenamableItem)) continue;
            RenamableItem renamableItem = (RenamableItem)attachment;
            String resolvedImagePath = renamableItem.getResolvedImagePath();
            File file = imagesDir.child(resolvedImagePath + ".png").file();
            if (!file.exists()) {
                file = imagesDir.child(resolvedImagePath + ".jpg").file();
                if (!file.exists()) {
                    file = imagesDir.child(resolvedImagePath + ".jpeg").file();
                    if (!file.exists()) {
                        file = imagesDir.child(resolvedImagePath).file();
                        if (!file.exists()) continue;
                    }
                }
            }
            files.add(file);
        }
        return files;
    }

    static void deleteExistingOutputFiles(RigflowPackerSettings settings, FileHandle outputDir, String packName) {
        int scaleCount = settings.scale.length;
        for (int j = 0; j < scaleCount; ++j) {
            DeleteFileProcessor deleteProcessor = new DeleteFileProcessor();
            deleteProcessor.recursive = false;
            File scaledFile = new File(settings.getScaledAtlasName(packName, j));
            String baseName = scaledFile.getName();
            deleteProcessor.addInputRegex("(?i)" + Pattern.quote(baseName) + "\\d*\\.(png|jpg)");
            deleteProcessor.addInputRegex("(?i)" + Pattern.quote(baseName + settings.atlasExtension));
            try {
                deleteProcessor.process(outputDir.file(), null);
                String parent = scaledFile.getParent();
                if (parent == null) {
                    deleteProcessor.process(outputDir.file(), null);
                    continue;
                }
                if (!outputDir.child(parent).exists()) continue;
                deleteProcessor.process(outputDir.child(parent).file(), null);
            }
            catch (Throwable e) {
                throw new RuntimeException("Unable to delete existing files.", e);
            }
        }
    }
}

