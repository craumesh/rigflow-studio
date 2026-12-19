package com.ownProject.rigflow.editor.packer.ui;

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
import com.ownProject.rigflow.editor.packer.TextureAtlasUnpackTask;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowseDialog;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import com.ownProject.rigflow.editor.utils.RecentPaths;

public final class TextureUnpackerDialog extends EditorDialog {
    public EditorTextField atlasFileField;
    public EditorTextField outputDirField;
    public EditorCheckBox unpremultiplyAlphaCheckBox = new EditorCheckBox(EditorGlobals.localize("Unpremultiply alpha"));

    public TextureUnpackerDialog() {
        super(EditorGlobals.localize("Texture Unpacker"));
        this.atlasFileField = new EditorTextField("", "roundLeft");
        Table atlasRow = new Table();
        ImageButton inputFavoriteButton = EditorGlobals.createImageButton("favorite-checked", "center");
        ImageButton inputBrowseButton = EditorGlobals.createImageButton("browse", "right");
        atlasRow.add(this.atlasFileField).padRight(-1.0f).width(EditorGlobals.scaleCeil(300.0f));
        atlasRow.add(inputFavoriteButton).padRight(-1.0f).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight);
        atlasRow.add(inputBrowseButton).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight);
        atlasRow.addListener(new UnpackerAtlasBrowseListener(this, inputBrowseButton, inputFavoriteButton));
        this.outputDirField = new EditorTextField("", "roundLeft");
        Table outputRow = new Table();
        ImageButton outputFavoriteButton = EditorGlobals.createImageButton("favorite-checked", "center");
        ImageButton outputBrowseButton = EditorGlobals.createImageButton("browse", "right");
        outputRow.add(this.outputDirField).padRight(-1.0f).width(EditorGlobals.scaleCeil(300.0f));
        outputRow.add(outputFavoriteButton).padRight(-1.0f).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight);
        outputRow.add(outputBrowseButton).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight);
        outputRow.addListener(new TextureUnpackOutputFolderListener(this, outputBrowseButton, outputFavoriteButton));
        Table formTable = new Table(EditorGlobals.skin);
        formTable.columnDefaults(0).right().padTop(-1.0f).padBottom(1.0f);
        formTable.defaults().space(5.0f).left();
        formTable.add(EditorGlobals.localize("Atlas file:"));
        formTable.add(atlasRow).row();
        formTable.add(EditorGlobals.localize("Output folder:"));
        formTable.add(outputRow).row();
        formTable.add();
        formTable.add(this.unpremultiplyAlphaCheckBox);
        this.getContentTable().padTop(10.0f).padBottom(10.0f);
        this.getContentTable().add(formTable);
        this.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Unpack"), "unpack"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
        new EditorTooltip(this.unpremultiplyAlphaCheckBox, EditorGlobals.localizeTooltip("Reverses premultiplied alpha in atlas images"));
    }

    public EditorDialog show(Stage stage) {
        this.atlasFileField.setText(RecentPaths.getMostRecentPath(RecentPathType.unpackInputFile, false, false));
        this.outputDirField.setText(RecentPaths.getMostRecentPath(RecentPathType.unpackOutputDir, true, false));
        super.show(stage);
        stage.setKeyboardFocus(this.atlasFileField);
        this.atlasFileField.selectAll();
        return this;
    }

    @Override
    public void onResult(Object result) {
        if (!((Boolean)result)) {
            return;
        }
        if (this.atlasFileField.getText().trim().length() == 0) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Information required"), EditorGlobals.localize("Please enter a texture atlas file."), this);
            return;
        }
        if (this.outputDirField.getText().trim().length() == 0) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Information required"), EditorGlobals.localize("Please enter an output folder."), this);
            return;
        }
        FileHandle fileHandle = Gdx.files.absolute(this.atlasFileField.getText());
        if (fileHandle.isDirectory()) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Invalid selection"), EditorGlobals.localize("Please choose a texture atlas file, not a folder."), this);
            return;
        }
        if (!fileHandle.exists()) {
            EditorGlobals.ui.showCenteredInfoDialog(EditorGlobals.localize("Invalid selection"), EditorGlobals.localize("The file specified does not exist. Please enter a texture atlas file."), this);
            return;
        }
        String outputDir = this.outputDirField.getText();
        RecentPaths.addRecentPath(RecentPathType.unpackInputFile, false, this.atlasFileField.getText(), true);
        RecentPaths.addRecentPath(RecentPathType.unpackOutputDir, true, this.outputDirField.getText(), true);
        EditorGlobals.ui.runWithProgressDialog(EditorGlobals.localize("Texture Unpacker"), EditorGlobals.localize("Unpacking..."), false, false, new TextureAtlasUnpackTask(this, fileHandle, outputDir));
    }

    static final class TextureUnpackOutputFolderListener extends ChangeListener {
        private ImageButton browseButton;
        private ImageButton favoriteButton;
        final TextureUnpackerDialog dialog;

        TextureUnpackOutputFolderListener(TextureUnpackerDialog dialog, ImageButton browseButton, ImageButton favoriteButton) {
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
            new FileBrowseDialog(EditorGlobals.localize("Output Folder#startcaps"), null, null, null, RecentPathType.unpackOutputDir, null, true, false, this.dialog.outputDirField.getText(), castEvent.getTarget() == this.browseButton) {
                @Override
                protected FileHandle acceptFile(FileHandle fileHandle) {
                    dialog.outputDirField.setText(fileHandle.path());
                    return fileHandle;
                }
            };
        }
    }

    static final class UnpackerAtlasBrowseListener extends ChangeListener {
        private ImageButton browseButton;
        private ImageButton favoritesButton;
        final TextureUnpackerDialog textureUnpackerDialog;

        UnpackerAtlasBrowseListener(TextureUnpackerDialog dialog, ImageButton browseButton, ImageButton favoritesButton) {
            this.textureUnpackerDialog = dialog;
            this.browseButton = browseButton;
            this.favoritesButton = favoritesButton;
        }

        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            if (changeEvent.getTarget() != this.browseButton) {
                if (changeEvent.getTarget() != this.favoritesButton) {
                    return;
                }
            }
            Event event = (Event)changeEvent;
            new FileBrowseDialog(EditorGlobals.localize("Atlas File#startcaps"), null, "Atlas", new String[]{"atlas", "atlas.txt"}, RecentPathType.unpackInputFile, null, false, true, this.textureUnpackerDialog.atlasFileField.getText(), event.getTarget() == this.browseButton) {
                @Override
                protected FileHandle acceptFile(FileHandle fileHandle) {
                    textureUnpackerDialog.atlasFileField.setText(fileHandle.path());
                    if (textureUnpackerDialog.outputDirField.getText().length() == 0) {
                        textureUnpackerDialog.outputDirField.setText(fileHandle.parent().path());
                    }
                    return fileHandle;
                }
            };
        }
    }
}
