package com.ownProject.rigflow.editor.images;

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
import com.ownProject.rigflow.editor.tree.SkeletonImagesTreeNode;
import com.ownProject.rigflow.editor.ui.filebrowser.FileBrowseDialog;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class ImagesPropertyContainer extends TreePropertyContainer {
    ImageButton favoriteCheckedButton;
    ImageButton browseButton;
    ImageTextButton refreshButton;
    private ImageTextButton openButton;
    EditorTextField textField;
    public SkeletonImagesTreeNode skeletonModelImagesTreeNode;
    EditorCheckBox limitScanningCheckBox;
    private Table pathTable;

    public ImagesPropertyContainer() {
        this.label.setText(EditorGlobals.localize("Image Files"));
        this.textField = new EditorTextField("", "blank");
        String placeholder = "<" + EditorGlobals.localize("project") + ">";
        this.textField.setMessageText(placeholder);
        this.favoriteCheckedButton = EditorGlobals.createImageButton("favorite-checked", "left");
        this.browseButton = EditorGlobals.createImageButton("browse", "right");
        this.refreshButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Refresh"), "refresh");
        this.openButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Open"), "browse");
        this.limitScanningCheckBox = new EditorCheckBox(EditorGlobals.localize("Limit scanning"));
        Cell<Label> cell = (Cell)this.limitScanningCheckBox.getLabelCell().fillX().minWidth(0.0f);
        cell.getActor().setEllipsis(true);
        this.pathTable = new Table();
        this.pathTable.add(this.textField).expandX().fillX().minWidth(0.0f).padBottom(2.0f).padRight(-1.0f);
        this.pathTable.add(this.favoriteCheckedButton).padRight(-1.0f).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight).padBottom(-3.0f).padTop(-3.0f);
        this.pathTable.add(this.browseButton).size(EditorGlobals.iconButtonWidth, EditorGlobals.buttonHeight).padBottom(-3.0f).padTop(-3.0f).padRight(2.0f);
        PropertyGroupBox propertyGroupBox = new PropertyGroupBox();
        propertyGroupBox.addInnerRow(new PropertyGroupHeader("icon-options", EditorGlobals.localize("Options")), this.limitScanningCheckBox);
        propertyGroupBox.addLastRow(new PropertyGroupHeader("icon-imagePath", EditorGlobals.localize("Path#file")), this.pathTable);
        this.contentTable.add(propertyGroupBox).expandX().fillX().padLeft(-2.0f);
        this.contentTable.row();
        this.contentTable.add(EditorGlobals.rowTable(4, this.refreshButton, this.openButton));
        this.refreshButton.addListener(new ImagesPropertyContainerRefreshChangeListener(this));
        this.openButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        FileHandle file = ImagesPropertyContainer.this.skeletonModelImagesTreeNode.getFile();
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
                if (changeEvent.getTarget() != browseButton && changeEvent.getTarget() != favoriteCheckedButton) {
                    return;
                }
                FileHandle file = skeletonModelImagesTreeNode.fileHandle;
                String currentPath = file == null ? null : file.file().getAbsolutePath();
                new FileBrowseDialog(EditorGlobals.localize("Image Files"), null, null, null, RecentPathType.imagesDir, null, true, true, currentPath, changeEvent.getTarget() == browseButton) {
                    @Override
                    public FileHandle acceptFile(FileHandle fileHandle) {
                        UndoManager.beginGroup();
                        UndoManager.beginAndRecord(ImagesPropertyContainer.this.skeletonModelImagesTreeNode.skeletonModel);
                        ImagesPropertyContainer.this.skeletonModelImagesTreeNode.skeletonModel.imagesPath = fileHandle.path();
                        ImagesPropertyContainer.this.skeletonModelImagesTreeNode.skeletonModel.makeImagesPathRelative();
                        ImagesPropertyContainer.this.textField.setText(ImagesPropertyContainer.this.skeletonModelImagesTreeNode.skeletonModel.imagesPath);
                        ImagesPropertyContainer.this.skeletonModelImagesTreeNode.setExpanded(true);
                        ImagesPropertyContainer.this.skeletonModelImagesTreeNode.reloadAndWait(150, 250);
                        return fileHandle;
                    }
                };
            }
        });
        this.textField.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (keycode == Keys.ENTER || keycode == Keys.TAB) {
                    int loadsFinished = -77805;
                    UndoManager.beginAndRecord(skeletonModelImagesTreeNode.skeletonModel);
                    skeletonModelImagesTreeNode.skeletonModel.imagesPath = new FileHandle(textField.getText()).path();
                    skeletonModelImagesTreeNode.skeletonModel.makeImagesPathRelative();
                    textField.setText(skeletonModelImagesTreeNode.skeletonModel.imagesPath);
                    skeletonModelImagesTreeNode.loadAsync();
                    loadsFinished = AssetFolderTreeNode.waitForLoads(250, SkeletonImagesTreeNode.class) ? 1 : 0;
                    skeletonModelImagesTreeNode.skeletonModel.updateWorldTransform();
                    if (loadsFinished != 0) {
                        EditorGlobals.ui.assetManager.update(350);
                    }
                    skeletonModelImagesTreeNode.setExpanded(true);
                    EditorGlobals.tree.scrollToNode(skeletonModelImagesTreeNode);
                    if (keycode == Keys.ENTER) {
                        EditorGlobals.stage.setKeyboardFocus((Actor)null);
                    }
                }
                return true;
            }
        });
        this.limitScanningCheckBox.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                UndoManager.record(EditorGlobals.editor.project);
                EditorGlobals.editor.project.limitImageScanning = limitScanningCheckBox.isChecked();
                refreshButton.toggle();
                UndoManager.commitGroup();
            }
        });
        new EditorTooltip(this.limitScanningCheckBox, EditorGlobals.localizeTooltip("Stops scanning after 2,000 files have been found"));
    }

    @Override
    public void setSelection(Array<ItemTreeNode> nodes) {
        this.skeletonModelImagesTreeNode = (SkeletonImagesTreeNode)nodes.first();
        this.textField.setText(this.skeletonModelImagesTreeNode.skeletonModel.imagesPath);
        this.limitScanningCheckBox.setChecked(EditorGlobals.editor.project.limitImageScanning);
    }
}

