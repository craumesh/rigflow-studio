package com.ownProject.rigflow.editor.packer;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.utils.UnstableOrderedMap;
import java.io.File;

final class FolderPackingJob implements PackingJob {
    private String packName;
    private RigflowPackerSettings settings;
    private String outputDir;
    private ProgressTracker progressTracker;
    private EditorDialog editorDialog;
    final UnstableOrderedMap<String, FloatArray> polygonsByName;
    private String inputDir;

    FolderPackingJob(String name, RigflowPackerSettings packerSettings, String outputPath, ProgressTracker tracker, EditorDialog dialog, UnstableOrderedMap<String, FloatArray> polygons, String inputPath) {
        this.packName = name;
        this.settings = packerSettings;
        this.outputDir = outputPath;
        this.progressTracker = tracker;
        this.editorDialog = dialog;
        this.polygonsByName = polygons;
        this.inputDir = inputPath;
    }

    @Override
    public boolean pack() {
        String atlasFile = this.packName;
        if (atlasFile.endsWith(this.settings.atlasExtension)) {
            atlasFile = atlasFile.substring(0, atlasFile.length() - this.settings.atlasExtension.length());
        }
        FileHandle fileHandle = new FileHandle(this.outputDir + "/" + atlasFile + this.settings.atlasExtension);
        try {
            EditorGlobals.checkWritable(fileHandle.path());
        }
        catch (Throwable e) {
            if (this.progressTracker != null) {
                this.progressTracker.progress(1.0f);
            }
            if (EditorGlobals.editor.headlessFlag) {
                EditorGlobals.fatalError("Unable to write to output path: " + fileHandle.file().getAbsolutePath());
            }
            EditorDialog dialog = this.editorDialog;
            Gdx.app.postRunnable(new Runnable() {
                @Override
                public void run() {
                    EditorGlobals.ui.showCenteredInfoDialog(
                        EditorGlobals.localize("Unable to write file"),
                        EditorGlobals.localize("Sorry, Rigflow cannot write to the chosen location.\nPlease choose a different location and try again."),
                        dialog);
                }
            });
            return true;
        }
        try {
            PackingImageFileProcessor processor = new PackingImageFileProcessor(this, this.settings, this.packName, this.progressTracker);
            processor.process(new File(this.inputDir), new File(this.outputDir));
        }
        catch (Throwable e) {
            if (this.progressTracker != null) {
                this.progressTracker.progress(1.0f);
            }
            throw new RuntimeException("Error packing images: " + new File(this.inputDir).getAbsolutePath(), e);
        }
        return this.progressTracker != null && this.progressTracker.isCancelled();
    }
}

