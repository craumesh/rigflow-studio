package org.rigflow.editor.packer;

import com.badlogic.gdx.utils.FloatArray;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.export.ExportOperation;
import org.rigflow.editor.export.ExportProgress;
import org.rigflow.editor.ui.dialog.EditorDialog;
import org.rigflow.editor.utils.UnstableOrderedMap;

public final class TexturePackOperation extends ExportOperation {
    private final EditorDialog dialog;
    private final RigflowPackerSettings settings;
    private final String inputDir;
    private final String outputDir;
    private final String packName;
    final ExportProgress exportProgress = new ExportProgress();

    public TexturePackOperation(EditorDialog dialog, RigflowPackerSettings settings, String inputDir, String outputDir, String packName) {
        this.dialog = dialog;
        this.settings = settings;
        this.inputDir = inputDir;
        this.outputDir = outputDir;
        this.packName = packName;
    }

    @Override
    public void runExport(StringBuilder log) {
        synchronized (this.exportProgress) {
            this.exportProgress.text = EditorGlobals.localize("Initializing...");
        }
        UnstableOrderedMap<String, FloatArray> meshPolygons = this.settings.currentProject ? TexturePackingService.collectMeshPolygons(EditorGlobals.editor.project.skeletons) : new UnstableOrderedMap<>();
        TexturePackingService.packFolder(this.dialog, this.settings, this.inputDir, this.outputDir, meshPolygons, this.packName, new ProgressTracker() {
            @Override
            public void progress(float progress) {
                exportProgress.update(EditorGlobals.localize("Packing: ") + this.getMessage(), this.count, this.total, progress);
            }

            @Override
            public boolean isCancelled() {
                return TexturePackOperation.this.isCancelled();
            }
        });
    }

    @Override
    public void fillProgress(ExportProgress target) {
        target.copyFrom(this.exportProgress);
    }
}

