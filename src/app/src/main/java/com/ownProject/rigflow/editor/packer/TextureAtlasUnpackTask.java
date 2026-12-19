package com.ownProject.rigflow.editor.packer;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.TextureAtlasData;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.packer.ui.TextureUnpackerDialog;

public final class TextureAtlasUnpackTask implements Runnable {
    private FileHandle atlasFile;
    private String outputDir;
    private TextureUnpackerDialog dialog;

    public TextureAtlasUnpackTask(TextureUnpackerDialog dialog, FileHandle atlasFile, String outputDir) {
        this.dialog = dialog;
        this.atlasFile = atlasFile;
        this.outputDir = outputDir;
    }

    @Override
    public void run() {
        try {
            TextureAtlasUnpacker unpacker = new TextureAtlasUnpacker();
            boolean unpremultiply = this.dialog.unpremultiplyAlphaCheckBox.isChecked();
            unpacker.unpremultiplyAlpha = unpremultiply;
            TextureAtlas.TextureAtlasData atlasData = new TextureAtlasData(this.atlasFile, this.atlasFile.parent(), false);
            unpacker.splitAtlas(atlasData, this.outputDir);
            EditorGlobals.ui.showToast(EditorGlobals.localize("Texture unpacking complete."));
        }
        catch (Throwable e) {
            EditorGlobals.logError("Unable to unpack atlas:", e);
            EditorGlobals.ui.showErrorDialog(EditorGlobals.localize("Error exporting"), EditorGlobals.localize("An error occurred while unpacking.") + "\n\n" + EditorGlobals.localize("Please see the log file for details."));
        }
        Editor.window.flashWindow();
    }
}

