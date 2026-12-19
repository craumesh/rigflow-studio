package com.ownProject.rigflow.editor.audio.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.files.RecentPathType;
import com.ownProject.rigflow.editor.properties.PropertyGroupBox;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.properties.TreePropertyContainer;
import com.ownProject.rigflow.editor.tree.AssetFolderTreeNode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.SkeletonAudioTreeNode;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowseDialog;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class AudioFilesPanel extends TreePropertyContainer {
    ImageButton favoriteButton;
    ImageButton browseButton;
    ImageTextButton refreshButton;
    private ImageTextButton openButton;
    EditorTextField pathField;
    SkeletonAudioTreeNode audioNode;
    EditorCheckBox limitScanningCheckBox;
    private Table pathTable;

    public AudioFilesPanel() {
        this.label.setText(EditorGlobals.localize("Audio Files"));
        this.pathField = new EditorTextField("", "blank");
        String placeholder = "<" + EditorGlobals.localize("project") + ">";
        this.pathField.setMessageText(placeholder);
        this.favoriteButton = EditorGlobals.createImageButton("favorite-checked", "left");
        this.browseButton = EditorGlobals.createImageButton("browse", "right");
        this.refreshButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Refresh"), "refresh");
        this.openButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Open"), "browse");
        this.limitScanningCheckBox = new EditorCheckBox(EditorGlobals.localize("Limit scanning"));
        Cell<Label> cell = (Cell)this.limitScanningCheckBox.getLabelCell().fillX().minWidth(0.0f);
        cell.getActor().setEllipsis(true);
        this.pathTable = new Table();
        this.pathTable.add(this.pathField).expandX().fillX().minWidth(0.0f).padBottom(2.0f).padRight(-1.0f);
        this.pathTable.add(this.favoriteButton).padRight(-1.0f).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight).padBottom(-3.0f).padTop(-3.0f);
        this.pathTable.add(this.browseButton).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight).padBottom(-3.0f).padTop(-3.0f).padRight(2.0f);
        PropertyGroupBox propertyGroupBox = new PropertyGroupBox();
        propertyGroupBox.addInnerRow(new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options")), this.limitScanningCheckBox);
        propertyGroupBox.addLastRow(new PropertyGroupHeader("icon-audioPath", EditorGlobals.localize("Path#file")), this.pathTable);
        this.contentTable.add(propertyGroupBox).expandX().fillX().padLeft(-2.0f);
        this.contentTable.row();
        this.contentTable.add(EditorGlobals.rowTable(4, this.refreshButton, this.openButton));
        this.refreshButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        AudioFilesPanel.this.audioNode.reloadAndWait(150, 250);
                    }
                });
            }
        });
        this.openButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        FileHandle file = AudioFilesPanel.this.audioNode.getFile();
                        if (file != null) {
                            EditorGlobals.openInDesktop(file.file());
                        }
                    }
                });
            }
        });
        this.pathTable.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (changeEvent.getTarget() != browseButton && changeEvent.getTarget() != favoriteButton) {
                    return;
                }
                FileHandle file = audioNode.fileHandle;
                String initialPath = file == null ? null : file.file().getAbsolutePath();
                new FileBrowseDialog(EditorGlobals.localize("Audio Files"), null, null, null, RecentPathType.audioDir, null, true, true, initialPath, changeEvent.getTarget() == browseButton) {
                    @Override
                    public FileHandle acceptFile(FileHandle fileHandle) {
                        UndoManager.beginGroup();
                        UndoManager.beginAndRecord(AudioFilesPanel.this.audioNode.skeletonModel);
                        AudioFilesPanel.this.audioNode.skeletonModel.audioPath = fileHandle.path();
                        AudioFilesPanel.this.audioNode.skeletonModel.makeAudioPathRelative();
                        AudioFilesPanel.this.pathField.setText(AudioFilesPanel.this.audioNode.skeletonModel.audioPath);
                        AudioFilesPanel.this.audioNode.setExpanded(true);
                        AudioFilesPanel.this.audioNode.reloadAndWait(150, 250);
                        return fileHandle;
                    }
                };
            }
        });
        this.pathField.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent inputEvent, int keyCode) {
                if (keyCode == Keys.ENTER || keyCode == Keys.TAB) {
                    UndoManager.beginAndRecord(audioNode.skeletonModel);
                    audioNode.skeletonModel.audioPath = new FileHandle(pathField.getText()).path();
                    audioNode.skeletonModel.makeAudioPathRelative();
                    pathField.setText(audioNode.skeletonModel.audioPath);
                    audioNode.loadAsync();
                    boolean loaded = AssetFolderTreeNode.waitForLoads(250, SkeletonAudioTreeNode.class);
                    audioNode.skeletonModel.updateWorldTransform();
                    if (loaded) {
                        EditorGlobals.ui.assetManager.update(350);
                    }
                    audioNode.setExpanded(true);
                    EditorGlobals.tree.scrollToNode(audioNode);
                    if (keyCode == Keys.ENTER) {
                        EditorGlobals.stage.setKeyboardFocus(null);
                    }
                }
                return true;
            }
        });
        this.limitScanningCheckBox.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                UndoManager.record(EditorGlobals.editor.project);
                EditorGlobals.editor.project.autoKey = limitScanningCheckBox.isChecked();
                refreshButton.toggle();
                UndoManager.commitGroup();
            }
        });
        new EditorTooltip(this.limitScanningCheckBox, EditorGlobals.localizeTooltip("Stops scanning after 2,000 files have been found"));
    }

    @Override
    public void setSelection(Array<ItemTreeNode> gdxArray) {
        this.audioNode = (SkeletonAudioTreeNode)gdxArray.first();
        this.pathField.setText(this.audioNode.skeletonModel.audioPath);
        this.limitScanningCheckBox.setChecked(EditorGlobals.editor.project.autoKey);
    }
}

