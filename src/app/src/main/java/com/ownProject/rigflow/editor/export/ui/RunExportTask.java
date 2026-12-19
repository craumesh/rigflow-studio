package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.FileWriteException;
import com.ownProject.rigflow.editor.app.cli.WindowedCommandRunner;
import com.ownProject.rigflow.editor.audio.AudioUnavailableException;
import com.ownProject.rigflow.editor.export.ExportBinary;
import com.ownProject.rigflow.editor.export.ExportJson;
import com.ownProject.rigflow.editor.export.ExportOperation;
import com.ownProject.rigflow.editor.export.ExportSettings;
import java.io.File;
import java.io.FileNotFoundException;

final class RunExportTask implements Runnable {
    final ExportOperation exportOperation;
    final ExportSettings exportSettings;
    final ExportProgressDialog exportProgressDialog;
    final ExportDialog exportDialog;

    RunExportTask(ExportDialog exportDialog, ExportOperation exportOperation, ExportSettings exportSettings, ExportProgressDialog exportProgressDialog) {
        this.exportDialog = exportDialog;
        this.exportOperation = exportOperation;
        this.exportSettings = exportSettings;
        this.exportProgressDialog = exportProgressDialog;
    }

    @Override
    public void run() {
        Throwable error = null;
        StringBuilder stringBuilder = new StringBuilder(256);
        try {
            this.exportOperation.runExport(stringBuilder);
            if (!this.exportOperation.isCancelled() && this.exportDialog.openAfterExportCheckBox.isChecked()) {
                File outputFile = new File(this.exportSettings.output);
                if (outputFile.exists()) {
                    EditorGlobals.openInDesktop(outputFile);
                } else {
                    EditorGlobals.openInDesktop(outputFile.getParentFile());
                }
            }
        }
        catch (Throwable e) {
            error = e;
        }
        Gdx.app.postRunnable(new ExportCompletionTask(this, stringBuilder, error));
    }

    static final class ExportCompletionTask implements Runnable {
        private StringBuilder warningLog;
        private Throwable error;
        private RunExportTask exportTask;

        ExportCompletionTask(RunExportTask exportDialogStageTask, StringBuilder warningLog, Throwable error) {
            this.exportTask = exportDialogStageTask;
            this.warningLog = warningLog;
            this.error = error;
        }

        @Override
        public void run() {
            this.exportTask.exportProgressDialog.hide();
            if (!this.exportTask.exportOperation.isCancelled()) {
                Throwable throwable = this.error;
                StringBuilder stringBuilder = this.warningLog;
                ExportSettings exportSettings = this.exportTask.exportSettings;
                ExportDialog exportDialog = this.exportTask.exportDialog;
                Editor.window.flashWindow();
                if (throwable == null) {
                    EditorGlobals.ui.showToast(EditorGlobals.localizeFormat("%1 export complete.", ((CheckBox)exportDialog.formatButtonGroup.getChecked()).getText().toString()));
                    boolean showWarnings = true;
                    if (exportSettings instanceof ExportJson && !((ExportJson)exportSettings).warnings) {
                        showWarnings = false;
                    }
                    if (exportSettings instanceof ExportBinary && !((ExportBinary)exportSettings).warnings) {
                        showWarnings = false;
                    }
                    if (showWarnings) {
                        String warnings = stringBuilder.toString().trim();
                        if (!warnings.isEmpty()) {
                            EditorGlobals.logInfo(warnings);
                            new MessageDetailsDialog(EditorGlobals.localize("Export warnings"), EditorGlobals.localize("The project was exported with the following warnings:"), warnings, true, true).show(EditorGlobals.stage);
                        }
                    }
                } else if (EditorGlobals.hasCause(throwable, FileWriteException.class)) {
                    FileWriteException writeError = (FileWriteException)EditorGlobals.findCause(throwable, FileWriteException.class);
                    EditorGlobals.logError("Unable to write export file:", writeError);
                    if (writeError.blockingFolderPath != null) {
                        new ExportWriteErrorDialog(EditorGlobals.localize("Unable to write file"), EditorGlobals.localize("Sorry, Rigflow cannot write the file below because a folder with the same name is in the way. Please move the folder or choose a different location and try again."), writeError.blockingFolderPath, false, false).show(EditorGlobals.stage);
                    } else {
                        EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Unable to write file"), EditorGlobals.localize("Sorry, Rigflow cannot write to the chosen location.\nPlease choose a different location and try again."), exportDialog);
                    }
                } else if (EditorGlobals.hasCause(throwable, OutOfMemoryError.class)) {
                    EditorGlobals.ui.showInfoDialog(EditorGlobals.localize("Export failed"), EditorGlobals.localize("The export could not be complete because Rigflow has run out of memory."));
                } else if (EditorGlobals.hasCause(throwable, AudioUnavailableException.class)) {
                    AudioUnavailableException audioError = (AudioUnavailableException)EditorGlobals.findCause(throwable, AudioUnavailableException.class);
                    EditorGlobals.ui.showInfoDialog(EditorGlobals.localize("Unable to export"), audioError.getMessage());
                } else {
                    EditorGlobals.logError("Unable to export:", throwable);
                    String message = EditorGlobals.localize("An error occurred while exporting.");
                    FileNotFoundException fileNotFoundException = (FileNotFoundException)EditorGlobals.findCause(throwable, FileNotFoundException.class);
                    if (fileNotFoundException != null) {
                        String fileNotFoundExceptionMessage = fileNotFoundException.getMessage();
                        int openParen = fileNotFoundExceptionMessage.indexOf('(');
                        int closeParen = fileNotFoundExceptionMessage.lastIndexOf(')');
                        if (openParen != -1 && closeParen != -1 && openParen < closeParen) {
                            message = message + "\n\n" + fileNotFoundExceptionMessage.substring(openParen + 1, closeParen);
                        }
                    }
                    EditorGlobals.ui.showErrorDialog(EditorGlobals.localize("Error exporting"), message + "\n\n" + EditorGlobals.localize("Please see the log file for details."));
                }
            }
            WindowedCommandRunner.scheduleNextCommand();
        }
    }
}
