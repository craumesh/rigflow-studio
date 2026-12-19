package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonValue.PrettyPrintSettings;
import com.badlogic.gdx.utils.JsonWriter.OutputType;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowseDialog;

final class SaveExportSettingsDialog extends FileBrowseDialog {
    private ExportDialog exportDialog;

    SaveExportSettingsDialog(ExportDialog dialog, String title, String browserTitle, String filterDescription, String[] filterExtensions, RecentPathType primaryPathType, RecentPathType secondaryPathType, boolean selectFolders, boolean mustExist, String initialPath, boolean browseImmediately) {
        super(title, browserTitle, filterDescription, filterExtensions, primaryPathType, secondaryPathType, selectFolders, mustExist, initialPath, browseImmediately);
        this.exportDialog = dialog;
    }

    @Override
    public FileHandle acceptFile(FileHandle file) {
        if (!file.path().endsWith(".json")) {
            file = file.name().equals("export") ? new FileHandle(file.path() + ".json") : new FileHandle(file.path() + ".export.json");
        }
        ExportSettings exportSettings = this.exportDialog.getSelectedPanel().buildExportSettings();
        exportSettings.project = EditorGlobals.editor.project.filePath;
        Json json = EditorGlobals.createPrefsJson();
        Class<?> knownType = null;
        String jsonText = json.toJson(exportSettings, knownType, (Class)null);
        PrettyPrintSettings printSettings = new PrettyPrintSettings();
        printSettings.outputType = OutputType.json;
        printSettings.singleLineColumns = 130;
        try {
            file.writeString(json.prettyPrint(jsonText, printSettings), false, "UTF-8");
        }
        catch (Exception e) {
            EditorGlobals.logError("Unable to write export settings file: " + EditorGlobals.canonicalPath(file.file()), e);
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Unable to write file"), EditorGlobals.localize("Sorry, Rigflow cannot write to the chosen location.\nPlease choose a different location and try again."), this);
            return null;
        }
        EditorGlobals.ui.showToast(EditorGlobals.localize("Export settings saved."));
        return file;
    }
}

