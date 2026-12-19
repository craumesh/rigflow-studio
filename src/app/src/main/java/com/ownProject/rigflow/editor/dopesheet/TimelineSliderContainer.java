package com.ownProject.rigflow.editor.dopesheet;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.utils.Align;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.pane.EditorPaneContent;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;

public final class TimelineSliderContainer extends Container implements EditorPaneContent {
    public DopesheetTimeline dopesheetTimeline;
    boolean syncingButtons;

    public TimelineSliderContainer() {
        this.dopesheetTimeline = new DopesheetTimeline(EditorGlobals.ui.dopesheet.dopesheet) {
            @Override
            public void setCurrentFrame(float frame) {
                EditorGlobals.ui.dopesheet.dopesheet.timeline.setCurrentFrame(frame);
            }
        };
        this.dopesheetTimeline.frameOffsetX = 17;
        this.dopesheetTimeline.table.pad(4.0f, 0.0f, 4.0f, 2.0f);
        Table timelineClipTable = new Table();
        timelineClipTable.setClip(true);
        timelineClipTable.add(this.dopesheetTimeline).expand().fill();
        Table controlsTable = new Table();
        controlsTable.add(this.dopesheetTimeline.table).colspan(2).row();
        controlsTable.add(this.dopesheetTimeline.timelineZoomSlider).left().padRight(1.0f).padBottom(2.0f).size(202.0f, 13.0f).fill();
        controlsTable.add(this.dopesheetTimeline.frameButton).top().left();
        Table timelineTable = new Table();
        timelineTable.add(timelineClipTable).fill().expand().padBottom(-1.0f).row();
        timelineTable.add(this.dopesheetTimeline.scrollPane).height(18.0f).padLeft(15.0f).fill().bottom();
        timelineClipTable = new Table(EditorGlobals.skin).background(UiStyleNames.BG_CARD).pad(4.0f, 8.0f, 4.0f, 6.0f);
        timelineClipTable.add(controlsTable).bottom().padBottom(2.0f);
        timelineClipTable.add(timelineTable).expand().fill();
        this.left();
        this.setActor(timelineClipTable);
        this.background(EditorGlobals.skin.getDrawable("bg-paneContent")).fillX().pad(4.0f);
        this.setTouchable(Touchable.enabled);
        this.addListener(new InputListener() {
            @Override
            public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor fromActor) {
                if (pointer == -1) {
                    EditorGlobals.stage.setScrollFocus(dopesheetTimeline);
                }
            }

            @Override
            public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor toActor) {
                if (pointer == -1) {
                    EditorGlobals.stage.setScrollFocus((Actor)null);
                }
            }
        });
        this.syncButton(this.dopesheetTimeline.keyFirstButton, EditorGlobals.ui.dopesheet.dopesheet.timeline.keyFirstButton);
        this.syncButton(this.dopesheetTimeline.keyPrevButton, EditorGlobals.ui.dopesheet.dopesheet.timeline.keyPrevButton);
        this.syncButton(this.dopesheetTimeline.playBackwardButton, EditorGlobals.ui.dopesheet.dopesheet.timeline.playBackwardButton);
        this.syncButton(this.dopesheetTimeline.playForwardButton, EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton);
        this.syncButton(this.dopesheetTimeline.keyNextButton, EditorGlobals.ui.dopesheet.dopesheet.timeline.keyNextButton);
        this.syncButton(this.dopesheetTimeline.keyLastButton, EditorGlobals.ui.dopesheet.dopesheet.timeline.keyLastButton);
        this.syncButton(this.dopesheetTimeline.repeatButton, EditorGlobals.ui.dopesheet.dopesheet.timeline.repeatButton);
    }

    private void syncButton(Button localButton, Button dopesheetButton) {
        localButton.getListeners().pop();
        localButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (syncingButtons) {
                    return;
                }
                dopesheetButton.setChecked(localButton.isChecked());
            }
        });
        dopesheetButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                syncingButtons = true;
                localButton.setChecked(dopesheetButton.isChecked());
                syncingButtons = false;
            }
        });
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        this.dopesheetTimeline.currentFrame = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
        super.draw(batch, parentAlpha);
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
}

