package com.ownProject.rigflow.editor.playback;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Align;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.pane.EditorPaneContent;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class PlaybackSettingsPanel extends Table implements EditorPaneContent {
    public ImageTextButton steppedButton;
    public ImageTextButton interpolatedButton;
    private TextButton speed10Button;
    private TextButton speed25Button;
    private TextButton speed50Button;
    public TextButton speed100Button;
    private TextButton speed200Button;
    public NumericSlider playbackspeedSlider;
    public NumericSlider playbackfpsSlider;

    public PlaybackSettingsPanel() {
        super(EditorGlobals.skin);
        this.playbackspeedSlider = new NumericSlider("playbackspeed", 1.0f, 200.0f, 0.1f);
        this.playbackspeedSlider.setValue(100.0f);
        this.playbackspeedSlider.clampToSliderMin = true;
        this.playbackspeedSlider.minValue = 0.001f;
        this.playbackspeedSlider.maxValue = 1000.0f;
        this.playbackspeedSlider.setSeparatorPosition(0.47368422f);
        this.playbackspeedSlider.slider.setSnapToValues(2.0f, new float[]{100.0f});
        this.playbackfpsSlider = new NumericSlider("playbackfps", 6.0f, 60.0f, 0.1f);
        this.playbackfpsSlider.setValue(30.0f);
        this.playbackfpsSlider.minValue = 1.0f;
        this.playbackfpsSlider.maxValue = 1000.0f;
        this.playbackfpsSlider.slider.setSnapToValues(2.0f, new float[]{6.0f, 12.0f, 24.0f, 30.0f, 60.0f});
        this.speed10Button = new TextButton("10%", EditorGlobals.skin);
        this.speed25Button = new TextButton("25%", EditorGlobals.skin);
        this.speed50Button = new TextButton("50%", EditorGlobals.skin);
        this.speed100Button = new TextButton("100%", EditorGlobals.skin);
        this.speed200Button = new TextButton("200%", EditorGlobals.skin);
        this.steppedButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Stepped"), "stepped");
        this.interpolatedButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Interpolated"), "interpolated");
        this.interpolatedButton.setChecked(true);
        new EditorTooltip(this.playbackspeedSlider, EditorGlobals.localizeTooltip("Sets the playback speed in the editor"));
        new EditorTooltip(this.playbackfpsSlider, EditorGlobals.localizeTooltip("Sets the playback speed both in the editor and for exports"));
        new EditorTooltip(this.steppedButton, EditorGlobals.localizeTooltip("Playback will use a stepped curve for all keys"));
        new EditorTooltip(this.interpolatedButton, EditorGlobals.localizeTooltip("Playback will interpolate between frames"));
        float speedButtonWidth = this.speed25Button.getPrefWidth();
        Table speedButtonsTable = new Table();
        speedButtonsTable.defaults().space(4.0f).prefWidth(speedButtonWidth).fillX();
        speedButtonsTable.add(this.speed10Button);
        speedButtonsTable.add(this.speed25Button);
        speedButtonsTable.add(this.speed50Button);
        speedButtonsTable.add(this.speed100Button);
        speedButtonsTable.add(this.speed200Button);
        Table modeButtonsTable = new Table(EditorGlobals.skin);
        modeButtonsTable.defaults().space(4.0f);
        modeButtonsTable.add(this.steppedButton);
        modeButtonsTable.add(this.interpolatedButton);
        Table groupTable = new Table(EditorGlobals.skin);
        groupTable.pad(0.0f).defaults().space(6.0f).left();
        groupTable.add(EditorGlobals.localize("Dopesheet FPS:"), "default", UiTheme.current().textSecondary).right();
        groupTable.add(this.playbackfpsSlider).fill().expandX().minWidth(0.0f).row();
        groupTable.add(EditorGlobals.localize("Speed:"), "default", UiTheme.current().textSecondary).right();
        groupTable.add(this.playbackspeedSlider).fill().expandX().minWidth(0.0f).row();
        groupTable.add(speedButtonsTable).colspan(2).center().row();
        groupTable.add(modeButtonsTable).colspan(2).center();
        this.background(EditorGlobals.skin.getDrawable("bg-paneContent"));
        this.top().left().pad(10.0f).defaults().space(6.0f);
        this.add().expandX().row();
        this.add(groupTable).expandX().row();
        this.add().expandX().row();
        this.pack();
        this.playbackfpsSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (playbackfpsSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(EditorGlobals.editor.project);
                }
                EditorGlobals.editor.project.fps = playbackfpsSlider.value;
            }
        });
        this.playbackspeedSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (EditorGlobals.editor.audioManager.isPlaying) {
                    EditorGlobals.editor.audioManager.stop();
                    EditorGlobals.editor.audioManager.play(EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame / EditorGlobals.editor.project.fps);
                    EditorGlobals.editor.audioManager.startTime += EditorGlobals.editor.audioManager.deltaTime;
                }
            }
        });
        this.speed10Button.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                playbackspeedSlider.setValue(10.0f);
            }
        });
        this.speed25Button.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                playbackspeedSlider.setValue(25.0f);
            }
        });
        this.speed50Button.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                playbackspeedSlider.setValue(50.0f);
            }
        });
        this.speed100Button.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                playbackspeedSlider.setValue(100.0f);
            }
        });
        this.speed200Button.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                playbackspeedSlider.setValue(200.0f);
            }
        });
        this.steppedButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.updateAllSkeletons();
            }
        });
    }

    @Override
    public int getContentAlign() {
        return Align.topLeft;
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
}

