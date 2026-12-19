package com.ownProject.rigflow.editor.path;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.IntArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.weights.PathEditMode;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.ui.dialog.FloatingDialog;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;
import com.ownProject.rigflow.editor.ui.widget.ToggleCallback;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class PathEditDialog extends FloatingDialog {
    public PathAttachmentModel pathAttachmentModel;
    public PathEditMode pathEditMode;
    public ImageTextButton createButton;
    public ImageTextButton deleteButton;
    public ImageTextButton editPathNewButton;
    private Label vertexCountLabel;

    public PathEditDialog(ImageTextButton editPathButton) {
        super(EditorGlobals.localize("Edit Path"), editPathButton);
        this.vertexCountLabel = new Label("999", EditorGlobals.skin) {
            @Override
            public void act(float delta) {
                int vertexCount = pathAttachmentModel.vertices.size / 2;
                if (!pathAttachmentModel.closed) {
                    vertexCount -= 2;
                }
                this.setText(Integer.toString(Math.max(0, vertexCount)));
            }
        };
        this.createButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Create"), "editPathCreate");
        this.createButton.setChecked(true);
        this.deleteButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Delete"), "editPathDelete");
        this.editPathNewButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("New"), "editPathNew");
        new EditorButtonGroup(this.createButton, this.deleteButton, this.editPathNewButton);
        new EditorTooltip(this.editPathNewButton, EditorGlobals.localizeTooltip("Clears existing vertices and allows new vertices to be created easily"));
        new EditorTooltip(this.createButton, EditorGlobals.localizeTooltip("Create new vertices on the existing path"));
        new EditorTooltip(this.deleteButton, EditorGlobals.localizeTooltip("Delete existing vertices"));
        Table vertexCountTable = EditorGlobals.rowTable(4);
        vertexCountTable.add(EditorGlobals.localize("Vertices:"));
        vertexCountTable.add(this.vertexCountLabel);
        Table newButtonTable = EditorGlobals.rowTable(4);
        newButtonTable.add(this.editPathNewButton);
        Table toolTable = EditorGlobals.rowTable(4);
        toolTable.add(this.createButton);
        toolTable.add(this.deleteButton);
        Table contentTable = EditorGlobals.rowTable(4);
        contentTable.add(toolTable).row();
        contentTable.add(newButtonTable).row();
        contentTable.add(vertexCountTable).padTop(-4.0f);
        this.add(contentTable);
        this.pack();
        this.createButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!createButton.isChecked()) {
                    return;
                }
                EditorGlobals.editor.selectionMgr.setSelectionBox(pathEditMode.createSelectionBox, true, true);
            }
        });
        this.deleteButton.addListener(new ClickListener() {
            private boolean wasChecked;

            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                this.wasChecked = deleteButton.isChecked();
                return super.touchDown(inputEvent, x, y, pointer, button);
            }

            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (!this.wasChecked) {
                    return;
                }
                deleteSelectedVertices();
            }
        });
        this.deleteButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!deleteButton.isChecked()) {
                    return;
                }
                pathEditMode.setSelectionBox(pathEditMode.deleteSelectionBox, true, true);
            }
        });
        this.editPathNewButton.addListener(new ClickListener() {
            private boolean wasChecked;

            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                this.wasChecked = editPathNewButton.isChecked();
                return super.touchDown(inputEvent, x, y, pointer, button);
            }

            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (!this.wasChecked) {
                    return;
                }
                pathEditMode.newPathSelectionBox.finishHull();
            }
        });
        this.editPathNewButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!editPathNewButton.isChecked()) {
                    pathEditMode.newPathSelectionBox.finishHull();
                    return;
                }
                UndoManager.beginGroup();
                VertexAttachmentModel.confirmRemoveWeights(pathAttachmentModel, new ToggleCallback() {
                    @Override
                    public void onToggle(boolean confirmed) {
                        if (!confirmed) {
                            if (PathEditDialog.this.pathEditMode.selectionBox == PathEditDialog.this.pathEditMode.createSelectionBox) {
                                PathEditDialog.this.createButton.toggle();
                            } else if (PathEditDialog.this.pathEditMode.selectionBox == PathEditDialog.this.pathEditMode.deleteSelectionBox) {
                                PathEditDialog.this.deleteButton.toggle();
                            }
                            return;
                        }
                        PathEditDialog.this.pathEditMode.newPathSelectionBox.startNewPath(PathEditDialog.this.pathAttachmentModel);
                        PathEditDialog.this.pathEditMode.setSelectionBox(PathEditDialog.this.pathEditMode.newPathSelectionBox, true, true);
                    }
                });
            }
        });
    }

    public void deleteSelectedVertices() {
        UndoManager.beginGroup();
        this.pathEditMode.deleteSelectionBox.activeTarget = this.pathAttachmentModel;
        IntArray vertexIndices = new IntArray();
        int selectedCount = this.pathEditMode.selectedVertices.size;
        for (int j = 0; j < selectedCount; ++j) {
            vertexIndices.add(this.pathEditMode.selectedVertices.get(j).vertexIndex);
        }
        this.pathEditMode.deleteSelectionBox.deleteVertices(vertexIndices);
        this.pathEditMode.deleteSelectionBox.updateMesh();
        this.pathEditMode.clear();
        UndoManager.commitGroup();
    }
}

