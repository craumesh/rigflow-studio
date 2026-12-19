package com.ownProject.rigflow.editor.export;

import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.packer.ui.TexturePackThread;

public final class TexturePackFinishedTask implements Runnable {
    private StringBuilder log;
    private Throwable error;
    private TexturePackThread owner;

    public TexturePackFinishedTask(TexturePackThread thread, StringBuilder logBuilder, Throwable cause) {
        this.owner = thread;
        this.log = logBuilder;
        this.error = cause;
    }

    @Override
    public void run() {
        this.owner.exportProgressDialog.hide();
        if (!this.owner.texturePackOperation.isCancelled()) {
            Throwable failure = this.error;
            Editor.window.flashWindow();
            if (failure == null) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("Texture packing complete."));
            } else {
                EditorGlobals.logError("Unable to pack atlas:", failure);
                EditorGlobals.ui.showErrorDialog(EditorGlobals.localize("Error exporting"), EditorGlobals.localize("An error occurred while packing the images.") + "\n\n" + EditorGlobals.localize("Please see the log file for details."));
            }
        }
    }
}

