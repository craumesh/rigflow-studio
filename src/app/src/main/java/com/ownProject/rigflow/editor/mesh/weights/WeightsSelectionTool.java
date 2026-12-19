package com.ownProject.rigflow.editor.mesh.weights;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.WeightedVertexData;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.tool.TransformSelectionBox;
import com.ownProject.rigflow.editor.tool.TransformToolType;
import com.ownProject.rigflow.editor.tool.mode.KeyOffsetMode;
import com.ownProject.rigflow.editor.ui.pane.EditorView;
import com.ownProject.rigflow.editor.ui.pane.EditorViewManager;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.viewport.LineRenderer;

public final class WeightsSelectionTool extends TransformSelectionBox {
    private Vector2 lastDragPos = new Vector2();
    public Array<BoneModel> selectedBones = new Array<>();
    public FloatArray initialWeights = new FloatArray();
    private Drawable cursorPieWeightDrawable;
    private WeightsPanel weightsPanel;

    public WeightsSelectionTool() {
        super(TransformToolType.OTHER, MeshAttachmentModel.class, BoundingBoxAttachmentModel.class, PathAttachmentModel.class, ClippingAttachmentModel.class);
        this.weightsPanel = EditorGlobals.ui.weightsPanel;
        this.cursorPieWeightDrawable = EditorGlobals.skin.getDrawable("cursor-pieWeight");
    }

    @Override
    public void update() {
        this.weightsPanel.rebuildBonesList();
    }

    @Override
    public void touchDown(float x, float y, int button) {
        VertexAttachmentModel savedHoveredAttachment = this.hoveredVertexAttachment;
        boolean isPaintMode = this.weightsPanel.isPaintMode();
        if (isPaintMode) {
            this.hoveredVertexAttachment = null;
        }
        super.touchDown(x, y, button);
        if (isPaintMode) {
            this.hoveredVertexAttachment = savedHoveredAttachment;
        }
    }

    @Override
    public boolean onDragStart() {
        if (!super.onDragStart()) {
            return false;
        }
        this.lastDragPos.set(this.dragStart);
        if (this.weightsPanel.isPaintMode()) {
            this.hoveredVertexAttachment = null;
        }
        UndoManager.beginGroup();
        if (!this.weightsPanel.bonesList.getSelection().isEmpty()) {
            this.snapshotWeights(this.dragVertices);
        } else {
            this.dragVertices.clear();
            this.initialWeights.size = 0;
        }
        return true;
    }

    public void snapshotWeights(Array<VertexSelection> vertices) {
        int boneCount = ((VertexAttachmentModel)this.activeTarget).weights.bones.size;
        float[] weightsBuffer = this.initialWeights.setSize(vertices.size * boneCount);
        int vertexCount = vertices.size;
        for (int j = 0; j < vertexCount; ++j) {
            int vertexIndex = vertices.get(j).vertexIndex;
            WeightedVertexData vertexWeights = ((VertexAttachmentModel)this.activeTarget).weights.weights.get(vertexIndex >> 1);
            UndoManager.record(vertexWeights.floatItems);
            EditorGlobals.arrayCopy(vertexWeights.floatItems.items, 0, weightsBuffer, j * boneCount, boneCount);
        }
        this.selectedBones.clear();
        this.weightsPanel.bonesList.getSelection().toArray(this.selectedBones);
    }

