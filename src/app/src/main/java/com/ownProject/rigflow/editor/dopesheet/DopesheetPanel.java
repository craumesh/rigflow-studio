package com.ownProject.rigflow.editor.dopesheet;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.ui.TextField.TextFieldStyle;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Scaling;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.ui.pane.EditorPaneContent;
import com.ownProject.rigflow.editor.ui.pane.EditorView;
import com.ownProject.rigflow.editor.ui.pane.EditorViewManager;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.ui.widget.NumericTextField;

public final class DopesheetPanel extends Table implements EditorPaneContent {
    public ImageTextButton autoKeyButton;
    private ImageTextButton graphButton;
    public TextButton loopStartButton;
    public TextButton loopEndButton;
    public TextButton autoScrollButton;
    NumericTextField loopStartField;
    NumericTextField loopEndField;
    NumericTextField currentFrameField;
    public Dopesheet dopesheet;
    public float loopStartFrame = -1.0f;
    public float loopEndFrame = -1.0f;
    boolean updatingFields;

    public DopesheetPanel() {
        this.setTouchable(Touchable.enabled);
        Drawable autoKeyCheckedIcon = EditorGlobals.skin.getDrawable("icon-autoKey-checked");
        this.autoKeyButton = new ImageTextButton(EditorGlobals.localize("Auto Key"), EditorGlobals.skin, "autoKey") {
            // set once the superclass constructor has returned (it may call the methods below before)
            private boolean constructed;

            {
                constructed = true;
            }

            @Override
            public boolean isChecked() {
                // libGDX 1.14 Button calls isChecked() from its constructor (setStyle -> getBackgroundDrawable),
                // called by the superclass constructor: leave the shared skin style alone until then.
                if (!constructed) return super.isChecked();
                this.getStyle().imageChecked = EditorUi.autoKeyFlashTime > 0.0f ? autoKeyCheckedIcon : null;
                return super.isChecked();
            }
        };
        this.graphButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Graph"), "tabGraph", UiStyleNames.BTN_GHOST_ACTION);
        this.autoKeyButton.getLabelCell().space(2.0f);
        this.autoKeyButton.getImageCell().space(2.0f);
        this.autoKeyButton.getImage().setScaling(Scaling.none);
        this.autoKeyButton.setChecked(EditorGlobals.prefs.autoKey);
        this.loopStartButton = new TextButton(EditorGlobals.localize("Loop Start"), EditorGlobals.skin, "leftToggle");
        this.loopStartField = new NumericTextField(1.0f, "", "roundRight");
        this.loopStartField.trimTrailingZero = true;
        this.loopStartField.decimals = 1;
        this.loopStartField.restoreDefaultOnEnter = false;
        this.loopEndButton = new TextButton(EditorGlobals.localize("End"), EditorGlobals.skin, "leftToggle");
        this.loopEndField = new NumericTextField(1.0f, "", "roundRight");
        this.loopEndField.trimTrailingZero = true;
        this.loopEndField.decimals = 1;
        this.loopEndField.restoreDefaultOnEnter = false;
        this.autoScrollButton = new TextButton(EditorGlobals.localize("Current"), EditorGlobals.skin, "leftToggle");
        this.currentFrameField = new NumericTextField(1.0f, "0", "roundRight");
        TextField styleSourceField = (TextField)this.currentFrameField;
        TextFieldStyle frameFieldStyle = new TextFieldStyle(styleSourceField.getStyle());
        frameFieldStyle.font = EditorGlobals.numberFont;
        this.currentFrameField.setStyle(frameFieldStyle);
        this.currentFrameField.trimTrailingZero = true;
        this.dopesheet = new Dopesheet();
        Dopesheet.defaultRowHeight *= EditorGlobals.rowHeightScale;
        new EditorTooltip(this.loopStartButton, EditorGlobals.localizeTooltip("Set loop start to current frame\nClick again to clear"));
        new EditorTooltip(this.loopEndButton, EditorGlobals.localizeTooltip("Set loop end to current frame\nClick again to clear"));
        new EditorTooltip(this.autoScrollButton, EditorGlobals.localizeTooltip("Automatically scroll timeline during playback"));
        new EditorTooltip(this.autoKeyButton, EditorGlobals.localizeTooltip("Keys will be created automatically whenever a bone is changed"));
        this.autoKeyButton.getImageCell().width(19.0f).padTop(1.0f);
        Drawable fieldBackground = this.currentFrameField.getStyle().background;
        float frameFieldWidth = (EditorGlobals.numberFont.getData().getGlyph('0').xadvance * 4) + fieldBackground.getLeftWidth() + fieldBackground.getRightWidth();
        this.autoScrollButton.padLeft(5.0f).padRight(5.0f);
        this.loopStartButton.padLeft(5.0f).padRight(5.0f);
        this.loopEndButton.padLeft(5.0f).padRight(5.0f);
        Table frameControls = new Table(EditorGlobals.skin);
        frameControls.defaults().left().fill().spaceLeft(3.0f);
        frameControls.add(this.autoScrollButton);
        frameControls.add(this.currentFrameField).padLeft(-1.0f).space(0.0f).width(frameFieldWidth);
        frameControls.add(this.loopStartButton).padLeft(4.0f);
        frameControls.add(this.loopStartField).width(frameFieldWidth).padLeft(-1.0f).space(0.0f);
        frameControls.add(this.loopEndButton).padLeft(-1.0f);
        frameControls.add(this.loopEndField).width(frameFieldWidth).padLeft(-1.0f).space(0.0f);
        Table topBar = new Table(EditorGlobals.skin);
        topBar.left().defaults().height(22.0f);
        topBar.add(frameControls);
        topBar.add(new ImageWidget(EditorGlobals.skin.getDrawable(UiStyleNames.BG_DIVIDER))).width(1.0f).pad(2.0f, 6.0f, 2.0f, 6.0f).fillY();
        topBar.add(this.autoKeyButton).spaceRight(5.0f);
        topBar.add(TimelineModeSwitch.create(false)).height(22.0f);
        this.top().left().background(EditorGlobals.skin.getDrawable("bg-paneContent")).pad(2.0f, 4.0f, 3.0f, 4.0f);
        this.add(topBar).colspan(2).pad(1.0f, 2.0f, 3.0f, 2.0f).fillX().minWidth(0.0f);
        this.row();
        DopesheetPanel panel = this;
        panel.add(panel.dopesheet).expand().fill();
        this.graphButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorViewManager.toggleView(EditorView.graph);
            }
        });
        this.autoKeyButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.prefs.autoKey = autoKeyButton.isChecked();
                EditorGlobals.prefs.save();
            }
        });
        this.loopStartButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (updatingFields) {
                    return;
                }
                int currentFrame = Math.round(dopesheet.timeline.currentFrame);
                if (loopStartFrame == currentFrame || loopEndFrame == currentFrame) {
                    loopEndFrame = -1.0f;
                    loopStartFrame = -1.0f;
                } else {
                    loopStartFrame = currentFrame;
                }
                updateTimelines();
                updateFrameFields();
            }
        });
        this.loopEndButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (updatingFields) {
                    return;
                }
                int currentFrame = Math.round(dopesheet.timeline.currentFrame);
                if (loopStartFrame == currentFrame || loopEndFrame == currentFrame) {
                    loopEndFrame = -1.0f;
                    loopStartFrame = -1.0f;
                } else {
                    loopEndFrame = currentFrame;
                }
                updateTimelines();
                updateFrameFields();
            }
        });
        this.loopStartField.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (keycode == Keys.ENTER || keycode == Keys.TAB) {
                    if (loopStartField.getText().length() == 0) {
                        loopStartFrame = -1.0f;
                    } else {
                        try {
                            loopStartFrame = loopStartField.getValue();
                        }
                        catch (NumberFormatException ignored) {
                            // not a number: keep the previous value
                        }
                    }
                    updateTimelines();
                    updateFrameFields();
                }
                return true;
            }
        });
        this.loopEndField.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (keycode == Keys.ENTER || keycode == Keys.TAB) {
                    if (loopEndField.getText().length() == 0) {
                        loopEndFrame = -1.0f;
                    } else {
                        try {
                            loopEndFrame = loopEndField.getValue();
                        }
                        catch (NumberFormatException ignored) {
                            // not a number: keep the previous value
                        }
                    }
                    updateTimelines();
                    updateFrameFields();
                }
                return true;
            }
        });
        this.autoScrollButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!autoScrollButton.isChecked()) {
                    return;
                }
                dopesheet.timeline.scrollToCurrentFrame(true);
            }
        });
        this.currentFrameField.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (keycode == Keys.ENTER || keycode == Keys.TAB) {
                    float frame = dopesheet.timeline.currentFrame;
                    try {
                        frame = currentFrameField.getValue();
                    }
                    catch (NumberFormatException ignored) {
                        // not a number: keep the previous value
                    }
                    if (frame == dopesheet.timeline.currentFrame) {
                        return true;
                    }
                    dopesheet.timeline.setCurrentFrame(frame);
                    updateFrameFields();
                    boolean forceUpdate = true;
                    EditorGlobals.editor.applyAnimations(false, 0.0f, forceUpdate);
                }
                return true;
            }
        });
    }

    public void updateFrameFields() {
        this.currentFrameField.decimals = EditorGlobals.editor.isPlayingAnimation() ? 0 : 1;
        this.currentFrameField.setValue(this.dopesheet.timeline.currentFrame);
        this.updatingFields = true;
        this.loopStartButton.setChecked(this.loopStartFrame != -1.0f);
        this.loopEndButton.setChecked(this.loopEndFrame != -1.0f);
        this.updatingFields = false;
        if (this.loopStartFrame == -1.0f) {
            this.loopStartField.setText("");
        } else {
            this.loopStartField.setValue(this.loopStartFrame);
        }
        if (this.loopEndFrame == -1.0f) {
            this.loopEndField.setText("");
        } else {
            this.loopEndField.setValue(this.loopEndFrame);
        }
    }

    public void updateTimelines() {
        this.dopesheet.timeline.invalidate();
        EditorGlobals.ui.timelineSliderContainer.dopesheetTimeline.invalidate();
        EditorGlobals.ui.audioPanel.dopesheetTimeline.invalidate();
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
        return 146.0f;
    }
}

