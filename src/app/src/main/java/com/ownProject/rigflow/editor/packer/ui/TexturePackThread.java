package com.ownProject.rigflow.editor.packer.ui;

import com.badlogic.gdx.Gdx;
import com.ownProject.rigflow.editor.export.TexturePackFinishedTask;
import com.ownProject.rigflow.editor.export.ui.ExportProgressDialog;
import com.ownProject.rigflow.editor.packer.TexturePackOperation;

public final class TexturePackThread extends Thread {
    public final TexturePackOperation texturePackOperation;
    public final ExportProgressDialog exportProgressDialog;
    public final TexturePackerDialog texturePackerDialog;

    TexturePackThread(TexturePackerDialog dialog, String name, TexturePackOperation packOperation, ExportProgressDialog progressDialog) {
        super(name);
        this.texturePackerDialog = dialog;
        this.texturePackOperation = packOperation;
        this.exportProgressDialog = progressDialog;
    }

    @Override
    public void run() {
        Throwable error = null;
        StringBuilder log = new StringBuilder(256);
        try {
            this.texturePackOperation.runExport(log);
        }
        catch (Throwable ex) {
            error = ex;
        }
        Throwable finalError = error;
        Gdx.app.postRunnable(new TexturePackFinishedTask(this, log, finalError));
    }
}

