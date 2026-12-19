package com.ownProject.rigflow.editor.packer;

import com.ownProject.rigflow.editor.images.ImageFileProcessor;
import java.io.File;

final class PackingImageFileProcessor extends ImageFileProcessor {
    private FolderPackingJob packingJob;

    PackingImageFileProcessor(FolderPackingJob packingJob, RigflowPackerSettings settings, String packName, ProgressTracker tracker) {
        super(settings, packName, tracker);
        this.packingJob = packingJob;
    }

    @Override
    protected TexturePacker newTexturePacker(File file, RigflowPackerSettings settings) {
        TexturePacker texturePacker = new EditorTexturePacker(file, settings, this.packingJob.polygonsByName);
        ProgressTracker tracker = this.getProgressTracker();
        texturePacker.progressTracker = tracker;
        return texturePacker;
    }

    @Override
    protected RigflowPackerSettings newSettings(RigflowPackerSettings settings) {
        return new RigflowPackerSettings(settings);
    }
}

