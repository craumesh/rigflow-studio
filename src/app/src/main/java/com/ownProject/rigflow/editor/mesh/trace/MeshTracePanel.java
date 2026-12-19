package com.ownProject.rigflow.editor.mesh.trace;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.EventListener;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.action.DeferredAction;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ui.AnimatedProgressBar;
import com.ownProject.rigflow.editor.images.ImageFileItem;
import com.ownProject.rigflow.editor.mesh.MeshEditDialog;
import com.ownProject.rigflow.editor.mesh.MeshEditSubPanel;
import com.ownProject.rigflow.editor.mesh.weights.MeshOrientationSnapshot;
import com.ownProject.rigflow.editor.properties.PropertyGroupBox;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.tool.TransformSelectionBox;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class MeshTracePanel extends MeshEditSubPanel {
    private ImageTextButton refreshButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Refresh"), "refresh");
    ImageTextButton cancelButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel");
    ImageTextButton okButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("OK"), "ok");
    private NumericSlider complexitySlider = new NumericSlider("complexity", 0.0f, 100.0f, 0.01f, "blank", "noTrackRoundFill");
    private NumericSlider concavitySlider = new NumericSlider("concavity", 0.0f, 100.0f, 0.01f, "blank", "noTrackRoundFill");
    private NumericSlider refineSlider = new NumericSlider("refine", 0.0f, 100.0f, 0.01f, "blank", "noTrackRoundFill");
    private NumericSlider alphaSlider = new NumericSlider("alpha", 0.0f, 254.0f, 1.0f, "blank", "noTrackRoundFill");
    private NumericSlider paddingSlider = new NumericSlider("padding", 0.0f, 2.0f, 0.01f, "blank", "noTrackRoundFill");
    Label vertexCountLabel = new Label("", EditorGlobals.skin);
    AnimatedProgressBar progressSlider = new AnimatedProgressBar(0.0f, 1.0f, 1.0E-4f, false);
    Action fadeAction;
    public int undoCheckpoint = -1;
    private SelectionBox previousSelectionBox;
    MeshOrientationSnapshot triangleMetrics;
    PolygonTracer polygonTracer;
    final DeferredAction cancelAction = new DeferredAction(false) {
        @Override
        public void execute() {
            cancelButton.toggle();
        }
    };
    final MeshEditDialog meshEditDialog;

    public MeshTracePanel(MeshEditDialog dialog) {
        this.meshEditDialog = dialog;
        this.complexitySlider.bgSeparatorVertDrawable = null;
        this.complexitySlider.setValue(20.0f);
        this.concavitySlider.bgSeparatorVertDrawable = null;
        this.concavitySlider.setValue(50.0f);
        this.refineSlider.bgSeparatorVertDrawable = null;
        this.refineSlider.setValue(50.0f);
        this.alphaSlider.bgSeparatorVertDrawable = null;
        this.alphaSlider.isIntegerOnly = true;
        this.alphaSlider.setValue(8.0f);
        this.paddingSlider.bgSeparatorVertDrawable = null;
        this.paddingSlider.setValue(0.0f);
        this.paddingSlider.minValue = -999.0f;
        this.paddingSlider.maxValue = 999.0f;
        this.progressSlider.getStyle().background = null;
        NinePatchDrawable optionsBox = (NinePatchDrawable)EditorGlobals.skin.newDrawable(this.progressSlider.getStyle().knobBefore);
        float knobHeight = 2.0f;
        optionsBox.setMinHeight(knobHeight);
        NinePatch patch = optionsBox.getPatch();
        patch.getColor().a = 0.0f;
        this.progressSlider.getStyle().knobBefore = (Drawable)optionsBox;
        this.progressSlider.isIndeterminate = true;
        this.progressSlider.barOffsetY = 0.0f;
        this.progressSlider.barHeightOffset = 0.0f;
        this.progressSlider.animationSpeed = 1.5f;
        this.progressSlider.pulseAlpha = 0.6f;
        new EditorTooltip(this.complexitySlider, EditorGlobals.localizeTooltip("The number of vertices used to surround the shape"));
        new EditorTooltip(this.concavitySlider, EditorGlobals.localizeTooltip("Prioritizes placing vertices into concave areas of the shape"));
        new EditorTooltip(this.refineSlider, EditorGlobals.localizeTooltip("The time and effort to spend finding an optimal solution"));
        new EditorTooltip(this.alphaSlider, EditorGlobals.localizeTooltip("Pixels with alpha values below this threshold are ignored"));
        new EditorTooltip(this.paddingSlider, EditorGlobals.localizeTooltip("Adds space around the shape"));
        PropertyGroupBox propertyGroupBox = new PropertyGroupBox();
        Actor[] actors = new Actor[]{this.complexitySlider};
        Actor detailLabel = EditorGlobals.createLabel(EditorGlobals.localize("Detail"));
        propertyGroupBox.addRow(false, detailLabel, actors).prefWidth(400.0f);
        actors = new Actor[]{this.concavitySlider};
        Actor concavityLabel = EditorGlobals.createLabel(EditorGlobals.localize("Concavity"));
        propertyGroupBox.addRow(false, concavityLabel, actors);
        actors = new Actor[]{this.refineSlider};
        Actor refineLabel = EditorGlobals.createLabel(EditorGlobals.localize("Refinement"));
        propertyGroupBox.addRow(false, refineLabel, actors);
        Container<Actor> paddingContainer = new Container<>(EditorGlobals.createLabel(EditorGlobals.localize("Padding")));
        actors = new Actor[]{this.alphaSlider, paddingContainer, this.paddingSlider};
        Actor alphaLabel = EditorGlobals.createLabel(EditorGlobals.localize("Alpha threshold"));
        propertyGroupBox.addRow(true, alphaLabel, actors);
        Table table = (Table)propertyGroupBox.getChildren().peek();
        Cell cell = (Cell)propertyGroupBox.getCell(table);
        cell.setActor(table).expandX().fill();
        table.getCell(paddingContainer).fill().pad(-1.0f, 0.0f, 1.0f, 0.0f);
        Drawable paddingBackground = EditorGlobals.skin.newDrawable("white", new Color(0x585858FF));
        paddingContainer.setBackground(paddingBackground);
        paddingContainer.pad(0.0f, 10.0f, 1.0f, 6.0f).fill();
        Table buttonRow = EditorGlobals.rowTable(4);
        buttonRow.add(this.refreshButton);
        buttonRow.add(EditorGlobals.localize("Vertices:")).padBottom(2.0f).spaceLeft(12.0f);
        buttonRow.add(this.vertexCountLabel).padBottom(2.0f).expandX().left();
        buttonRow.add(this.cancelButton);
        buttonRow.add(this.okButton);
        this.pad(1.0f, 8.0f, 7.0f, 8.0f);
        this.defaults().space(7.0f);
        this.add(propertyGroupBox).row();
        this.add(buttonRow).fillX();
        EventListener refreshListener = new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                retrace();
            }
        };
        this.complexitySlider.addListener(refreshListener);
        this.concavitySlider.addListener(refreshListener);
        this.refineSlider.addListener(refreshListener);
        this.alphaSlider.addListener(refreshListener);
        this.paddingSlider.addListener(refreshListener);
        this.refreshButton.addListener(refreshListener);
        this.cancelButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                rollbackChanges();
                meshEditDialog.slideToPanel(meshEditDialog.meshEditToolbar, true);
            }
        });
        this.okButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!meshEditDialog.meshAttachmentModel.triangulate()) {
                    rollbackChanges();
                } else {
                    meshEditDialog.meshAttachmentModel.updateAttachment();
                    triangleMetrics.restoreOrientation(meshEditDialog.meshAttachmentModel);
                    UndoManager.unrecord(cancelAction);
                    UndoManager.commitGroup();
                }
                meshEditDialog.slideToPanel(meshEditDialog.meshEditToolbar, true);
            }
        });
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        this.progressSlider.setBounds(0.0f, 0.0f, this.getWidth() - 2.0f, 2.0f);
    }

    @Override
    public void onShow() {
        this.meshEditDialog.meshEditMode.newHullSelectionBox.finishHull();
        this.previousSelectionBox = this.meshEditDialog.meshEditMode.takeActiveSelectionBox();
        this.meshEditDialog.meshEditMode.setSelectionBox(this.meshEditDialog.meshEditMode.attachmentSelectionBox, false, true);
        if (this.meshEditDialog.meshEditMode.selectionBox instanceof TransformSelectionBox) {
            ((TransformSelectionBox)this.meshEditDialog.meshEditMode.selectionBox).resetOrigin(true);
        }
        this.meshEditDialog.setTitle(EditorGlobals.localize("Edit Mesh") + ": " + EditorGlobals.localize("Trace"));
        this.triangleMetrics = new MeshOrientationSnapshot(this.meshEditDialog.meshAttachmentModel);
        this.meshEditDialog.meshAttachmentModel.resetToQuad();
        UndoManager.record(this.cancelAction);
        if (this.polygonTracer != null) {
            this.polygonTracer.shutdown();
        }
        FileHandle imageFile;
        if (this.meshEditDialog.meshAttachmentModel.imageFileItem == null) {
            imageFile = null;
        } else {
            ImageFileItem imageFileItem = this.meshEditDialog.meshAttachmentModel.imageFileItem;
            FileHandle file = imageFileItem.folderNode.fileHandle;
            imageFile = file == null ? null : file.child(imageFileItem.relativePath);
        }
        this.polygonTracer = imageFile == null ? new PolygonTracer(new Pixmap(10, 10, Format.RGBA8888)) : new PolygonTracer(imageFile) {
            @Override
            public void onImageLoadFailed() {
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        EditorGlobals.ui.showStickyToast(EditorGlobals.localize("The image file could not be read."));
                        MeshTracePanel.this.cancelButton.toggle();
                    }
                });
            }
        };
        this.retrace();
    }

    @Override
    public void onHide() {
        this.meshEditDialog.meshEditMode.restoreSelectionBox(this.previousSelectionBox);
        this.polygonTracer.shutdown();
        this.polygonTracer = null;
    }

    public void rollbackChanges() {
        if (this.undoCheckpoint != -1) {
            UndoManager.rollbackTo(this.undoCheckpoint);
            UndoManager.clearRedo();
        }
        this.undoCheckpoint = -1;
    }

    public void retrace() {
        this.meshEditDialog.meshEditMode.clear();
        if (!this.progressSlider.hasParent()) {
            this.progressSlider.elapsed = 0.2f;
        }
        this.addActor(this.progressSlider);
        this.progressSlider.removeAction(this.fadeAction);
        this.fadeAction = Actions.fadeIn(0.1f, Interpolation.fade);
        this.progressSlider.addAction(this.fadeAction);
        boolean disabled = true;
        this.okButton.setDisabled(disabled);
        PolygonTracer tracer = this.polygonTracer;
        tracer.startTrace((int)this.alphaSlider.value, this.paddingSlider.value, this.complexitySlider.value / 100.0f, this.concavitySlider.value / 100.0f, this.refineSlider.value / 100.0f, true, true, true, new Listener(this, tracer));
    }

    static final class Listener extends PolygonTraceListener {
        final FloatArray polygon = new FloatArray();
        final FloatArray pendingPolygon = new FloatArray();
        private long lastPostedFrameId;
        private Runnable updateMeshTask = new Runnable() {
            @Override
            public void run() {
                if (meshTracePanel.undoCheckpoint == -1) {
                    return;
                }
                if (polygonTracer != meshTracePanel.polygonTracer) {
                    return;
                }
                int imageWidth = polygonTracer.width;
                int imageHeight = polygonTracer.height;
                synchronized (pendingPolygon) {
                    polygon.size = 0;
                    polygon.addAll(pendingPolygon);
                }
                int polygonLength = polygon.size;
                meshTracePanel.meshEditDialog.meshAttachmentModel.hullLength = polygonLength;
                meshTracePanel.meshEditDialog.meshAttachmentModel.edges.size = 0;
                meshTracePanel.meshEditDialog.meshAttachmentModel.edges.add(0, polygonLength - 2);
                int lastEdgeStart = polygonLength - 2;
                for (int j = 0; j < lastEdgeStart; j += 2) {
                    meshTracePanel.meshEditDialog.meshAttachmentModel.edges.add(j, j + 2);
                }
                meshTracePanel.meshEditDialog.meshAttachmentModel.regionUvs.size = 0;
                meshTracePanel.meshEditDialog.meshAttachmentModel.vertices.size = 0;
                for (int j = 0; j < polygonLength; j += 2) {
                    float vertexX = polygon.get(j);
                    float vertexY = polygon.get(j + 1);
                    meshTracePanel.meshEditDialog.meshAttachmentModel.regionUvs.add(vertexX / imageWidth, vertexY / imageHeight);
                    meshTracePanel.meshEditDialog.meshAttachmentModel.vertices.add(vertexX, imageHeight - vertexY);
                }
                meshTracePanel.meshEditDialog.meshAttachmentModel.resetWeights();
                meshTracePanel.meshEditDialog.meshAttachmentModel.weights.addBone(meshTracePanel.meshEditDialog.meshAttachmentModel.slot.bone, 1.0f, false);
                meshTracePanel.meshEditDialog.meshAttachmentModel.triangles.size = 0;
                meshTracePanel.meshEditDialog.meshAttachmentModel.clearTriangleEdges();
                meshTracePanel.meshEditDialog.meshAttachmentModel.updateAttachment();
                int vertexCount = polygon.size >> 1;
                Label label = meshTracePanel.vertexCountLabel;
                if (!label.textEquals(Integer.toString(vertexCount))) {
                    label.setText(vertexCount);
                }
            }
        };
        final PolygonTracer polygonTracer;
        final MeshTracePanel meshTracePanel;

        Listener(MeshTracePanel panel, PolygonTracer tracer) {
            this.meshTracePanel = panel;
            this.polygonTracer = tracer;
        }

        @Override
        public void onInitialPolygon(PolygonTraceWorker worker, FloatArray polygon) {
            this.publishPolygon(polygon, false);
        }

        @Override
        public void onProgress(PolygonTraceWorker worker, FloatArray polygon, float score, int iteration) {
            this.publishPolygon(polygon, false);
        }

        @Override
        public void onComplete(PolygonTraceWorker worker, FloatArray polygon, float score) {
            this.publishPolygon(polygon, true);
            if (this.polygonTracer.threadPoolExecutor.getQueue().isEmpty()) {
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        meshTracePanel.okButton.setDisabled(false);
                        meshTracePanel.progressSlider.removeAction(meshTracePanel.fadeAction);
                        meshTracePanel.fadeAction = Actions.sequence(Actions.fadeOut(0.3f, Interpolation.fade), Actions.removeActor());
                        meshTracePanel.progressSlider.addAction(meshTracePanel.fadeAction);
                    }
                });
            }
        }

        private void publishPolygon(FloatArray polygon, boolean isFinal) {
            synchronized (this.pendingPolygon) {
                this.pendingPolygon.size = 0;
                this.pendingPolygon.addAll(polygon);
            }
            long frameId = Gdx.graphics.getFrameId();
            if (!isFinal && this.lastPostedFrameId == frameId) {
                return;
            }
            this.lastPostedFrameId = frameId;
            Gdx.app.postRunnable(this.updateMeshTask);
        }

        @Override
        public void onError(PolygonTraceWorker worker, Throwable throwable) {
            EditorGlobals.logError("Tracing failed.", throwable);
            if (this.polygonTracer.threadPoolExecutor.getQueue().isEmpty()) {
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        meshTracePanel.progressSlider.removeAction(meshTracePanel.fadeAction);
                        meshTracePanel.fadeAction = Actions.sequence(Actions.fadeOut(0.3f, Interpolation.fade), Actions.removeActor());
                        meshTracePanel.progressSlider.addAction(meshTracePanel.fadeAction);
                    }
                });
            }
        }
    }
}
