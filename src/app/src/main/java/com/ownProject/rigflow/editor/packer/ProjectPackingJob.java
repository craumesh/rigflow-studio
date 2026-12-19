package com.ownProject.rigflow.editor.packer;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.project.Project;
import java.util.concurrent.atomic.AtomicBoolean;

final class ProjectPackingJob implements PackingJob {
    private Project project;
    private FileHandle outputDir;
    private boolean packPerSkeleton;
    private RigflowPackerSettings settings;
    final ProgressTracker progressTracker;
    private boolean packImageFolders;

    ProjectPackingJob(Project project, FileHandle outputDir, boolean packPerSkeleton, RigflowPackerSettings settings, ProgressTracker progressTracker, boolean packImageFolders) {
        this.project = project;
        this.outputDir = outputDir;
        this.packPerSkeleton = packPerSkeleton;
        this.settings = settings;
        this.progressTracker = progressTracker;
        this.packImageFolders = packImageFolders;
    }

    @Override
    public boolean pack() {
        AtomicBoolean finished = new AtomicBoolean();
        try {
            Array<SkeletonModel> skeletons = EditorGlobals.editor.project.getExportSkeletons();
            for (int j = skeletons.size - 1; j >= 0; --j) {
                if (skeletons.get(j).imagesNode.getFile() != null) continue;
                skeletons.removeIndex(j);
            }
            String atlasName = null;
            if (this.project.filePath != null) {
                atlasName = new FileHandle(this.project.filePath).nameWithoutExtension();
            }
            if (skeletons.size == 1) {
                atlasName = EditorGlobals.sanitizeFileName(skeletons.first().name);
            }
            if (atlasName == null) {
                atlasName = "skeletons";
            }
            if (this.outputDir.exists()) {
                if (this.packPerSkeleton) {
                    int skeletonCount = skeletons.size;
                    for (int j = 0; j < skeletonCount; ++j) {
                        TexturePackingService.deleteExistingOutputFiles(this.settings, this.outputDir, EditorGlobals.sanitizeFileName(skeletons.get(j).name));
                    }
                } else {
                    TexturePackingService.deleteExistingOutputFiles(this.settings, this.outputDir, atlasName);
                }
            }
            PackingProgressTracker tracker = new PackingProgressTracker(this, finished);
            tracker.start(1.0f);
            if (this.packImageFolders) {
                if (this.packPerSkeleton) {
                    TexturePackingService.packFoldersPerSkeleton(this.settings, this.outputDir, skeletons, tracker);
                } else if (this.settings.combineSubdirectories) {
                    TexturePackingService.packFoldersSharedPacker(this.settings, this.outputDir, atlasName, skeletons, tracker);
                } else {
                    TexturePackingService.packFoldersCombined(this.settings, this.outputDir, atlasName, skeletons, tracker);
                }
            } else if (this.packPerSkeleton) {
                TexturePackingService.packAttachmentsPerSkeleton(this.settings, this.outputDir, skeletons, tracker);
            } else {
                TexturePackingService.packAttachmentsCombined(this.settings, this.outputDir, atlasName, skeletons, tracker);
            }
            tracker.end();
            if (this.progressTracker != null && this.progressTracker.isCancelled()) {
                return true;
            }
        }
        finally {
            if (this.progressTracker != null && !finished.get()) {
                this.progressTracker.progress(1.0f);
            }
        }
        return false;
    }

    static final class PackingProgressTracker extends ProgressTracker {
        private AtomicBoolean finished;
        private ProjectPackingJob packingJob;

        PackingProgressTracker(ProjectPackingJob job, AtomicBoolean finishedFlag) {
            this.packingJob = job;
            this.finished = finishedFlag;
            super.reset();
        }

        @Override
        public void reset() {
        }

        @Override
        public void progress(float progress) {
            if (progress >= 1.0f) {
                this.finished.set(true);
            }
            if (this.packingJob.progressTracker != null) {
                this.packingJob.progressTracker.setMessage(this.getMessage());
                this.packingJob.progressTracker.count = this.count;
                this.packingJob.progressTracker.total = this.total;
                this.packingJob.progressTracker.progress(progress);
            }
        }

        @Override
        public boolean isCancelled() {
            return this.packingJob.progressTracker != null && this.packingJob.progressTracker.isCancelled();
        }
    }
}
