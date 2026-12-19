package com.ownProject.rigflow.editor.audio.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.dopesheet.Dopesheet;
import com.ownProject.rigflow.editor.dopesheet.DopesheetKeyCanvas;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;

public final class AudioWaveformContainer extends Container {
    private AudioPanel panel;

    public AudioWaveformContainer(AudioPanel audioPanel) {
        this.panel = audioPanel;
        this.setClip(true);
    }

    @Override
    public void drawChildren(Batch gdxBatch, float parentAlpha) {
        int frameStep = EditorGlobals.computeTickStep(Dopesheet.defaultRowHeight, this.panel.dopesheetTimeline.frameWidth);
        float endTime = frameStep * this.panel.dopesheetTimeline.frameWidth;
        float startTime = this.getWidth();
        float panelHeight = this.getHeight();
        gdxBatch.end();
        ShapeRenderer shapes = EditorGlobals.viewport.shapeRenderer;
        shapes.setProjectionMatrix(gdxBatch.getProjectionMatrix());
        shapes.setTransformMatrix(gdxBatch.getTransformMatrix());
        shapes.begin(ShapeType.Line);
        float gridX = this.panel.dopesheetTimeline.frameOffsetX + this.panel.dopesheetTimeline.scrollX;
        float startFrame;
        while (gridX < startTime) {
            if (!(gridX < 0.0f)) {
                startFrame = Math.round(gridX);
                shapes.setColor(Dopesheet.gridLineColor);
                shapes.line(startFrame, 0.0f, startFrame, panelHeight);
            }
            gridX += endTime;
        }
        gridX = Math.round(panelHeight / 2.0f);
        shapes.end();
        gdxBatch.begin();
        gridX = this.getY();
        startFrame = -(this.panel.dopesheetTimeline.scrollX + this.panel.dopesheetTimeline.frameOffsetX) / this.panel.dopesheetTimeline.frameWidth;
        endTime = (startTime - this.panel.dopesheetTimeline.scrollX) / this.panel.dopesheetTimeline.frameWidth + 1.0f;
        startTime = startFrame / EditorGlobals.editor.project.fps;
        endTime /= EditorGlobals.editor.project.fps;
        int colorIndex = 0;
        Array<AnimationKey> items = this.panel.keyList.getItems();
        this.panel.previousKeys.clear();
        this.panel.previousKeys.addAll(items);
        items.clear();
        for (AnimationModel animation : EditorGlobals.editor.getActiveAnimations(this.panel.activeAnimations)) {
            TimelineGroupModel timelineGroupModel = animation.getEventTimelineGroup();
            if (timelineGroupModel == null) {
                return;
            }
            int timelineCount = timelineGroupModel.timelines.size;
            for (int j = 0; j < timelineCount; ++j) {
                TimelineModel timelineModel = timelineGroupModel.timelines.get(j);
                if (!timelineModel.event.hasAudioPath() || !timelineModel.event.exportEnabled) continue;
                AudioFileItem audioFileItem = timelineModel.event.audioFile;
                if (audioFileItem == null || audioFileItem.pcmBuffer == null) continue;
                float duration = audioFileItem.pcmBuffer.getDuration();
                Object[] keyItems = timelineModel.keys.items;
                int keyCount = timelineModel.keys.size;
                for (int keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                    AnimationKey animationKey = (AnimationKey)keyItems[keyIndex];
                    items.add(animationKey);
                    float clipStart = animationKey.time / EditorGlobals.editor.project.fps;
                    if (!(clipStart > endTime)) {
                        float clipEnd = clipStart + duration;
                        if (!(clipEnd < startTime)) {
                            clipStart = clipStart < startTime ? startTime - clipStart : 0.0f;
                            clipEnd = clipEnd > endTime ? duration - (clipEnd - endTime) : duration;
                            float drawWidth = (clipEnd - clipStart) * EditorGlobals.editor.project.fps * this.panel.dopesheetTimeline.frameWidth;
                            float drawX = this.panel.dopesheetTimeline.frameToX(animationKey.time + clipStart * EditorGlobals.editor.project.fps);
                            gdxBatch.setColor(AudioPanel.waveformColors[colorIndex % AudioPanel.waveformColors.length]);
                            AudioPanel.drawWaveform(shapes, audioFileItem.pcmBuffer, drawX, gdxBatch, this.panel.lineRegion, clipStart, clipEnd, drawWidth, panelHeight - 1.0f);
                        }
                    }
                    ++colorIndex;
                }
            }
        }
        if (!items.equals(this.panel.previousKeys)) {
            this.panel.keyList.setItems(items);
            this.panel.keyList.invalidateHierarchy();
        }
        gdxBatch.end();
        shapes.begin(ShapeType.Line);
        float rangeStart = EditorGlobals.ui.dopesheet.loopStartFrame;
        float rangeEnd = EditorGlobals.ui.dopesheet.loopEndFrame;
        if (rangeStart != -1.0f) {
            float rangeStartX = Math.round(this.panel.dopesheetTimeline.frameToX(rangeStart));
            shapes.setColor(Dopesheet.loopMarkerColor);
            shapes.line(rangeStartX, 0.0f, rangeStartX, panelHeight);
        }
        if (rangeEnd != -1.0f) {
            float rangeEndX = Math.round(this.panel.dopesheetTimeline.frameToX(rangeEnd));
            shapes.setColor(Dopesheet.loopMarkerColor);
            shapes.line(rangeEndX, 0.0f, rangeEndX, panelHeight);
        }
        float playheadX = Math.round(this.panel.dopesheetTimeline.frameToX(this.panel.dopesheetTimeline.currentFrame));
        shapes.setColor(DopesheetKeyCanvas.durationLineColor);
        playheadX = Math.round(this.panel.dopesheetTimeline.frameToX(EditorGlobals.editor.getMaxAnimationDuration()));
        shapes.line(playheadX, 0.0f, playheadX, panelHeight);
        shapes.setColor(UiTheme.current().dopesheet.playheadNeedle);
        playheadX = Math.round(this.panel.dopesheetTimeline.frameToX(this.panel.dopesheetTimeline.currentFrame));
        shapes.line(playheadX, 0.0f, playheadX, panelHeight);
        shapes.end();
        gdxBatch.begin();
    }
}

