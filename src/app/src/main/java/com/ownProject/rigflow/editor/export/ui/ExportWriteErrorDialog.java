package com.ownProject.rigflow.editor.export.ui;

import com.ownProject.rigflow.editor.app.EditorGlobals;

final class ExportWriteErrorDialog extends MessageDetailsDialog {

    ExportWriteErrorDialog(String title, String message, String details, boolean wide, boolean showOpenLog) {
        super(title, message, details, wide, showOpenLog);
    }

    @Override
    public void onResult(Object result) {
        this.show(EditorGlobals.stage);
    }
}

