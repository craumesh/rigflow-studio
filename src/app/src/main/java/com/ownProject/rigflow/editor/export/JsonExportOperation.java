package com.ownProject.rigflow.editor.export;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonWriter.OutputType;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import java.util.Locale;

public final class JsonExportOperation extends SkeletonExportOperation {
    public ExportJson exportJson;
    private OutputType jsonOutputType;

    public JsonExportOperation(ExportJson settings) {
        super(settings.output, settings.extension, settings.packAtlas, settings.packSource, settings.packTarget);
        this.exportJson = settings;
    }

    @Override
    protected void prepareExport() {
        this.jsonOutputType = OutputType.valueOf(this.exportJson.format.toLowerCase(Locale.ROOT));
    }

    @Override
    protected void exportSkeleton(SkeletonModel skeletonModel, FileHandle outputFile, StringBuilder warnings) {
        EditorGlobals.editor.jsonExporter.exportSkeleton(
            skeletonModel,
            outputFile,
            this.jsonOutputType,
            this.exportJson.prettyPrint,
            this.exportJson.nonessential,
            this.exportJson.cleanUp,
            warnings);
    }
}
