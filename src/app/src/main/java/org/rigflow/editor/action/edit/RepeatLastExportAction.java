package org.rigflow.editor.action.edit;

import org.rigflow.editor.action.EditorAction;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.export.ui.ExportDialog;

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

