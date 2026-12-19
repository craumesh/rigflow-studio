package com.ownProject.rigflow.editor.mesh;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.ShortArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.weights.AutoWeightsCalculator;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.tool.TransformSelectionBox;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.ToggleCallback;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class MeshEditToolbar extends MeshEditSubPanel {
    public ImageTextButton modifyButton;
    public ImageTextButton createButton;
    public ImageTextButton deleteButton;
    public ImageTextButton editMeshNewButton;
    public ImageTextButton resetButton;
    public ImageTextButton generateButton;
    public ImageTextButton traceButton;
    public EditorCheckBox deformedCheckBox;
    public EditorCheckBox dimCheckBox;
    public EditorCheckBox isolateCheckBox;
    public EditorCheckBox trianglesCheckBox;
    private Label vertexCountLabel;
    final MeshEditDialog meshEditDialog;

    public MeshEditToolbar(MeshEditDialog dialog) {
        this.meshEditDialog = dialog;
        this.vertexCountLabel = new Label("", EditorGlobals.skin) {
            @Override
            public void act(float delta) {
                this.setText(Integer.toString(meshEditDialog.meshAttachmentModel.vertices.size / 2));
            }
        };
        this.modifyButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Modify"), "editMeshModify");
        this.modifyButton.setChecked(true);
        this.createButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Create"), "editMeshCreate");
        this.deleteButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Delete"), "editMeshDelete");
        this.editMeshNewButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("New"), "editMeshNew");
        this.resetButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Reset"), "reset");
        this.generateButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Generate"), "editMeshGenerate");
        this.traceButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Trace"), "editMeshTrace");
        new EditorButtonGroup(this.modifyButton, this.createButton, this.deleteButton, this.editMeshNewButton);
        this.dimCheckBox = new EditorCheckBox(EditorGlobals.localize("Dim"));
        this.isolateCheckBox = new EditorCheckBox(EditorGlobals.localize("Isolate"));
        this.trianglesCheckBox = new EditorCheckBox(EditorGlobals.localize("Triangles"));
        this.trianglesCheckBox.setChecked(true);
        this.deformedCheckBox = new EditorCheckBox(EditorGlobals.localize("Deformed"));
        this.deformedCheckBox.setChecked(true);
        new EditorTooltip(this.resetButton, EditorGlobals.localizeTooltip("Resets the vertices to the four corners"), "Edit Mesh - Reset");
        new EditorTooltip(this.generateButton, EditorGlobals.localizeTooltip("Generate new vertices within the mesh"), "Edit Mesh - Generate");
        new EditorTooltip(this.traceButton, EditorGlobals.localizeTooltip("Automatically places vertices around the edges of the image"), "Edit Mesh - Trace");
        new EditorTooltip(this.editMeshNewButton, EditorGlobals.localizeTooltip("Clears existing vertices and allows new edge vertices to be created easily"), "Edit Mesh - New");
        new EditorTooltip(this.modifyButton, EditorGlobals.localizeTooltip("Move vertices to adjust UVs"), "Edit Mesh - Modify");
        new EditorTooltip(this.createButton, EditorGlobals.localizeTooltip("Create vertices and edges"), "Edit Mesh - Create");
        new EditorTooltip(this.deleteButton, EditorGlobals.localizeTooltip("Delete vertices and edges"), "Edit Mesh - Delete");
        new EditorTooltip(this.deformedCheckBox, EditorGlobals.localizeTooltip("Edit the mesh with deformation applied"), "Edit Mesh - Deformed");
        new EditorTooltip(this.dimCheckBox, EditorGlobals.localizeTooltip("Darkens the image to make the mesh easier to see"), "Edit Mesh - Dim");
        new EditorTooltip(this.isolateCheckBox, EditorGlobals.localizeTooltip("Hides all other attachments"), "Edit Mesh - Isolate");
        new EditorTooltip(this.trianglesCheckBox, EditorGlobals.localizeTooltip("Triangle lines can be hidden to see internal edges more easily"), "Edit Mesh - Triangles");
        Table infoRow = EditorGlobals.rowTable(4);
        infoRow.add(EditorGlobals.localize("Vertices:"));
        infoRow.add(this.vertexCountLabel);
        infoRow.add(this.deformedCheckBox).spaceLeft(10.0f);
        Table displayRow = EditorGlobals.rowTable(4);
        displayRow.add(this.trianglesCheckBox);
        displayRow.add(this.dimCheckBox).spaceLeft(10.0f);
        displayRow.add(this.isolateCheckBox).spaceLeft(10.0f);
        Table actionRow = EditorGlobals.rowTable(4);
        actionRow.add(this.editMeshNewButton);
        actionRow.add(this.resetButton);
        actionRow.add(this.generateButton);
        actionRow.add(this.traceButton);
        Table modeRow = EditorGlobals.rowTable(4);
        modeRow.add(this.modifyButton);
        modeRow.add(this.createButton);
        modeRow.add(this.deleteButton);
        this.pad(0.0f, 7.0f, 4.0f, 7.0f);
        this.defaults().space(4.0f);
        this.add(modeRow).row();
        this.add(actionRow).row();
        this.add(displayRow).padTop(-1.0f).row();
        this.add(infoRow).padTop(-5.0f);
        this.generateButton.addListener(new GenerateChangeListener(this));
        this.createButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!createButton.isChecked()) {
                    return;
                }
                meshEditDialog.meshEditMode.setSelectionBox(meshEditDialog.meshEditMode.createSelectionBox, true, true);
                meshEditDialog.meshEditMode.canSelectVertices = false;
                meshEditDialog.meshEditMode.clear();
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
                meshEditDialog.deleteSelectedVertices();
            }
        });
        this.deleteButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!deleteButton.isChecked()) {
                    return;
                }
                meshEditDialog.meshEditMode.setSelectionBox(meshEditDialog.meshEditMode.deleteSelectionBox, true, true);
                meshEditDialog.meshEditMode.canSelectVertices = true;
            }
        });
        this.modifyButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!modifyButton.isChecked()) {
                    return;
                }
                meshEditDialog.meshEditMode.setSelectionBox(meshEditDialog.meshEditMode.translateSelectionBox, true, true);
                meshEditDialog.meshEditMode.canSelectVertices = true;
            }
        });
        this.editMeshNewButton.addListener(new ClickListener() {
            private boolean wasChecked;

            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                this.wasChecked = editMeshNewButton.isChecked();
                return super.touchDown(inputEvent, x, y, pointer, button);
            }

            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (!this.wasChecked) {
                    return;
                }
                meshEditDialog.meshEditMode.newHullSelectionBox.tryFinishHull();
            }
        });
        this.editMeshNewButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!editMeshNewButton.isChecked()) {
                    meshEditDialog.meshEditMode.newHullSelectionBox.finishHull();
                    return;
                }
                UndoManager.beginGroup();
                VertexAttachmentModel.confirmRemoveWeights(meshEditDialog.meshAttachmentModel, new ToggleCallback() {
                    @Override
                    public void onToggle(boolean confirmed) {
                        if (!confirmed) {
                            if (MeshEditToolbar.this.meshEditDialog.meshEditMode.selectionBox == MeshEditToolbar.this.meshEditDialog.meshEditMode.translateSelectionBox) {
                                MeshEditToolbar.this.modifyButton.toggle();
                            } else if (MeshEditToolbar.this.meshEditDialog.meshEditMode.selectionBox == MeshEditToolbar.this.meshEditDialog.meshEditMode.createSelectionBox) {
                                MeshEditToolbar.this.createButton.toggle();
                            } else if (MeshEditToolbar.this.meshEditDialog.meshEditMode.selectionBox == MeshEditToolbar.this.meshEditDialog.meshEditMode.deleteSelectionBox) {
                                MeshEditToolbar.this.deleteButton.toggle();
                            }
                            return;
                        }
                        MeshEditToolbar.this.meshEditDialog.meshAttachmentModel.resetToQuad();
                        MeshEditToolbar.this.meshEditDialog.meshEditMode.newHullSelectionBox.startNewHull(MeshEditToolbar.this.meshEditDialog.meshAttachmentModel);
                        MeshEditToolbar.this.meshEditDialog.meshEditMode.setSelectionBox(MeshEditToolbar.this.meshEditDialog.meshEditMode.newHullSelectionBox, true, true);
                        MeshEditToolbar.this.meshEditDialog.meshEditMode.canSelectVertices = false;
                    }
                });
            }
        });
        this.deformedCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                meshEditDialog.meshEditMode.newHullSelectionBox.finishHull();
                if (meshEditDialog.meshEditMode.selectionBox instanceof TransformSelectionBox) {
                    ((TransformSelectionBox)meshEditDialog.meshEditMode.selectionBox).resetOrigin(true);
                }
                meshEditDialog.meshEditMode.onSelectionChanged();
            }
        });
        this.resetButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                meshEditDialog.meshEditMode.newHullSelectionBox.finishHull();
                UndoManager.beginGroup();
                VertexAttachmentModel.confirmRemoveWeights(meshEditDialog.meshAttachmentModel, new ToggleCallback() {
                    @Override
                    public void onToggle(boolean confirmed) {
                        if (!confirmed) {
                            return;
                        }
                        MeshEditToolbar.this.meshEditDialog.meshAttachmentModel.resetToQuad();
                    }
                });
            }
        });
        this.traceButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                meshEditDialog.meshEditMode.newHullSelectionBox.finishHull();
                UndoManager.beginGroup();
                int undoCheckpoint = UndoManager.getLatestRecordId();
                VertexAttachmentModel.confirmRemoveWeights(meshEditDialog.meshAttachmentModel, new ToggleCallback() {
                    @Override
                    public void onToggle(boolean confirmed) {
                        if (!confirmed) {
                            return;
                        }
                        MeshEditToolbar.this.meshEditDialog.meshTracePanel.undoCheckpoint = undoCheckpoint;
                        MeshEditToolbar.this.meshEditDialog.slideToPanel(MeshEditToolbar.this.meshEditDialog.meshTracePanel, false);
                    }
                });
            }
        });
    }

    @Override
    public void onShow() {
        if (this.meshEditDialog.meshEditMode.selectionBox instanceof TransformSelectionBox) {
            ((TransformSelectionBox)this.meshEditDialog.meshEditMode.selectionBox).resetOrigin(true);
        }
        this.meshEditDialog.setTitle(EditorGlobals.localize("Edit Mesh"));
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        boolean disabled = !this.meshEditDialog.isEditingDeformed();
        this.isolateCheckBox.setDisabled(disabled);
        super.draw(batch, parentAlpha);
    }

    static final class GenerateChangeListener extends ChangeListener {
        final MeshEditToolbar toolbar;

        GenerateChangeListener(MeshEditToolbar meshEditToolbar) {
            this.toolbar = meshEditToolbar;
        }

        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            if (this.toolbar.meshEditDialog.meshAttachmentModel.vertices.size >> 1 >= VertexAttachmentModel.maxVertexCount) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("The maximum number of vertices has been reached."));
                return;
            }
            UndoManager.beginGroup();
            VertexAttachmentModel.confirmRemoveWeights(this.toolbar.meshEditDialog.meshAttachmentModel, new ToggleCallback() {
                @Override
                public void onToggle(boolean confirmed) {
                    if (!confirmed) {
                        return;
                    }
                    toolbar.meshEditDialog.meshEditMode.clear();
                    toolbar.meshEditDialog.meshEditMode.newHullSelectionBox.finishHull();
                    toolbar.meshEditDialog.meshEditMode.clear();
                    Runnable runnable = new Runnable() {
                        @Override
                        public void run() {
                            UndoManager.record(GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel);
                            UndoManager.record(GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.regionUvs);
                            UndoManager.record(GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.edges);
                            UndoManager.record(GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.triangles);
                            UndoManager.record(GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.fullSyncAction);
                            UndoManager.record(GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.vertices);
                            for (MeshAttachmentModel linkedMesh : GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.linkedMeshes) {
                                UndoManager.record(linkedMesh);
                            }
                            AutoWeightsCalculator autoWeightsCalculator = new AutoWeightsCalculator();
                            ShortArray triangles;
                            try {
                                triangles = autoWeightsCalculator.generateMeshVertices(GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel);
                                if (triangles == null) {
                                    EditorGlobals.logError("The maximum number of vertices has been reached.");
                                    EditorGlobals.ui.showToast(EditorGlobals.localize("The maximum number of vertices has been reached."));
                                    return;
                                }
                            }
                            catch (Throwable e) {
                                EditorGlobals.logError("Mesh vertices could not be computed:", e);
                                EditorGlobals.ui.showToast(EditorGlobals.localize("Sorry, mesh vertices could not be computed."));
                                return;
                            }
                            float imageWidth = GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.getImageWidth();
                            float imageHeight = GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.getImageHeight();
                            GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.vertices.size = 0;
                            int uvCount = GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.regionUvs.size;
                            for (int j = 0; j < uvCount; j += 2) {
                                float vertexX = imageWidth * GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.regionUvs.get(j);
                                float vertexY = imageHeight * (1.0f - GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.regionUvs.get(j + 1));
                                GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.vertices.add(vertexX);
                                GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.vertices.add(vertexY);
                            }
                            GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.resetWeights();
                            GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.weights.addBone(GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.slot.bone, 1.0f, false);
                            GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.updateAttachment();
                            GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.triangles.size = 0;
                            GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.triangles.addAll(triangles);
                            GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.triangles.shrink();
                            GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.updateTriangleOrder();
                            GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.clearTriangleEdges();
                            GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.weights.updateBindingsFromSetup();
                            GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel.updateAttachment();
                            autoWeightsCalculator.triangleMetrics.restoreOrientation(GenerateChangeListener.this.toolbar.meshEditDialog.meshAttachmentModel);
                            UndoManager.commitGroup();
                        }
                    };
                    if (toolbar.meshEditDialog.meshAttachmentModel.regionUvs.size > 4000) {
                        EditorGlobals.ui.runWithProgressDialog(EditorGlobals.localize("Generate Vertices"), EditorGlobals.localize("Generating mesh vertices, please wait..."), true, false, runnable);
                    } else {
                        runnable.run();
                    }
                }
            });
        }
    }
}
