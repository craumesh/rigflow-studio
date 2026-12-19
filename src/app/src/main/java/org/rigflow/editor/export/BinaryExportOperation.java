package org.rigflow.editor.export;

import com.badlogic.gdx.files.FileHandle;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.SkeletonModel;

public final class BinaryExportOperation extends SkeletonExportOperation {
    public ExportBinary exportBinary;

    public BinaryExportOperation(ExportBinary settings) {
        super(settings.output, settings.extension, settings.packAtlas, settings.packSource, settings.packTarget);
        this.exportBinary = settings;
    }

    @Override
    protected void exportSkeleton(SkeletonModel skeletonModel, FileHandle outputFile, StringBuilder warnings) {
        EditorGlobals.editor.binaryExporter.exportTo(
            skeletonModel,
            outputFile,
            this.exportBinary.nonessential,
            this.exportBinary.cleanUp,
            warnings);
    }
}
