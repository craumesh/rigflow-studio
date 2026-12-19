package org.rigflow.editor.images;

import com.badlogic.gdx.utils.FloatArray;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.packer.EditorTexturePacker;
import org.rigflow.editor.packer.ProgressTracker;
import org.rigflow.editor.packer.RigflowPackerSettings;
import org.rigflow.editor.packer.TexturePacker;
import org.rigflow.editor.utils.UnstableOrderedMap;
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

