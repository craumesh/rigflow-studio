package com.ownProject.rigflow.editor.packer;

import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.images.ImageFileProcessor;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.utils.UnstableOrderedMap;
import java.io.File;

final class SkeletonImagePackingProcessor extends ImageFileProcessor {
    private UnstableOrderedMap<String, FloatArray> polygonsByName;
    private SkeletonModel skeletonModel;

    SkeletonImagePackingProcessor(RigflowPackerSettings settings, String packFileName, ProgressTracker progressTracker, UnstableOrderedMap<String, FloatArray> polygonsByName, SkeletonModel skeletonModel) {
        super(settings, packFileName, progressTracker);
        this.polygonsByName = polygonsByName;
        this.skeletonModel = skeletonModel;
    }

    @Override
    protected TexturePacker newTexturePacker(File inputDir, RigflowPackerSettings settings) {
        EditorTexturePacker texturePacker = new EditorTexturePacker(inputDir, settings, this.polygonsByName);
        texturePacker.skeletonModel = this.skeletonModel;
        ProgressTracker progressTracker = this.getProgressTracker();
        texturePacker.progressTracker = progressTracker;
        return texturePacker;
    }

    @Override
    protected RigflowPackerSettings newSettings(RigflowPackerSettings settings) {
        return new RigflowPackerSettings(settings);
    }
}

