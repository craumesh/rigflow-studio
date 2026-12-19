package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.ui.dialog.ConfirmDialog;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import java.io.File;

public abstract class ExportPanelBase extends Table {
    public final ExportDialog exportDialog;
    public EditorCheckBox checkBox;
    boolean skipFolderCheck;

    public ExportPanelBase(ExportDialog exportDialog, EditorCheckBox editorCheckBox) {
        super(EditorGlobals.skin);
        this.exportDialog = exportDialog;
        this.checkBox = editorCheckBox;
        this.top().left().padRight(10.0f).padBottom(7.0f);
        this.defaults().space(5.0f).left().height(EditorGlobals.buttonHeight);
        this.columnDefaults(0).right().padTop(-1.0f).padBottom(1.0f);
    }

    protected final void addTitle(String title) {
        this.add(title, "default", EditorUi.headerColor).left().colspan(2).pad(0.0f).row();
    }

    public void onPanelShown(ExportPanelBase previousPanel) {
        this.exportDialog.exportPreviewPanel.setVisible(false);
    }

    public void onPanelHidden(ExportPanelBase nextPanel) {
    }

    public abstract boolean validateSettings();

    public abstract void applyExportSettings(ExportSettings exportSettings);

    public abstract ExportSettings buildExportSettings();

    public final boolean confirmOutputFolder(String outputPath) {
        if (this.skipFolderCheck) {
            return true;
        }
        File outputFolder = Gdx.files.absolute(outputPath).file();
        int skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            FileHandle imagesFolder = EditorGlobals.editor.project.skeletons.get(j).imagesNode.getFile();
            if (imagesFolder == null || !EditorGlobals.isAncestor(imagesFolder.file(), outputFolder)) continue;
            if (EditorGlobals.editor.headlessFlag) {
                EditorGlobals.logWarning("The output folder is inside a skeleton image folder.");
                EditorGlobals.logWarning("Image files named with the same prefix as atlas images will be deleted.");
                return true;
            }
            new ConfirmDialog(EditorGlobals.localize("Warning")) {
                @Override
                public void onResult(Object result) {
                    if (!((Boolean)result)) {
                        exportDialog.show(EditorGlobals.stage);
                        return;
                    }
                    skipFolderCheck = true;
                    exportDialog.onResult(Boolean.TRUE);
                    skipFolderCheck = false;
                }
            }.text(EditorGlobals.localize("The output folder is inside a skeleton image folder.\nImage files named with the same prefix as atlas images will be deleted.\n\nAre you sure you want to export to this folder?")).show(EditorGlobals.stage);
            return false;
        }
        return true;
    }
}

