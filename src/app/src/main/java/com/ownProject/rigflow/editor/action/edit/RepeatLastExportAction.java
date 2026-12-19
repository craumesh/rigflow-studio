package com.ownProject.rigflow.editor.action.edit;

import com.ownProject.rigflow.editor.action.EditorAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ui.ExportDialog;

public final class RepeatLastExportAction extends EditorAction {

    public RepeatLastExportAction(boolean isGlobal) {
        super(isGlobal);
    }

    @Override
    public boolean execute() {
        ExportDialog exportDialog = EditorGlobals.ui.mainMenu.getExportDialog();
        exportDialog.exportPreviewPanel.isRefreshSuspended = true;
        try {
            exportDialog.show(EditorGlobals.stage);
            exportDialog.result(Boolean.TRUE);
            exportDialog.hide(null);
        }
        finally {
            exportDialog.exportPreviewPanel.isRefreshSuspended = false;
        }
        return true;
    }
}

