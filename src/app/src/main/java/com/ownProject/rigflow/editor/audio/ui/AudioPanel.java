package com.ownProject.rigflow.editor.audio.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.List;
import com.badlogic.gdx.scenes.scene2d.ui.List.ListStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.AudioManager;
import com.ownProject.rigflow.editor.audio.PcmAudioBuffer;
import com.ownProject.rigflow.editor.dopesheet.AudioPanelDopesheetTimeline;
import com.ownProject.rigflow.editor.dopesheet.DopesheetTimeline;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.ui.pane.EditorPaneContent;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.viewport.ViewportToolRenderer;

public final class AudioPanel extends Container implements EditorPaneContent {
    public static final Color[] waveformColors = new Color[]{new Color(0x68FF36FF), new Color(0xFF36CDFF), new Color(0x36CDFFFF), new Color(0xFFFF36FF), new Color(0x36FF9AFF), new Color(0xFF3636FF), new Color(0x3668FFFF), new Color(0xFF8915FF), new Color(0x36FF36FF), new Color(0xFF36FFFF), new Color(0x36FFFFFF), new Color(0xFFCD36FF), new Color(0x36FF68FF), new Color(0xFF3668FF), new Color(0x36FFCDFF), new Color(0x9AFF36FF), new Color(0xCD36FFFF), new Color(0xFF369AFF), new Color(0x369AFFFF), new Color(0xCDFF36FF), new Color(0x9A36FFFF), new Color(0xFF4E13FF)};
    private static final float[] segmentVertices = new float[20];
    private static final FloatArray waveformPoints = new FloatArray(512);
    public DopesheetTimeline dopesheetTimeline;
    private AudioWaveformContainer waveformContainer;
    public EditorSelectBox<String> deviceSelectBox;
    public NumericSlider volumeSlider;
    public ImageButton muteButton;
    public List<AnimationKey> keyList;
    Array<AnimationKey> previousKeys = new Array<>();
    private EditorScrollPane scrollPane;
    TextureRegion lineRegion;
    boolean isSyncing;
    Array<AnimationModel> activeAnimations = new Array<>();

