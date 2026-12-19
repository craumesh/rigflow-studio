package com.ownProject.rigflow.editor.mesh;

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
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.path.PolygonEditMode;
import com.ownProject.rigflow.editor.ui.dialog.FloatingDialog;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;
import com.ownProject.rigflow.editor.ui.widget.ToggleCallback;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class PolygonEditToolbar extends FloatingDialog {
    public final VertexAttachmentModel vertexAttachmentModel;
    public PolygonEditMode polygonEditMode;
    public ImageTextButton createButton;
    public ImageTextButton deleteButton;
    public ImageTextButton editButton;
    private Label vertexCountLabel;

    public PolygonEditToolbar(VertexAttachmentModel attachment, ImageTextButton toggleButton) {
        super(attachment instanceof BoundingBoxAttachmentModel ? EditorGlobals.localize("Edit Bounding Box") : EditorGlobals.localize("Edit Clipping"), toggleButton);
        this.vertexAttachmentModel = attachment;
        this.vertexCountLabel = new Label("999", EditorGlobals.skin) {
            @Override
            public void act(float delta) {
                this.setText(Integer.toString(vertexAttachmentModel.vertices.size / 2));
            }
        };
        String iconPrefix = this.vertexAttachmentModel instanceof BoundingBoxAttachmentModel ? "Bounds" : "Clipping";
        this.createButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Create"), "edit" + iconPrefix + "Create");
        this.createButton.setChecked(true);
        this.deleteButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Delete"), "edit" + iconPrefix + "Delete");
        this.editButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("New"), "edit" + iconPrefix + "New");
        new EditorButtonGroup(this.createButton, this.deleteButton, this.editButton);
        new EditorTooltip(this.editButton, EditorGlobals.localizeTooltip("Clears existing vertices and allows new vertices to be created easily"));
        new EditorTooltip(this.createButton, EditorGlobals.localizeTooltip("Create new vertices on the existing polygon"));
        new EditorTooltip(this.deleteButton, EditorGlobals.localizeTooltip("Delete existing vertices"));
        Table table = EditorGlobals.rowTable(4);
        table.add(EditorGlobals.localize("Vertices:"));
        table.add(this.vertexCountLabel);
        Table newRow = EditorGlobals.rowTable(4);
        newRow.add(this.editButton);
        Table createDeleteRow = EditorGlobals.rowTable(4);
        createDeleteRow.add(this.createButton);
        createDeleteRow.add(this.deleteButton);
        Table content = EditorGlobals.rowTable(4);
        content.add(createDeleteRow).row();
        content.add(newRow).row();
        content.add(table).padTop(-4.0f);
        this.add(content);
        this.pack();
        if (this.getWidth() < 228.0f) {
            this.setWidth(228.0f);
        }
        this.createButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!createButton.isChecked()) {
                    return;
                }
                EditorGlobals.editor.selectionMgr.setSelectionBox(polygonEditMode.createSelectionBox, true, true);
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
                polygonEditMode.setSelectionBox(polygonEditMode.deleteSelectionBox, true, true);
            }
        });
        this.editButton.addListener(new ClickListener() {
            private boolean wasChecked;

            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                this.wasChecked = editButton.isChecked();
                return super.touchDown(inputEvent, x, y, pointer, button);
            }

            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (!this.wasChecked) {
                    return;
                }
                polygonEditMode.newSelectionBox.finishHull();
            }
        });
        this.editButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!editButton.isChecked()) {
                    polygonEditMode.newSelectionBox.finishHull();
                    return;
                }
                UndoManager.beginGroup();
                VertexAttachmentModel.confirmRemoveWeights(vertexAttachmentModel, new ToggleCallback() {
                    @Override
                    public void onToggle(boolean enabled) {
                        if (!enabled) {
                            if (PolygonEditToolbar.this.polygonEditMode.selectionBox == PolygonEditToolbar.this.polygonEditMode.createSelectionBox) {
                                PolygonEditToolbar.this.createButton.toggle();
                            } else if (PolygonEditToolbar.this.polygonEditMode.selectionBox == PolygonEditToolbar.this.polygonEditMode.deleteSelectionBox) {
                                PolygonEditToolbar.this.deleteButton.toggle();
                            }
                            return;
                        }
                        PolygonEditToolbar.this.polygonEditMode.newSelectionBox.startHull(PolygonEditToolbar.this.vertexAttachmentModel);
                        PolygonEditToolbar.this.polygonEditMode.setSelectionBox(PolygonEditToolbar.this.polygonEditMode.newSelectionBox, true, true);
                    }
                });
            }
        });
    }

    public void deleteSelectedVertices() {
        UndoManager.beginGroup();
        this.polygonEditMode.deleteSelectionBox.activeTarget = this.vertexAttachmentModel;
        IntArray selectedIndices = new IntArray();
        int selectionCount = this.polygonEditMode.selectedVertices.size;
        for (int j = 0; j < selectionCount; ++j) {
            selectedIndices.add(this.polygonEditMode.selectedVertices.get(j).vertexIndex);
        }
        this.polygonEditMode.deleteSelectionBox.deleteVertices(selectedIndices);
        this.polygonEditMode.deleteSelectionBox.updateMesh();
        this.polygonEditMode.clear();
        UndoManager.commitGroup();
    }
}

