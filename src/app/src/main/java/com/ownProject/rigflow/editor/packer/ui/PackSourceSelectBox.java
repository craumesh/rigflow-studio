package com.ownProject.rigflow.editor.packer.ui;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ui.PackedExportPanel;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;

public final class PackSourceSelectBox extends EditorSelectBox {
    private PackedExportPanel packedExportPanel;

    public PackSourceSelectBox(PackedExportPanel panel, boolean scrollingDisabled) {
        super(scrollingDisabled);
        this.packedExportPanel = panel;
    }

    @Override
    public String toString(Object item) {
        if (this.packedExportPanel != null && this.packedExportPanel.hasSingleSkeleton && item.equals(EditorGlobals.localize("Image folders"))) {
            return EditorGlobals.localize("Image folder");
        }
        return super.toString(item);
    }
}