    public AudioPanel() {
        this.lineRegion = EditorGlobals.skin.getRegion("line");
        this.dopesheetTimeline = new AudioPanelDopesheetTimeline(EditorGlobals.ui.dopesheet.dopesheet);
        this.dopesheetTimeline.frameOffsetX = 17;
        this.dopesheetTimeline.table.pad(4.0f, 0.0f, 4.0f, 2.0f);
        this.waveformContainer = new AudioWaveformContainer(this);
        this.waveformContainer.addListener(this.dopesheetTimeline.dragAndDrop);
        this.waveformContainer.setTouchable(Touchable.enabled);
        this.deviceSelectBox = new EditorSelectBox<>(false);
        this.deviceSelectBox.getSelection().setProgrammaticChangeEvents(false);
        this.volumeSlider = new NumericSlider("audiovolume", 0.0f, 100.0f, 1.0f);
        this.volumeSlider.decimals = 0;
        this.muteButton = EditorGlobals.createToggleImageButton("audioMute", UiStyleNames.BTN_GHOST);
        this.isSyncing = true;
        this.volumeSlider.setValue(EditorGlobals.prefs.mute ? 0.0f : EditorGlobals.prefs.volume * 100.0f);
        this.muteButton.setChecked(EditorGlobals.prefs.mute);
        this.isSyncing = false;
        this.volumeSlider.setDisabled(false);
        this.muteButton.setDisabled(false);
        this.keyList = new AudioEventKeyList(EditorGlobals.skin);
        List.ListStyle listStyle = new ListStyle(this.keyList.getStyle());
        listStyle.selection = EditorGlobals.skin.newDrawable("selection-round");
        listStyle.selection.setTopHeight(-2.0f);
        listStyle.selection.setBottomHeight(1.0f);
        listStyle.selection.setLeftWidth(23.0f);
        listStyle.selection.setRightWidth(4.0f);
        this.keyList.setStyle(listStyle);
        this.keyList.getSelection().setRequired(false);
        this.keyList.getSelection().setToggle(true);
        this.scrollPane = new EditorScrollPane(new Container(this.keyList).padRight(5.0f).fill(), "list");
        this.scrollPane.setScrollingDisabled(true, false);
        this.scrollPane.reserveScrollBarWidth = true;
        new EditorTooltip(this.volumeSlider, EditorGlobals.localizeTooltip("Sets the master volume"));
        new EditorTooltip(this.muteButton, EditorGlobals.localizeTooltip("Mute"));
        Table table = new Table();
        table.setClip(true);
        table.add(this.dopesheetTimeline).expand().fill();
        Table zoomTable = new Table();
        zoomTable.add(this.dopesheetTimeline.timelineZoomSlider).padRight(4.0f).padBottom(3.0f).size(202.0f, 13.0f).fill();
        zoomTable.add(this.dopesheetTimeline.frameButton).top();
        Table controlsTable = EditorGlobals.rowTable(5).padBottom(3.0f);
        controlsTable.add(this.scrollPane).grow().colspan(2).padRight(2.0f).padBottom(-1.0f).minWidth(0.0f).minHeight(28.0f).row();
        controlsTable.add(this.volumeSlider).prefWidth(0.0f).minWidth(0.0f).growX();
        controlsTable.add(this.muteButton).padLeft(-2.0f).padRight(2.0f).row();
        controlsTable.add(new OverlayStack(this.deviceSelectBox)).prefWidth(0.0f).minWidth(0.0f).growX().padRight(-5.0f).colspan(2);
        Table contentTable = new Table(EditorGlobals.skin);
        contentTable.add(this.dopesheetTimeline.table).left().bottom();
        contentTable.add(table).fill();
        contentTable.row();
        contentTable.add(controlsTable).fill();
        contentTable.add(this.waveformContainer).fill().grow().padTop(-1.0f).padBottom(-1.0f);
        contentTable.row();
        contentTable.add(zoomTable).left().pad(2.0f, 0.0f, 1.0f, 0.0f);
        contentTable.add(this.dopesheetTimeline.scrollPane).height(18.0f).padLeft(15.0f).fillX().bottom();
        this.top().left().background(EditorGlobals.skin.getDrawable("bg-paneContent")).fill().pad(6.0f, 8.0f, 6.0f, 8.0f);
        this.setActor(new Container(contentTable).fill());
        this.volumeSlider.addListener(new ChangeListener() {
            private float volumeBeforeDrag = -1.0f;

            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isSyncing) {
                    return;
                }
                isSyncing = true;
                if (volumeSlider.slider.isDragging()) {
                    if (this.volumeBeforeDrag == -1.0f) {
                        this.volumeBeforeDrag = EditorGlobals.prefs.volume;
                    }
                    EditorGlobals.prefs.volume = volumeSlider.value / 100.0f;
                    EditorGlobals.prefs.mute = false;
                    muteButton.setChecked(false);
                } else {
                    if (volumeSlider.value == 0.0f && this.volumeBeforeDrag != -1.0f) {
                        EditorGlobals.prefs.volume = this.volumeBeforeDrag;
                        EditorGlobals.prefs.mute = true;
                        muteButton.setChecked(true);
                    }
                    this.volumeBeforeDrag = -1.0f;
                    EditorGlobals.prefs.save();
                }
                EditorGlobals.editor.audioManager.updateListenerGain();
                isSyncing = false;
            }
        });
        this.muteButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isSyncing) {
                    return;
                }
                isSyncing = true;
                EditorGlobals.prefs.mute = muteButton.isChecked();
                volumeSlider.setValue(EditorGlobals.prefs.mute ? 0.0f : (EditorGlobals.prefs.volume == 0.0f ? 50.0f : EditorGlobals.prefs.volume * 100.0f));
                EditorGlobals.editor.audioManager.updateListenerGain();
                EditorGlobals.prefs.save();
                isSyncing = false;
            }
        });
        this.keyList.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                AnimationKey animationKey = AudioPanel.this.keyList.getSelection().first();
                if (animationKey == null) {
                    return;
                }
                dopesheetTimeline.setCurrentFrame(animationKey.time);
                dopesheetTimeline.currentFrame = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
                dopesheetTimeline.scrollToCurrentFrame(false);
            }
        });
        this.keyList.addListener(new InputListener() {
            @Override
            public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
                if (pointer == -1) {
                    EditorGlobals.stage.setScrollFocus(AudioPanel.this.keyList);
                    inputEvent.stop();
                }
            }

            @Override
            public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
                if (pointer == -1) {
                    EditorGlobals.stage.setScrollFocus(null);
                    inputEvent.stop();
                }
            }
        });
        this.deviceSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                String selectedDevice;
                if (deviceSelectBox.getSelectedIndex() == 0) {
                    selectedDevice = null;
                } else {
                    selectedDevice = deviceSelectBox.getSelection().first();
                }
                String deviceName = selectedDevice;
                try {
                    EditorGlobals.editor.audioManager = new AudioManager(deviceName);
                    EditorGlobals.prefs.audioDevice = deviceName;
                    EditorGlobals.prefs.save();
                }
                catch (Throwable e) {
                    EditorGlobals.logError("Unable to set audio device: " + deviceName, e);
                    EditorGlobals.ui.showStickyToast(EditorGlobals.localize("Unable to change audio device."));
                    deviceSelectBox.setSelected(EditorGlobals.prefs.audioDevice);
                }
            }
        });
        this.setTouchable(Touchable.enabled);
        this.addListener(new InputListener() {
            @Override
            public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
                if (pointer == -1) {
                    EditorGlobals.stage.setScrollFocus(dopesheetTimeline);
                }
            }

            @Override
            public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
                if (pointer == -1) {
                    EditorGlobals.stage.setScrollFocus(null);
                }
            }
        });
        this.linkButton(this.dopesheetTimeline.keyFirstButton, EditorGlobals.ui.dopesheet.dopesheet.timeline.keyFirstButton);
        this.linkButton(this.dopesheetTimeline.keyPrevButton, EditorGlobals.ui.dopesheet.dopesheet.timeline.keyPrevButton);
        this.linkButton(this.dopesheetTimeline.playBackwardButton, EditorGlobals.ui.dopesheet.dopesheet.timeline.playBackwardButton);
        this.linkButton(this.dopesheetTimeline.playForwardButton, EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton);
        this.linkButton(this.dopesheetTimeline.keyNextButton, EditorGlobals.ui.dopesheet.dopesheet.timeline.keyNextButton);
        this.linkButton(this.dopesheetTimeline.keyLastButton, EditorGlobals.ui.dopesheet.dopesheet.timeline.keyLastButton);
        this.linkButton(this.dopesheetTimeline.repeatButton, EditorGlobals.ui.dopesheet.dopesheet.timeline.repeatButton);
    }

    private void linkButton(Button button, Button dopesheetButton) {
        button.getListeners().pop();
        button.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isSyncing) {
                    return;
                }
                dopesheetButton.setChecked(button.isChecked());
            }
        });
        dopesheetButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                isSyncing = true;
                button.setChecked(dopesheetButton.isChecked());
                isSyncing = false;
            }
        });
    }

    @Override
    public void draw(Batch gdxBatch, float parentAlpha) {
        this.dopesheetTimeline.currentFrame = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        super.draw(gdxBatch, parentAlpha);
    }

    @Override
    public int getContentAlign() {
        return Align.bottomLeft;
    }

    @Override
    public boolean hasPaneChrome() {
        return true;
    }

    @Override
    public float getContentMinWidth() {
        return 115.0f;
    }

    @Override
    public float getContentMinHeight() {
        return this.getMinHeight();
    }

    public static void drawWaveform(ShapeRenderer shapeRenderer, PcmAudioBuffer pcmBuffer, float x, Batch gdxBatch, TextureRegion lineRegion, float startTime, float endTime, float drawWidth, float amplitudeScale) {
        float duration = pcmBuffer.getDuration();
        if (startTime >= endTime) {
            throw new IllegalArgumentException("startTime must be < endTime");
        }
        if (startTime >= duration) {
            throw new IllegalArgumentException("startTime must be < duration");
        }
        if (startTime < 0.0f) {
            startTime = 0.0f;
        }
        if (endTime > duration) {
            endTime = duration;
        }
        float previousY = -1.0f;
        float packedColor = gdxBatch.getPackedColor();
        float u = lineRegion.getU();
        float v2 = lineRegion.getV2();
        float u2 = lineRegion.getU2();
        float v = lineRegion.getV();
        Texture texture = lineRegion.getTexture();
        float[] peaks = pcmBuffer.peaks;
        int peaksPerSecond = pcmBuffer.sampleRate / pcmBuffer.samplesPerPeak;
        float startPeak = startTime * peaksPerSecond;
        float endPeak = Math.min(endTime * peaksPerSecond, peaks.length - 1);
        float pixelsPerPeak = drawWidth / (endPeak - startPeak);
        float startOffset = (startPeak - ((int)startPeak)) * pixelsPerPeak;
        x -= startOffset;
        drawWidth += startOffset;
        startPeak = (int)startPeak;
        float alignedStartTime = startPeak / peaksPerSecond;
        waveformPoints.size = 0;
        float peaksPerPixel = (endTime - alignedStartTime) / drawWidth * peaksPerSecond;
        if (peaksPerPixel < 0.55f) {
            float segmentWidth = drawWidth / (endPeak - startPeak);
            for (int peakIndex = (int)startPeak; peakIndex < endPeak; ++peakIndex) {
                previousY = AudioPanel.drawLineSegment(gdxBatch, texture, x, segmentWidth, amplitudeScale * peaks[peakIndex], previousY, packedColor, u, v2, u2, v);
                x += segmentWidth;
            }
        } else {
            int peakCount = peaks.length;
            for (float bucketStart = startPeak - startPeak % peaksPerPixel; bucketStart < endPeak; bucketStart += peaksPerPixel) {
                float maxPeak = 0.0f;
                float bucketEnd = Math.min(peakCount, bucketStart + peaksPerPixel);
                for (int peakIndex = (int)bucketStart; peakIndex < bucketEnd; ++peakIndex) {
                    if (peaks[peakIndex] > maxPeak) {
                        maxPeak = peaks[peakIndex];
                    }
                }
                previousY = AudioPanel.drawLineSegment(gdxBatch, texture, x, 1.0f, amplitudeScale * maxPeak, previousY, packedColor, u, v2, u2, v);
                x += 1.0f;
            }
        }
        if (previousY != 0.0f) {
            FloatArray points = waveformPoints;
            AudioPanel.drawLineSegment(gdxBatch, texture, points.get(points.size - 2), 0.0f, 0.0f, previousY, packedColor, u, v2, u2, v);
        }
        gdxBatch.end();
        Color color = gdxBatch.getColor();
        color.a = 0.3f;
        ViewportToolRenderer.drawFilledPolygon(shapeRenderer, waveformPoints, color, 514);
        gdxBatch.begin();
    }

    private static float drawLineSegment(Batch gdxBatch, Texture texture, float x, float dx, float toY, float fromY, float packedColor, float u, float v2, float u2, float v) {
        if (fromY != -1.0f) {
            float dy = fromY - toY;
            float normalScale = 1.2f / (float)Math.sqrt(dx * dx + dy * dy);
            float nx = dy * normalScale;
            float ny = dx * normalScale;
            float[] vertices = segmentVertices;
            vertices[0] = x - dx - nx;
            vertices[1] = fromY - ny;
            vertices[2] = packedColor;
            vertices[3] = u;
            vertices[4] = v2;
            vertices[5] = x - dx + nx;
            vertices[6] = fromY + ny;
            vertices[7] = packedColor;
            vertices[8] = u;
            vertices[9] = v;
            vertices[10] = x + nx;
            vertices[11] = toY + ny;
            vertices[12] = packedColor;
            vertices[13] = u2;
            vertices[14] = v;
            vertices[15] = x - nx;
            vertices[16] = toY - ny;
            vertices[17] = packedColor;
            vertices[18] = u2;
            vertices[19] = v2;
            gdxBatch.draw(texture, vertices, 0, 20);
        } else if (toY > 0.0f) {
            AudioPanel.drawLineSegment(gdxBatch, texture, x, 0.0f, 0.0f, toY, packedColor, u, v2, u2, v);
        }
        waveformPoints.add(x, toY);
        return toY;
    }
}

