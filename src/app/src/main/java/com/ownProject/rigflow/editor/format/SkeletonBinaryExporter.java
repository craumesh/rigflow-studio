package com.ownProject.rigflow.editor.format;

import com.badlogic.gdx.files.FileHandle;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import java.io.IOException;

/**
 * Binary skeleton exporter facade delegating to the RigFlow Binary (.rfb) v2.0 chunked exporter.
 */
public final class SkeletonBinaryExporter {
    public static final SkeletonBinaryExporter INSTANCE = new SkeletonBinaryExporter();

    public String computeHash(SkeletonModel skeletonModel, boolean nonessential, boolean cleanUp) throws IOException {
        return RfbExporter.INSTANCE.computeHash(skeletonModel, nonessential, cleanUp);
    }

    public void exportTo(SkeletonModel skeletonModel, FileHandle fileHandle, boolean nonessential, boolean cleanUp, StringBuilder warnings) {
        RfbExporter.INSTANCE.exportTo(skeletonModel, fileHandle, nonessential, cleanUp, warnings);
    }
}
