package com.ownProject.rigflow.editor.images;

import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.packer.EditorTexturePacker;
import com.ownProject.rigflow.editor.packer.ProgressTracker;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import com.ownProject.rigflow.editor.packer.TexturePacker;
import com.ownProject.rigflow.editor.utils.UnstableOrderedMap;
import java.io.File;

public final class SkeletonImageFileProcessor extends ImageFileProcessor {
    private UnstableOrderedMap<String, FloatArray> polygonsByName;
    private SkeletonModel skeletonModel;

    public SkeletonImageFileProcessor(RigflowPackerSettings settings, String packFileName, ProgressTracker progressTracker, UnstableOrderedMap<String, FloatArray> polygonsByName, SkeletonModel skeletonModel) {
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
    protected void deleteOutput(File file) throws Exception {
    }

    @Override
    protected RigflowPackerSettings newSettings(RigflowPackerSettings settings) {
        return new RigflowPackerSettings(settings);
    }
}

