package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.packer.RigflowPackerSettings;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowseDialog;
import com.ownProject.rigflow.editor.utils.RecentPaths;

final class LoadExportSettingsDialog extends FileBrowseDialog {
    final ExportDialog exportDialog;

    LoadExportSettingsDialog(ExportDialog exportDialog, String title, String browserTitle, String fileType, String[] fileExtensions, RecentPathType primaryRecentType, RecentPathType secondaryRecentType, boolean isDirectoryMode, boolean mustExist, String initialPath, boolean browseImmediately) {
        super(title, browserTitle, fileType, fileExtensions, primaryRecentType, secondaryRecentType, isDirectoryMode, mustExist, initialPath, browseImmediately);
        this.exportDialog = exportDialog;
    }

    @Override
    public FileHandle acceptFile(FileHandle fileHandle) {
        try {
            Object jsonNode = EditorGlobals.createPrefsJson().fromJson((Class)null, fileHandle);
            if (jsonNode instanceof JsonValue && RigflowPackerSettings.isPackerSettingsJson((JsonValue)jsonNode)) {
                RigflowPackerSettings rigflowPackerSettings = new RigflowPackerSettings();
                EditorGlobals.createPrefsJson().readFields(rigflowPackerSettings, (JsonValue)jsonNode);
                rigflowPackerSettings.normalizeLoaded();
                EditorGlobals.prefs.texturePacker = rigflowPackerSettings;
                EditorGlobals.prefs.save();
            } else {
                if (jsonNode instanceof JsonValue) {
                    throw new RuntimeException("Unknown JSON.");
                }
                ExportSettings exportSettings = ExportSettings.fromObject(jsonNode);
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        exportDialog.applyExportSettings(exportSettings);
                    }
                });
            }
            RecentPaths.addRecentPath(RecentPathType.exportSettings, false, fileHandle.path(), true);
            return fileHandle;
        }
        catch (Throwable e) {
            EditorGlobals.ui.showInfoDialog(EditorGlobals.localize("Invalid selection"), EditorGlobals.localize("Please choose an export settings JSON file."));
            return null;
        }
    }
}

