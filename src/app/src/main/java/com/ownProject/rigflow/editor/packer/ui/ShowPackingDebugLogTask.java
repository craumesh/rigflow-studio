package com.ownProject.rigflow.editor.packer.ui;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ui.MessageDetailsDialog;
import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;

public final class ShowPackingDebugLogTask implements Runnable {
    private ByteArrayOutputStream logOutput;
    private Charset logCharset;

    public ShowPackingDebugLogTask(ByteArrayOutputStream logOutput, Charset logCharset) {
        this.logOutput = logOutput;
        this.logCharset = logCharset;
    }

    @Override
    public void run() {
        new MessageDetailsDialog(EditorGlobals.localize("Packing Debug"), EditorGlobals.localize("Packing complete:"), this.logOutput.toString(this.logCharset).trim(), true, true).show(EditorGlobals.stage);
    }
}

