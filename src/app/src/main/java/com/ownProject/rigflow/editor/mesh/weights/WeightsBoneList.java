package com.ownProject.rigflow.editor.mesh.weights;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.BooleanArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.mesh.WeightedVertexData;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.model.VertexSelection;
import com.ownProject.rigflow.editor.ui.widget.EditorList;

final class WeightsBoneList extends EditorList {
    private Array<WeightedVertexData> vertexWeights;
    private BooleanArray boneHasSelectedVertex = new BooleanArray();
    private float percentPadding;
    private Drawable swatchDrawable;
    private float percentWidth;
    private WeightsPanel weightsPanel;

    WeightsBoneList(WeightsPanel panel, float percentPadding, Drawable swatchDrawable, float percentWidth) {
        this.weightsPanel = panel;
        this.percentPadding = percentPadding;
        this.swatchDrawable = swatchDrawable;
        this.percentWidth = percentWidth;
        this.setSize(this.getPrefWidth(), this.getPrefHeight());
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        VertexAttachmentModel attachment = this.weightsPanel.getAttachment(true);
        this.vertexWeights = attachment == null ? null : this.weightsPanel.getAttachment(true).weights.weights;
        Array bones = this.getItems();
        int boneCount = bones.size;
        this.boneHasSelectedVertex.setSize(boneCount);
        for (int j = 0; j < boneCount; ++j) {
            this.boneHasSelectedVertex.set(j, false);
        }
        if (attachment != null) {
            Array<VertexSelection> selectedVertices = EditorGlobals.actions.selectedVertices;
            for (int j = 0; j < boneCount; ++j) {
                int selectedCount = selectedVertices.size;
                for (int k = 0; k < selectedCount; ++k) {
                    if (this.vertexWeights.get(selectedVertices.get(k).vertexIndex >> 1).floatItems.get(j) > 0.0f) {
                        this.boneHasSelectedVertex.set(j, true);
                        break;
                    }
                }
            }
        }
        Drawable savedDownDrawable = this.getStyle().down;
        if (EditorGlobals.ui.dragAndDrop.isDragging()) {
            this.getStyle().down = null;
        }
        super.draw(batch, parentAlpha);
        this.getStyle().down = savedDownDrawable;
    }

    @Override
    public float getPrefWidth() {
        return super.getPrefWidth() + this.percentWidth;
    }

    @Override
    public String toString(Object item) {
        return ((BoneModel)item).name;
    }

    @Override
    public GlyphLayout drawItem(Batch batch, BitmapFont bitmapFont, int index, Object item, float x, float y, float width) {
        BoneModel bone = (BoneModel)item;
        Float commonWeight = null;
        if (this.boneHasSelectedVertex.get(index)) {
            Array<VertexSelection> selectedVertices = EditorGlobals.actions.selectedVertices;
            int selectedCount = selectedVertices.size;
            for (int j = 0; j < selectedCount; ++j) {
                float vertexWeight = this.vertexWeights.get(selectedVertices.get(j).vertexIndex >> 1).floatItems.get(index);
                if (commonWeight == null) {
                    commonWeight = vertexWeight;
                    continue;
                }
                if ((int)EditorGlobals.ceilSnap(commonWeight.floatValue() * 100.0f) != (int)EditorGlobals.ceilSnap(vertexWeight * 100.0f)) {
                    commonWeight = 0.0f;
                    break;
                }
            }
        }
        bitmapFont.setColor(commonWeight != null ? Color.CYAN : Color.WHITE);
        float textWidth = super.drawItem(batch, bitmapFont, index, bone, x, y, width).width;
        if (commonWeight != null) {
            String weightText = commonWeight.floatValue() == 0.0f ? "*" : (int)EditorGlobals.ceilSnap(commonWeight.floatValue() * 100.0f) + "%";
            EditorGlobals.glyphLayout.setText(bitmapFont, weightText, Color.WHITE, 0.0f, Align.left, false);
            ScrollPane scrollPane = this.weightsPanel.scrollPane;
            bitmapFont.draw(batch, EditorGlobals.glyphLayout, Math.max(x + textWidth + this.percentPadding, scrollPane.getScrollWidth() - EditorGlobals.glyphLayout.width), y);
        }
        float swatchX = 9.0f;
        float swatchY = this.getTop() - this.getItemHeight() * (index + 1) + 3.0f;
        Color savedColor = EditorGlobals.tempColor(batch.getColor());
        batch.setColor(WeightsPanel.boneColors[index % WeightsPanel.boneColors.length]);
        float swatchSize = WeightsPanel.itemHeight;
        this.swatchDrawable.draw(batch, swatchX, swatchY, swatchSize, swatchSize);
        batch.setColor(savedColor);
        return null;
    }
}