    @Override
    public void onDrag(Vector2 worldPos) {
        if (this.weightsPanel.bonesList.getSelection().isEmpty()) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("Select one or more bones in the Weights view to adjust the weights."));
            EditorViewManager.restoreView(EditorView.weights);
            return;
        }
        VertexAttachmentModel attachment = (VertexAttachmentModel)this.activeTarget;
        int boneCount = attachment.weights.bones.size;
        if (this.weightsPanel.isDirectMode()) {
            float deltaWeight = (worldPos.y - this.lastDragPos.y) / EditorGlobals.viewport.camera.zoom / 125.0f;
            int vertexCount = this.dragVertices.size;
            for (int j = 0; j < vertexCount; ++j) {
                attachment.weights.adjustVertexWeights(this.initialWeights, j * boneCount, this.selectedBones, this.dragVertices.get(j).vertexIndex, deltaWeight, KeyOffsetMode.relativeToCurrent, 0.0f, false);
            }
            this.lastDragPos.set(worldPos);
        } else {
            float brushRadius = this.weightsPanel.sizeSlider.value;
            float innerRadiusRatio = 1.0f - this.weightsPanel.featherSlider.value / 100.0f;
            float strength = this.weightsPanel.valueSlider.value / 100.0f;
            WeightEditMode weightEditMode = WeightEditMode.VALUES[this.weightsPanel.modeSelectBox.getSelectedIndex() - 1];
            switch (weightEditMode) {
                case remove:
                    strength = -strength;
                    // fall through
                case add:
                    int addVertexCount = this.dragVertices.size;
                    for (int j = 0; j < addVertexCount; ++j) {
                        VertexSelection vertexState = this.dragVertices.get(j);
                        FloatArray worldVertices = vertexState.vertexAttachmentModel.worldVertices;
                        float dist = Vector2.dst(worldPos.x, worldPos.y, worldVertices.get(vertexState.vertexIndex), worldVertices.get(vertexState.vertexIndex + 1));
                        if (dist > brushRadius) continue;
                        dist = innerRadiusRatio == 1.0f ? 1.0f : Math.min(1.0f, 1.0f - (dist - innerRadiusRatio * brushRadius) / (brushRadius - innerRadiusRatio * brushRadius));
                        attachment.weights.adjustVertexWeights(this.initialWeights, j * boneCount, this.selectedBones, vertexState.vertexIndex, strength * dist, KeyOffsetMode.relativeToStart, 0.0f, false);
                    }
                    break;
                case replace:
                    int replaceVertexCount = this.dragVertices.size;
                    for (int j = 0; j < replaceVertexCount; ++j) {
                        VertexSelection replaceVertexState = this.dragVertices.get(j);
                        FloatArray replaceWorldVertices = replaceVertexState.vertexAttachmentModel.worldVertices;
                        float replaceDist = Vector2.dst(worldPos.x, worldPos.y, replaceWorldVertices.get(replaceVertexState.vertexIndex), replaceWorldVertices.get(replaceVertexState.vertexIndex + 1));
                        if (replaceDist > brushRadius) continue;
                        replaceDist = innerRadiusRatio == 1.0f ? 1.0f : Math.min(1.0f, 1.0f - (replaceDist - innerRadiusRatio * brushRadius) / (brushRadius - innerRadiusRatio * brushRadius));
                        attachment.weights.adjustVertexWeights(this.initialWeights, j * boneCount, this.selectedBones, replaceVertexState.vertexIndex, strength, KeyOffsetMode.interpolate, replaceDist, false);
                    }
                    break;
                default:
                    throw new RuntimeException();
            }
        }
        if (attachment instanceof MeshAttachmentModel) {
            ((MeshAttachmentModel)attachment).updateTriangleOrder();
        }
    }

    @Override
    public boolean selectHoveredAndDrag(int screenX, int screenY) {
        return false;
    }

    public boolean isBoundBone(BoneModel bone) {
        if (EditorGlobals.editor.selectionMgr.selectionBox != this || this.activeTarget == null) {
            return false;
        }
        if (!((VertexAttachmentModel)this.activeTarget).weights.hasBone(bone)) {
            return false;
        }
        return this.weightsPanel.bonesList.getItems().contains(bone, true);
    }

    @Override
    public void render() {
        this.weightsPanel.updateUi();
        if (this.isDragging && this.weightsPanel.isDirectMode()) {
            Batch batch = EditorGlobals.stage.getBatch();
            Vector2 cursorPos = EditorGlobals.editor.worldToScreen(this.dragStart.x, this.dragStart.y - 12.0f);
            cursorPos.x = Math.round(cursorPos.x);
            cursorPos.y = Math.round(cursorPos.y);
            EditorGlobals.stage.screenToStageCoordinates(cursorPos);
            batch.begin();
            this.cursorPieWeightDrawable.draw(batch, cursorPos.x, cursorPos.y, this.cursorPieWeightDrawable.getMinWidth(), this.cursorPieWeightDrawable.getMinHeight());
            batch.end();
        }
        if (this.weightsPanel.isDirectMode()) {
            if (this.weightsPanel.bonesList.getSelection().notEmpty()) {
                if (EditorGlobals.actions.selectedVertices.notEmpty()) {
                    this.cursor = this.cursorPieWeightDrawable;
                    return;
                }
            }
        }
        this.cursor = null;
    }

    public void renderBrush() {
        boolean isAdjustingBrush = this.weightsPanel.sizeSlider.slider.isDragging() || this.weightsPanel.featherSlider.slider.isDragging();
        if (!isAdjustingBrush) {
            if (!this.weightsPanel.isPaintMode()) return;
            if (!this.weightsPanel.bonesList.getSelection().notEmpty()) return;
        }
        float screenX = Gdx.input.getX();
        float screenY = Gdx.input.getY();
        float alpha = 0.45f;
        Vector3 brushCenter;
        if (isAdjustingBrush) {
            VertexSelection singleVertex = null;
            int selectedCount = EditorGlobals.actions.selectedVertices.size;
            for (int j = 0; j < selectedCount; ++j) {
                VertexSelection candidateVertex = EditorGlobals.actions.selectedVertices.get(j);
                if (candidateVertex.weight != 1.0f) continue;
                if (singleVertex != null) {
                    singleVertex = null;
                    break;
                }
                singleVertex = candidateVertex;
            }
            if (singleVertex != null) {
                brushCenter = EditorGlobals.tempVec3A;
                EditorGlobals.tempVec3A.x = singleVertex.vertexAttachmentModel.worldVertices.get(singleVertex.vertexIndex);
                brushCenter.y = singleVertex.vertexAttachmentModel.worldVertices.get(singleVertex.vertexIndex + 1);
                brushCenter.z = 0.0f;
            } else {
                Vector2 viewportCenter = EditorGlobals.ui.topBar.viewportStack.localToStageCoordinates(EditorGlobals.tempVec2(EditorGlobals.ui.topBar.viewportStack.getWidth() / 2.0f, EditorGlobals.ui.topBar.viewportStack.getHeight() / 2.0f));
                EditorGlobals.stage.stageToScreenCoordinates(viewportCenter);
                brushCenter = EditorGlobals.viewport.camera.unproject(EditorGlobals.legacyScreenCoords(EditorGlobals.tempVec3A.set(viewportCenter.x, viewportCenter.y, 0.0f)));
            }
            alpha = 0.9f;
        } else {
            brushCenter = EditorGlobals.viewport.camera.unproject(EditorGlobals.legacyScreenCoords(EditorGlobals.tempVec3A.set(screenX, screenY, 0.0f)));
        }
        LineRenderer lineRenderer = EditorGlobals.viewport.lineRenderer;
        lineRenderer.begin();
        float radius = this.weightsPanel.sizeSlider.value;
        int segments = Math.max(1, (int)(10.0f * (float)Math.cbrt(radius / EditorGlobals.viewport.camera.zoom)));
        lineRenderer.setColor(EditorGlobals.tempColorWithAlpha(Color.WHITE, alpha));
        lineRenderer.drawCircle(brushCenter.x, brushCenter.y, radius, segments, 4.0f);
        float innerRatio = 1.0f - this.weightsPanel.featherSlider.value / 100.0f;
        if (innerRatio < 1.0f) {
            float innerRadius = Math.max(EditorGlobals.viewport.camera.zoom, radius * innerRatio);
            lineRenderer.setColor(EditorGlobals.tempColorWithAlpha(Color.WHITE, alpha));
            lineRenderer.drawCircle(brushCenter.x, brushCenter.y, innerRadius, segments, 3.0f);
        }
        lineRenderer.end();
    }

    public void selectBone(BoneModel bone) {
        if (!this.weightsPanel.bonesList.getItems().contains(bone, true)) {
            return;
        }
        this.weightsPanel.bonesList.getSelection().choose(bone);
    }

    @Override
    public boolean tap(float x, float y, int count, int button) {
        if (this.activeTarget != null && this.hoveredTarget instanceof BoneModel) {
            this.selectBone((BoneModel)this.hoveredTarget);
            return true;
        }
        return super.tap(x, y, count, button);
    }

    @Override
    public boolean isHoveredVertex(VertexAttachmentModel attachment, int vertexIndex) {
        return super.isHoveredVertex(attachment, vertexIndex) && this.activeTarget != null && ((VertexAttachmentModel)this.activeTarget).weighted;
    }
}

