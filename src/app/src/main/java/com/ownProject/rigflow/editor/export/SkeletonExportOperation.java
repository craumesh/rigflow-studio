package com.ownProject.rigflow.editor.export;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.PerformanceProfiler;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.packer.ProgressTracker;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import com.ownProject.rigflow.editor.packer.TexturePackingService;
import com.ownProject.rigflow.editor.utils.RecentPaths;

/**
 * Shared skeleton-export workflow (per-skeleton main-thread export loop, progress tracking,
 * optional texture packing, and recent export directory tracking) for JSON and binary exports.
 */
public abstract class SkeletonExportOperation extends ExportOperation {
    final String output;
    final String extension;
    final RigflowPackerSettings packAtlas;
    final String packSource;
    final String packTarget;
    final Array<SkeletonModel> skeletons = new Array<>();
    final Object progressLock = new Object();
    String progressText;
    int exportedCount;
    float packProgress;
    int packCurrent;
    int packTotal;
    boolean isPacking;

    protected SkeletonExportOperation(String output, String extension, RigflowPackerSettings packAtlas, String packSource, String packTarget) {
        this(output, extension, packAtlas, packSource, packTarget, EditorGlobals.editor.project.getExportSkeletons());
    }

    SkeletonExportOperation(String output, String extension, RigflowPackerSettings packAtlas, String packSource, String packTarget, Array<SkeletonModel> exportSkeletons) {
        this.output = output;
        this.extension = extension;
        this.packAtlas = packAtlas;
        this.packSource = packSource;
        this.packTarget = packTarget;
        if (exportSkeletons != null) {
            this.skeletons.addAll(exportSkeletons);
        }
    }

    protected void prepareExport() {
    }

    protected abstract void exportSkeleton(SkeletonModel skeletonModel, FileHandle outputFile, StringBuilder warnings);

    @Override
    public final void runExport(StringBuilder stringBuilder) {
        EditorGlobals.assertBackgroundThread();
        FileHandle file = new FileHandle(this.output);
        if (!EditorGlobals.editor.headlessFlag) {
            EditorGlobals.postToMainThread(() -> RecentPaths.addRecentPath(RecentPathType.exportDir, true, this.output, true));
        }
        this.prepareExport();
        while (this.exportedCount < this.skeletons.size) {
            EditorGlobals.runOnMainThreadAndWait(() -> {
                SkeletonModel skeletonModel;
                synchronized (this.progressLock) {
                    skeletonModel = this.skeletons.get(this.exportedCount++);
                    this.progressText = skeletonModel.name;
                }
                String fileName = EditorGlobals.sanitizeFileName(skeletonModel.name);
                FileHandle outputFile = file.child(fileName + this.extension);
                EditorGlobals.checkWritable(outputFile.path());
                PerformanceProfiler.appendWarnings(skeletonModel, this.packAtlas, stringBuilder);
                PerformanceProfiler.updateImageSizes(skeletonModel, stringBuilder);
                this.exportSkeleton(skeletonModel, outputFile, stringBuilder);
                EditorGlobals.editor.updateSkeleton(skeletonModel);
            });
        }
        if (this.packAtlas != null) {
            PackingProgressTracker atlasPackProgressTracker = new PackingProgressTracker(this);
            TexturePackingService.packProject(
                EditorGlobals.editor.project,
                this.packAtlas,
                "imagefolders".equals(this.packSource),
                "perskeleton".equals(this.packTarget),
                file,
                atlasPackProgressTracker);
            if (!atlasPackProgressTracker.isCancelled()) {
                Gdx.app.postRunnable(() -> EditorGlobals.ui.showToast(EditorGlobals.localize("Texture packing complete.")));
            }
        }
    }

    @Override
    public void fillProgress(ExportProgress exportProgress) {
        synchronized (this.progressLock) {
            exportProgress.text = this.progressText;
            float progress = this.skeletons.size == 0 ? 1.0f : (float)this.exportedCount / (float)this.skeletons.size;
            if (this.packAtlas != null) {
                progress = progress * 0.33f + 0.67f * this.packProgress;
            }
            exportProgress.progress = progress;
            if (this.isPacking) {
                exportProgress.current = this.packCurrent;
                exportProgress.total = this.packTotal;
            } else {
                exportProgress.current = this.exportedCount;
                exportProgress.total = this.skeletons.size;
            }
        }
    }

    static final class PackingProgressTracker extends ProgressTracker {
        private final SkeletonExportOperation operation;

        PackingProgressTracker(SkeletonExportOperation operation) {
            this.operation = operation;
        }

        @Override
        public void progress(float progress) {
            synchronized (this.operation.progressLock) {
                this.operation.isPacking = true;
                this.operation.progressText = EditorGlobals.localize("Packing: ") + this.getMessage();
                this.operation.packCurrent = this.count;
                this.operation.packTotal = this.total;
                this.operation.packProgress = progress;
            }
        }

        @Override
        public boolean isCancelled() {
            return this.operation.isCancelled();
        }
    }
}
