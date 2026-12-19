package com.ownProject.rigflow.editor.importer;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Event;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.project.io.ProjectIO;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowseDialog;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import com.ownProject.rigflow.editor.utils.RecentPaths;

public final class ImportProjectDialog extends EditorDialog {
    EditorTextField filePathField;
    private EditorCheckBox animationRadio;
    private EditorCheckBox skeletonsRadio = new EditorCheckBox(EditorGlobals.localize("Skeletons"), "radio");

    public ImportProjectDialog() {
        super(EditorGlobals.localize("Import Project"));
        this.skeletonsRadio.setChecked(true);
        this.animationRadio = new EditorCheckBox(EditorGlobals.localize("Animation"), "radio");
        new EditorButtonGroup(this.skeletonsRadio, this.animationRadio);
        this.filePathField = new EditorTextField(RecentPaths.getMostRecentPath(RecentPathType.importProjectFile, false, false), "roundLeft");
        ImageButton favoriteButton = EditorGlobals.createImageButton("favorite-checked", "center");
        ImageButton browseButton = EditorGlobals.createImageButton("browse", "right");
        Table pathTable = new Table();
        pathTable.add(this.filePathField).padRight(-1.0f);
        pathTable.add(favoriteButton).padRight(-1.0f).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight);
        pathTable.add(browseButton).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight);
        pathTable.addListener(new ImportProjectBrowseListener(this, browseButton, favoriteButton));
        Table importTypeTable = new Table(EditorGlobals.skin);
        importTypeTable.add(this.skeletonsRadio).space(12.0f);
        importTypeTable.add(this.animationRadio);
        Table formTable = new Table(EditorGlobals.skin);
        formTable.columnDefaults(0).right().padTop(-1.0f).padBottom(1.0f);
        formTable.defaults().space(5.0f).left();
        formTable.add(EditorGlobals.localize("Project file:"));
        formTable.add(pathTable);
        formTable.row();
        formTable.add(EditorGlobals.localize("Import:"));
        formTable.add(importTypeTable);
        this.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Import"), "importProject"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
        this.getContentTable().padTop(10.0f);
        this.getContentTable().add(formTable);
    }

    public EditorDialog show(Stage targetStage) {
        super.show(targetStage);
        targetStage.setKeyboardFocus(this.filePathField);
        this.filePathField.selectAll();
        return this;
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        if (this.filePathField.getText().length() == 0) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Information required"), EditorGlobals.localize("Please enter a Rigflow project file."), this);
            return;
        }
        FileHandle file = Gdx.files.absolute(this.filePathField.getText());
        if (file.isDirectory()) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Invalid selection"), EditorGlobals.localize("Please choose a \".rigflow\" file, not a folder."), this);
            return;
        }
        if (!file.exists()) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Invalid selection"), EditorGlobals.localize("The file specified does not exist. Please enter a Rigflow project file."), this);
            return;
        }
        RecentPaths.addRecentPath(RecentPathType.importProjectFile, false, file.path(), true);
        try {
            Project project = EditorGlobals.editor.projectIO.loadProject(file);
            EditorGlobals.editor.projectIO.showWarnings();
            if (this.animationRadio.isChecked()) {
                new ImportAnimationDialog(project).show(EditorGlobals.stage);
            } else {
                ImportSkeletonsDialog importSkeletonsDialog = new ImportSkeletonsDialog(project);
                importSkeletonsDialog.hiding = false;
                if (project.skeletons.size == 1) {
                    importSkeletonsDialog.result(Boolean.TRUE);
                } else {
                    importSkeletonsDialog.show(EditorGlobals.stage);
                }
            }
        }
        catch (Throwable e) {
            EditorGlobals.logError("Error importing project:", e);
            EditorGlobals.ui.showErrorDialog(EditorGlobals.localize("Error reading project"), EditorGlobals.localize("An error occurred while reading the project. Please be sure to choose a valid Rigflow project file."));
        }
    }

    static final class ImportProjectBrowseListener extends ChangeListener {
        private ImageButton browseButton;
        private ImageButton favoriteButton;
        final ImportProjectDialog importProjectDialog;

        ImportProjectBrowseListener(ImportProjectDialog dialog, ImageButton browse, ImageButton favorite) {
            this.importProjectDialog = dialog;
            this.browseButton = browse;
            this.favoriteButton = favorite;
        }

        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            if (changeEvent.getTarget() != this.browseButton) {
                if (changeEvent.getTarget() != this.favoriteButton) {
                    return;
                }
            }
            Event event = (Event)changeEvent;
            new FileBrowseDialog(EditorGlobals.localize("Import Project"), EditorGlobals.localize("Choose .rigflow File"), "Rigflow Project", new String[]{"rigflow"}, RecentPathType.importProjectFile, RecentPathType.projectFile, false, true, this.importProjectDialog.filePathField.getText(), event.getTarget() == this.browseButton) {
                @Override
                protected FileHandle acceptFile(FileHandle fileHandle) {
                    importProjectDialog.filePathField.setText(fileHandle.path());
                    return fileHandle;
                }
            };
        }
    }
}
