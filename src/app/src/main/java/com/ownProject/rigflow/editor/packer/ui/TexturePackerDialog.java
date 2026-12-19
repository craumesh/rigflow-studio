package com.ownProject.rigflow.editor.packer.ui;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Event;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ui.ExportProgressDialog;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.packer.TexturePackOperation;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowseDialog;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import com.ownProject.rigflow.editor.utils.RecentPaths;

public final class TexturePackerDialog extends EditorDialog {
    EditorTextField inputDirField;
    EditorTextField outputDirField;
    EditorTextField packNameField;

    public TexturePackerDialog() {
        super(EditorGlobals.localize("Texture Packer"));
        ImageTextButton settingsButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Settings"), "packSettings");
        settingsButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                new TexturePackerSettingsDialog(true, true).show(EditorGlobals.stage);
            }
        });
        this.inputDirField = new EditorTextField("", "roundLeft");
        Table inputRow = new Table();
        ImageButton inputFavoriteButton = EditorGlobals.createImageButton("favorite-checked", "center");
        ImageButton inputBrowseButton = EditorGlobals.createImageButton("browse", "right");
        inputRow.add(this.inputDirField).padRight(-1.0f).width(EditorGlobals.scaleCeil(300.0f));
        inputRow.add(inputFavoriteButton).padRight(-1.0f).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight);
        inputRow.add(inputBrowseButton).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight);
        inputRow.addListener(new PackerInputBrowseListener(this, inputBrowseButton, inputFavoriteButton));
        this.packNameField = new EditorTextField("");
        this.outputDirField = new EditorTextField("", "roundLeft");
        Table outputRow = new Table();
        ImageButton outputFavoriteButton = EditorGlobals.createImageButton("favorite-checked", "center");
        ImageButton outputBrowseButton = EditorGlobals.createImageButton("browse", "right");
        outputRow.add(this.outputDirField).padRight(-1.0f).width(EditorGlobals.scaleCeil(300.0f));
        outputRow.add(outputFavoriteButton).padRight(-1.0f).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight);
        outputRow.add(outputBrowseButton).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight);
        outputRow.addListener(new PackerOutputBrowseListener(this, outputBrowseButton, outputFavoriteButton));
        Table formTable = new Table(EditorGlobals.skin);
        formTable.columnDefaults(0).right();
        formTable.defaults().space(6.0f).left();
        formTable.add(EditorGlobals.localize("Input folder:"));
        formTable.add(inputRow).row();
        formTable.add(EditorGlobals.localize("Output folder:"));
        formTable.add(outputRow).row();
        formTable.add(EditorGlobals.localize("Atlas name:"));
        formTable.add(this.packNameField).width(EditorGlobals.scaleCeil(300.0f));
        this.getContentTable().padTop(10.0f).padBottom(10.0f);
        this.getContentTable().add(formTable);
        this.getButtonTable().add(settingsButton).uniform(false, false);
        this.getButtonTable().add().expandX();
        this.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Pack"), "pack"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
    }

    public EditorDialog show(Stage stage) {
        this.inputDirField.setText(RecentPaths.getMostRecentPath(RecentPathType.packInputDir, true, false));
        String outputDir = RecentPaths.getMostRecentPath(RecentPathType.packOutputDir, true, false);
        this.outputDirField.setText(outputDir);
        this.packNameField.setText(EditorGlobals.editor.project.savedPath);
        if (outputDir != null && this.packNameField.getText().length() == 0) {
            this.packNameField.setText(new FileHandle(outputDir).name());
        }
        super.show(stage);
        stage.setKeyboardFocus(this.inputDirField);
        this.inputDirField.selectAll();
        return this;
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        if (this.inputDirField.getText().trim().length() == 0) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Information required"), EditorGlobals.localize("Please enter an input folder."), this);
            return;
        }
        if (this.outputDirField.getText().trim().length() == 0) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Information required"), EditorGlobals.localize("Please enter an output folder."), this);
            return;
        }
        if (this.packNameField.getText().trim().length() == 0) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Information required"), EditorGlobals.localize("Please enter an atlas name."), this);
            return;
        }
        RecentPaths.addRecentPath(RecentPathType.packInputDir, true, this.inputDirField.getText(), true);
        RecentPaths.addRecentPath(RecentPathType.packOutputDir, true, this.outputDirField.getText(), true);
        EditorGlobals.editor.project.savedPath = this.packNameField.getText().trim();
        TexturePackOperation texturePackOperation = new TexturePackOperation(this, EditorGlobals.prefs.texturePacker, this.inputDirField.getText().trim(), this.outputDirField.getText().trim(), this.packNameField.getText().trim());
        ExportProgressDialog progressDialog = new ExportProgressDialog(EditorGlobals.localize("Packing..."), texturePackOperation);
        progressDialog.show(EditorGlobals.stage);
        new TexturePackThread(this, "Export", texturePackOperation, progressDialog).start();
    }

    static final class PackerInputBrowseListener extends ChangeListener {
        private ImageButton browseButton;
        private ImageButton favoriteButton;
        final TexturePackerDialog dialog;

        PackerInputBrowseListener(TexturePackerDialog dialog, ImageButton browseButton, ImageButton favoriteButton) {
            this.dialog = dialog;
            this.browseButton = browseButton;
            this.favoriteButton = favoriteButton;
        }

        @Override
        public void changed(ChangeEvent event, Actor actor) {
            if (event.getTarget() != this.browseButton) {
                if (event.getTarget() != this.favoriteButton) {
                    return;
                }
            }
            Event castEvent = (Event)event;
            new FileBrowseDialog(EditorGlobals.localize("Input Folder#startcaps"), null, null, null, RecentPathType.packInputDir, null, true, true, this.dialog.inputDirField.getText(), castEvent.getTarget() == this.browseButton) {
                @Override
                protected FileHandle acceptFile(FileHandle fileHandle) {
                    dialog.inputDirField.setText(fileHandle.path());
                    if (dialog.outputDirField.getText().length() == 0) {
                        dialog.outputDirField.setText(fileHandle.path() + "-packed");
                    }
                    if (dialog.packNameField.getText().length() == 0) {
                        dialog.packNameField.setText(fileHandle.name());
                    }
                    return fileHandle;
                }
            };
        }
    }

    static final class PackerOutputBrowseListener extends ChangeListener {
        private ImageButton browseButton;
        private ImageButton favoriteButton;
        final TexturePackerDialog dialog;

        PackerOutputBrowseListener(TexturePackerDialog dialog, ImageButton browseButton, ImageButton favoriteButton) {
            this.dialog = dialog;
            this.browseButton = browseButton;
            this.favoriteButton = favoriteButton;
        }

        @Override
        public void changed(ChangeEvent event, Actor actor) {
            if (event.getTarget() != this.browseButton) {
                if (event.getTarget() != this.favoriteButton) {
                    return;
                }
            }
            Event castEvent = (Event)event;
            new FileBrowseDialog(EditorGlobals.localize("Output Folder#startcaps"), null, null, null, RecentPathType.packOutputDir, null, true, true, this.dialog.outputDirField.getText(), castEvent.getTarget() == this.browseButton) {
                @Override
                protected FileHandle acceptFile(FileHandle fileHandle) {
                    dialog.outputDirField.setText(fileHandle.path());
                    return fileHandle;
                }
            };
        }
    }
}
