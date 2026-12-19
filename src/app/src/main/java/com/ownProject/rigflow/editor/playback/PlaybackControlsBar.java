package com.ownProject.rigflow.editor.playback;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ui.ExportImagePanel;
import com.ownProject.rigflow.editor.export.ui.ExportPreviewPanel;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;

public final class PlaybackControlsBar extends Container {
    private ExportPreviewPanel previewPanel;
    private ExportImagePanel imagePanel;
    public int frameCount;
    public NumericSlider frameSlider;
    private Table sliderTable;
    private Container<Label> labelContainer;
    private Cell<Container> labelCell;
    private float fullPrefWidth;
    private ImageButton keyNextButton;
    private ImageButton keyPrevButton;

    public PlaybackControlsBar(ExportPreviewPanel exportPreviewPanel, ExportImagePanel exportImagePanel) {
        this.previewPanel = exportPreviewPanel;
        this.imagePanel = exportImagePanel;
        this.frameSlider = new NumericSlider("frame", 0.0f, 0.0f, 1.0f);
        this.frameSlider.isIntegerOnly = true;
        this.frameSlider.setValue(0.0f);
        this.keyNextButton = EditorGlobals.createImageButton("keyNext", "right");
        this.keyNextButton.getImageCell().padBottom(0.0f);
        this.keyPrevButton = EditorGlobals.createImageButton("keyPrev", "left");
        this.keyPrevButton.getImageCell().padBottom(0.0f);
        this.labelContainer = new Container(EditorGlobals.createLabel()).padTop(-2.0f).padRight(5.0f);
        this.sliderTable = EditorGlobals.rowTable(0);
        this.labelCell = this.sliderTable.add(this.labelContainer);
        this.sliderTable.add(this.frameSlider).padRight(4.0f).prefWidth(this.frameSlider.getPrefWidth() * 2.0f);
        this.sliderTable.add(this.keyPrevButton).spaceRight(0.0f);
        this.sliderTable.add(this.keyNextButton).spaceLeft(0.0f).padLeft(-1.0f);
        this.fullPrefWidth = this.sliderTable.getPrefWidth();
        this.frameSlider.addListener(this.previewPanel.changeListener);
        this.keyNextButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                frameSlider.setValue(frameSlider.value + 1.0f);
            }
        });
        this.keyPrevButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                frameSlider.setValue(frameSlider.value - 1.0f);
            }
        });
    }

    @Override
    public void draw(Batch gdxBatch, float parentAlpha) {
        this.labelContainer.getActor().setText((this.imagePanel.isLayersOutput() ? EditorGlobals.localize("Layer:") : EditorGlobals.localize("Frame:")));
        this.labelCell.setActor(this.getWidth() < this.fullPrefWidth ? null : this.labelContainer);
        super.draw(gdxBatch, parentAlpha);
    }

    public void setFrameCount(int newFrameCount, boolean updateRangeFields) {
        boolean frameCountChanged = this.frameCount != newFrameCount;
        this.frameCount = newFrameCount;
        if (this.imagePanel.rangeCheckBox.isChecked() && this.imagePanel.rangeStartField.getText().length() > 0 && this.imagePanel.rangeEndField.getText().length() > 0) {
            int rangeStart = Math.min(newFrameCount - 1, (int)this.imagePanel.rangeStartField.getValue());
            int rangeEnd = MathUtils.clamp(Math.min(newFrameCount - 1, (int)this.imagePanel.rangeEndField.getValue()), rangeStart, newFrameCount - 1);
            if (updateRangeFields) {
                Stage currentStage = EditorGlobals.stage;
                if (currentStage.getKeyboardFocus() != this.imagePanel.rangeStartField) {
                    this.imagePanel.rangeStartField.setValue(rangeStart);
                }
                currentStage = EditorGlobals.stage;
                if (currentStage.getKeyboardFocus() != this.imagePanel.rangeEndField) {
                    this.imagePanel.rangeEndField.setValue(rangeEnd);
                }
            }
            this.frameSlider.setRange(rangeStart, rangeEnd);
        } else {
            this.frameSlider.setRange(0.0f, Math.max(0, newFrameCount - 1));
        }
        this.setActor(newFrameCount > 1 ? this.sliderTable : null);
        this.padTop(newFrameCount > 1 ? 5.0f : 0.0f);
        if (frameCountChanged) {
            this.imagePanel.rebuildOptions();
        }
    }
}

