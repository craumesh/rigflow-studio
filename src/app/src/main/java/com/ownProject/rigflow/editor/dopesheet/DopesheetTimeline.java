package com.ownProject.rigflow.editor.dopesheet;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.BitmapFontCache;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.input.GestureDetector;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.scenes.scene2d.utils.ActorGestureListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.ObjectMap;
import com.ownProject.rigflow.editor.GhostingPrefs;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.AudioManager;
import com.ownProject.rigflow.editor.audio.AudioSourcePair;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.tool.PoseSelectionBox;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.NumericTextField;
import com.ownProject.rigflow.editor.undo.UndoManager;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;

public class DopesheetTimeline extends Widget {
    private Dopesheet ownerDopesheet;
    private BitmapFontCache frameLabelCache;
    public int frameOffsetX = 20;
    public float frameWidth = 1.0f;
    public float scrollX;
    float flingVelocity;
    float flingTime;
    public float currentFrame;
    public float playbackFrame;
    float autoScrollDirection;
    private Drawable dopesheetTimelineKeyDrawable;
    private Drawable dopesheetTimelineFadeDrawable;
    private Drawable dopesheetFrameArrowDrawable;
    private Drawable dopesheetLoopStartArrowDrawable;
    private Drawable dopesheetLoopEndArrowDrawable;
    private TextureRegion fadeRightRegion;
    public final FloatArray keyTimes = new FloatArray();
    boolean wrapScrubInLoop;
    float lastScrubFrame;
    public ActorGestureListener dragAndDrop;
    public Slider timelineZoomSlider;
    public Button frameButton;
    boolean isFramingAll;
    public EditorScrollPane scrollPane;
    private Actor scrollContent;
    boolean isScrollSyncEnabled = true;
    boolean isUserScrolling;
    public Button keyFirstButton;
    public Button keyPrevButton;
    public Button playBackwardButton;
    public Button playForwardButton;
    public Button keyNextButton;
    public Button keyLastButton;
    public Button repeatButton;
    public Table table;

    public DopesheetTimeline(Dopesheet dopesheet) {
        this.ownerDopesheet = dopesheet;
        this.setTouchable(Touchable.enabled);
        this.dopesheetTimelineKeyDrawable = EditorGlobals.skin.getDrawable("dopesheet-timelineKey");
        this.dopesheetTimelineFadeDrawable = EditorGlobals.skin.getDrawable("dopesheet-timelineFade");
        this.fadeRightRegion = new TextureRegion(EditorGlobals.skin.getRegion("dopesheet-timelineFade"));
        this.fadeRightRegion.flip(true, false);
        this.dopesheetFrameArrowDrawable = EditorGlobals.skin.getDrawable("dopesheet-frameArrow");
        this.dopesheetLoopStartArrowDrawable = EditorGlobals.skin.getDrawable("dopesheet-loopStartArrow");
        this.dopesheetLoopEndArrowDrawable = EditorGlobals.skin.getDrawable("dopesheet-loopEndArrow");
        this.timelineZoomSlider = new Slider(0.0f, 1.0f, 1.0E-4f, false, EditorGlobals.skin, "timelineZoom");
        this.timelineZoomSlider.setName("dopesheetzoom");
        float zoomSnap = 0.1f;
        this.timelineZoomSlider.setAnimateDuration(zoomSnap);
        this.timelineZoomSlider.setValue(0.24f);
        Interpolation interpolation = Interpolation.pow3Out;
        this.timelineZoomSlider.setVisualInterpolation(interpolation);
        interpolation = Interpolation.pow3OutInverse;
        this.timelineZoomSlider.setVisualInterpolationInverse(interpolation);
        this.scrollContent = new Actor() {
            @Override
            public void setSize(float width, float height) {
            }
        };
        Actor thisActor = (Actor)this;
        this.scrollPane = new ScrollPane((DopesheetTimeline)thisActor, ((DopesheetTimeline)thisActor).scrollContent);
        this.scrollPane.showFadeEdges = false;
        this.scrollPane.setFlickScroll(false);
        this.scrollPane.setScrollingDisabled(false, true);
        this.frameButton = new Button(EditorGlobals.skin, "frame");
        this.keyFirstButton = EditorGlobals.createImageButton("keyFirst", "left");
        this.keyPrevButton = EditorGlobals.createImageButton("keyPrev", "right");
        this.playBackwardButton = EditorGlobals.createToggleImageButton("playBackward", "leftToggle");
        this.playForwardButton = EditorGlobals.createToggleImageButton("playForward", "rightToggle");
        this.keyNextButton = EditorGlobals.createImageButton("keyNext", "left");
        this.keyLastButton = EditorGlobals.createImageButton("keyLast", "right");
        this.repeatButton = EditorGlobals.createToggleImageButton("repeat", UiStyleNames.BTN_GHOST);
        int minCheckCount = 0;
        ButtonGroup buttonGroup = new EditorButtonGroup(this.playForwardButton, this.playBackwardButton);
        buttonGroup.setMinCheckCount(minCheckCount);
        this.table = new Table();
        this.table.pad(7.0f, 4.0f, 5.0f, 2.0f);
        this.table.add(this.keyFirstButton);
        this.table.add(this.keyPrevButton).padLeft(-1.0f);
        this.table.add(this.playBackwardButton).padLeft(4.0f);
        this.table.add(this.playForwardButton).padLeft(-1.0f);
        this.table.add(this.keyNextButton).padLeft(4.0f);
        this.table.add(this.keyLastButton).padLeft(-1.0f);
        this.table.add(this.repeatButton).padLeft(4.0f);
        new EditorTooltip(this.keyFirstButton, EditorGlobals.localizeTooltip("Jump to animation start"), "First Key");
        new EditorTooltip(this.keyPrevButton, EditorGlobals.localizeTooltip("Jump to previous key"), "Previous Key");
        new EditorTooltip(this.keyNextButton, EditorGlobals.localizeTooltip("Jump to next key"), "Next Key");
        new EditorTooltip(this.keyLastButton, EditorGlobals.localizeTooltip("Jump to last key"), "Last Key");
        new EditorTooltip(this.repeatButton, EditorGlobals.localizeTooltip("Repeat animation"), "Toggle Repeat");
        new EditorTooltip(this.playForwardButton, EditorGlobals.localizeTooltip("Play forward"), "Play Forward");
        new EditorTooltip(this.playBackwardButton, EditorGlobals.localizeTooltip("Play backward"), "Play Backward");
        new EditorTooltip(this.timelineZoomSlider, EditorGlobals.localizeTooltip("Zoom timeline"));
        new EditorTooltip(this.frameButton, EditorGlobals.localizeTooltip("Zoom timeline to show all keys"));
        this.scrollPane.addCaptureListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                if (inputEvent.getButton() == Input.Buttons.LEFT) {
                    if (scrollPane.isScrollX()) {
                        scrollX = -scrollPane.getVisualScrollX();
                        invalidate();
                    }
                }
                return true;
            }
        });
        this.frameButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                frameButton.clearActions();
                float maxFrame = EditorGlobals.editor.getMaxAnimationDuration();
                float startZoom = frameWidth;
                float targetZoom = Math.min(12.5f, (getWidth() - frameOffsetX - 48.0f) / maxFrame / EditorGlobals.rowHeightScale) * EditorGlobals.rowHeightScale;
                setScrollOffset(0.0f);
                invalidate();
                validate();
                isFramingAll = true;
                frameButton.addAction(new TemporalAction(EditorGlobals.advancedPrefs.animations ? 0.7f : 0.1f) {
                    @Override
                    public void update(float percent) {
                        float minZoom = MathUtils.clamp(0.8f * (30.0f / EditorGlobals.editor.project.fps), 0.044f, 0.8f);
                        float zoom = Interpolation.fade.apply(startZoom, targetZoom, percent);
                        float sliderValue = (float)Math.sqrt((zoom - minZoom) * (150.0f - minZoom)) / (150.0f - minZoom);
                        DopesheetTimeline.this.timelineZoomSlider.setValue(MathUtils.clamp(sliderValue, 0.0f, 1.0f));
                    }
                });
            }
        });
        this.dragAndDrop = new ActorGestureListener(10.0f, 0.3f, 1.1f, 0.15f) {
            @Override
            public void pan(InputEvent inputEvent, float x, float y, float deltaX, float deltaY) {
                if (!EditorGlobals.isRightButtonPressed()) {
                    return;
                }
                setScrollOffset(scrollX + deltaX);
                invalidate();
                onPanned(deltaX, deltaY);
            }

            @Override
            public void fling(InputEvent inputEvent, float velocityX, float velocityY, int button) {
                if (!EditorGlobals.isRightButton(button)) {
                    return;
                }
                if (Math.abs(velocityX) > 150.0f) {
                    flingTime = 0.33f;
                    flingVelocity = velocityX / 2.0f;
                }
            }
        };
        this.addListener(this.dragAndDrop);
        this.scrollPane.addListener(this.dragAndDrop);
        this.repeatButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginGroup();
                int skeletonCount = EditorGlobals.editor.project.skeletons.size;
                for (int skeletonIndex = 0; skeletonIndex < skeletonCount; ++skeletonIndex) {
                    SkeletonModel skeleton = EditorGlobals.editor.project.skeletons.get(skeletonIndex);
                    AnimationModel animation = skeleton.getSelectedAnimation(true);
                    if (animation == null || animation.loopEnabled == repeatButton.isChecked()) continue;
                    UndoManager.record(animation);
                    animation.loopEnabled = repeatButton.isChecked();
                }
                if (repeatButton.isChecked() && currentFrame > EditorGlobals.editor.getMaxAnimationDuration()) {
                    if (EditorGlobals.editor.isPlayingAnimation()) {
                        setCurrentFrame(EditorGlobals.editor.getMaxAnimationDuration());
                    } else {
                        setCurrentFrame(0.0f);
                    }
                }
            }
        });
        this.playForwardButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!playForwardButton.isChecked()) {
                    setCurrentFrame(Math.round(currentFrame));
                    EditorGlobals.editor.applyAnimations(false, 0.0f, true);
                } else {
                    EditorGlobals.editor.activeAnimationsDirty = true;
                    AnimationKeyStateManager.clearKeyStates();
                    if (currentFrame == 0.0f) {
                        EditorGlobals.editor.resetLastFrame = true;
                    }
                    EditorGlobals.editor.applyAnimations(false, 0.0f, true);
                    EditorGlobals.ui.imagePreviewTooltip.hideTooltip(true);
                }
                EditorGlobals.ui.updateToolbar();
            }
        });
        this.playBackwardButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!playBackwardButton.isChecked()) {
                    setCurrentFrame(Math.round(currentFrame));
                } else {
                    AnimationKeyStateManager.clearKeyStates();
                }
                EditorGlobals.editor.applyAnimations(false, 0.0f, true);
                EditorGlobals.ui.updateToolbar();
            }
        });
        this.keyNextButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (keyTimes.isEmpty()) {
                    return;
                }
                float previousFrame = currentFrame;
                float firstKey = keyTimes.first();
                float lastKey = EditorGlobals.editor.getMaxAnimationDuration();
                float loopStart = EditorGlobals.ui.dopesheet.loopStartFrame;
                float loopEnd = EditorGlobals.ui.dopesheet.loopEndFrame;
                int keyCount;
                int keyIndex;
                if (loopStart != -1.0f && loopEnd != -1.0f) {
                    firstKey = -1.0f;
                    keyCount = keyTimes.size;
                    float keyFrame;
                    for (keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                        keyFrame = keyTimes.get(keyIndex);
                        if (!(keyFrame < loopStart)) {
                            if (keyFrame > loopEnd) break;
                            firstKey = keyFrame;
                            break;
                        }
                    }
                    if (firstKey == -1.0f) {
                        return;
                    }
                    lastKey = firstKey;
                    keyCount = keyTimes.size;
                    for (keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                        keyFrame = keyTimes.get(keyIndex);
                        if (keyFrame < loopStart) continue;
                        if (keyFrame > loopEnd) break;
                        lastKey = keyFrame;
                    }
                }
                keyIndex = 0;
                int totalKeys = keyTimes.size;
                for (keyCount = 0; keyCount < totalKeys; ++keyCount) {
                    loopStart = keyTimes.get(keyCount);
                    if (loopStart < firstKey) continue;
                    if (loopStart > lastKey) break;
                    if (loopStart > currentFrame) {
                        setCurrentFrame(loopStart);
                        keyIndex = 1;
                        break;
                    }
                }
                if (keyIndex == 0 && keyTimes.notEmpty()) {
                    setCurrentFrame(repeatButton.isChecked() ? firstKey : lastKey);
                }
                EditorGlobals.editor.audioManager.play(currentFrame / EditorGlobals.editor.project.fps);
                EditorGlobals.editor.applyAnimations(true, previousFrame, true);
                EditorGlobals.ui.updateToolbar();
            }
        });
        this.keyPrevButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (keyTimes.isEmpty()) {
                    return;
                }
                float firstKey = keyTimes.first();
                float lastKey = EditorGlobals.editor.getMaxAnimationDuration();
                float loopStart = EditorGlobals.ui.dopesheet.loopStartFrame;
                float loopEnd = EditorGlobals.ui.dopesheet.loopEndFrame;
                float keyFrame;
                int keyIndex;
                int keyCount;
                if (loopStart != -1.0f && loopEnd != -1.0f) {
                    firstKey = -1.0f;
                    keyCount = keyTimes.size;
                    for (keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                        keyFrame = keyTimes.get(keyIndex);
                        if (!(keyFrame < loopStart)) {
                            if (keyFrame > loopEnd) break;
                            firstKey = keyFrame;
                            break;
                        }
                    }
                    if (firstKey == -1.0f) {
                        return;
                    }
                    lastKey = firstKey;
                    keyCount = keyTimes.size;
                    for (keyIndex = 0; keyIndex < keyCount; ++keyIndex) {
                        keyFrame = keyTimes.get(keyIndex);
                        if (keyFrame < loopStart) continue;
                        if (keyFrame > loopEnd) break;
                        lastKey = keyFrame;
                    }
                }
                keyIndex = 0;
                for (keyCount = keyTimes.size - 1; keyCount >= 0; --keyCount) {
                    keyFrame = keyTimes.get(keyCount);
                    if (keyFrame < firstKey) break;
                    if (!(keyFrame > lastKey || !(keyFrame < currentFrame))) {
                        setCurrentFrame(keyFrame);
                        keyIndex = 1;
                        break;
                    }
                }
                if (keyIndex == 0 && keyTimes.notEmpty()) {
                    setCurrentFrame(repeatButton.isChecked() ? lastKey : firstKey);
                }
                EditorGlobals.editor.audioManager.play(currentFrame / EditorGlobals.editor.project.fps);
                boolean forceUpdate = true;
                EditorGlobals.editor.applyAnimations(false, 0.0f, forceUpdate);
                EditorGlobals.ui.updateToolbar();
            }
        });
        this.keyFirstButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                float loopStart = EditorGlobals.ui.dopesheet.loopStartFrame;
                float loopEnd = EditorGlobals.ui.dopesheet.loopEndFrame;
                if (loopStart != -1.0f && loopEnd != -1.0f) {
                    setCurrentFrame(loopStart);
                } else {
                    setCurrentFrame(0.0f);
                }
                scrollPane.setScrollX(0.0f);
                EditorGlobals.editor.audioManager.play(currentFrame / EditorGlobals.editor.project.fps);
                boolean forceUpdate = true;
                EditorGlobals.editor.applyAnimations(false, 0.0f, forceUpdate);
                EditorGlobals.ui.updateToolbar();
            }
        });
        this.keyLastButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                float loopStart = EditorGlobals.ui.dopesheet.loopStartFrame;
                float loopEnd = EditorGlobals.ui.dopesheet.loopEndFrame;
                if (loopStart != -1.0f && loopEnd != -1.0f) {
                    setCurrentFrame(loopEnd);
                } else {
                    setCurrentFrame(EditorGlobals.editor.getMaxAnimationDuration());
                }
                scrollPane.setScrollPercentX(1.0f);
                EditorGlobals.editor.audioManager.play(currentFrame / EditorGlobals.editor.project.fps);
                boolean forceUpdate = true;
                EditorGlobals.editor.applyAnimations(false, 0.0f, forceUpdate);
                EditorGlobals.ui.updateToolbar();
            }
        });
        ToggleClickListener clickListener = new ToggleClickListener(this);
        float tapInterval = 0.2f;
        clickListener.setTapCountInterval(tapInterval);
        this.addListener(clickListener);
        this.addListener(new InputListener() {
            private float lastAudioFrame;

            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                if (button != Input.Buttons.LEFT) {
                    return false;
                }
                EditorGlobals.editor.isScrubbing = true;
                EditorGlobals.ui.dopesheet.dopesheet.itemList.setWidthFrozen(true);
                EditorGlobals.editor.viewportFocused = false;
                EditorGlobals.editor.dopesheetFocused = true;
                EditorGlobals.editor.treeFocused = false;
                if (!UndoManager.canRedo()) {
                    UndoManager.beginGroup();
                    AnimationKeyStateManager.commitChanges();
                }
                float frame;
                lastScrubFrame = frame = xToFrame(Math.max(15.0f, Math.min(getWidth() - 15.0f, x)));
                if (EditorGlobals.isShiftDown()) {
                    setCurrentFrame(frame);
                } else {
                    setCurrentFrame(Math.round(frame));
                }
                if (currentFrame == 0.0f) {
                    EditorGlobals.editor.resetLastFrame = true;
                    lastScrubFrame = -1.0f;
                }
                EditorGlobals.editor.audioManager.stop();
                float loopStart = EditorGlobals.ui.dopesheet.loopStartFrame;
                float loopEnd = EditorGlobals.ui.dopesheet.loopEndFrame;
                if (loopStart != -1.0f && loopEnd != -1.0f) {
                    if (loopStart > loopEnd) {
                        float swap = loopStart;
                        loopStart = loopEnd;
                        loopEnd = swap;
                    }
                    wrapScrubInLoop = frame >= loopStart && frame <= loopEnd;
                } else {
                    float maxFrame = EditorGlobals.editor.getMaxAnimationDuration();
                    loopStart = EditorGlobals.ui.dopesheet.loopStartFrame;
                    loopEnd = EditorGlobals.ui.dopesheet.loopEndFrame;
                    if (loopStart != -1.0f && loopEnd != -1.0f) {
                        maxFrame = Math.max(maxFrame, loopEnd);
                        maxFrame = Math.max(maxFrame, loopStart);
                    }
                    wrapScrubInLoop = frame < maxFrame;
                }
                EditorGlobals.editor.applyAnimations(false, 0.0f, true);
                EditorGlobals.ui.mainToolbar.refreshTransformFields();
                this.lastAudioFrame = -1.0f;
                return true;
            }

            @Override
            public void touchDragged(InputEvent inputEvent, float x, float y, int pointer) {
                float frame = xToFrame(Math.max(15.0f, Math.min(getWidth() - 15.0f, x)));
                if (x > getWidth() - 15.0f) {
                    autoScrollDirection = 1.0f;
                    return;
                }
                if (x < 15.0f) {
                    autoScrollDirection = -1.0f;
                    return;
                }
                autoScrollDirection = 0.0f;
                boolean isMovingForward = frame > lastScrubFrame;
                boolean isFirstDrag = lastScrubFrame == -1.0f;
                lastScrubFrame = frame;
                float previousFrame = currentFrame;
                if (wrapScrubInLoop && repeatButton.isChecked()) {
                    frame = wrapFrame(frame);
                }
                if (EditorGlobals.isShiftDown()) {
                    setCurrentFrame(frame);
                } else {
                    setCurrentFrame(Math.round(frame));
                }
                if (currentFrame < previousFrame || isFirstDrag) {
                    previousFrame = -1.0f;
                }
                EditorGlobals.editor.applyAnimations(isMovingForward, previousFrame, false);
                EditorGlobals.ui.mainToolbar.refreshTransformFields();
                if (currentFrame != this.lastAudioFrame) {
                    if (this.lastAudioFrame == -1.0f && EditorGlobals.editor.activeAnimationsDirty) {
                        EditorGlobals.editor.updateActiveAnimations();
                    }
                    float audioTime = currentFrame / EditorGlobals.editor.project.fps;
                    AudioManager audioManager = EditorGlobals.editor.audioManager;
                    Gdx.graphics.requestRendering();
                    synchronized (audioManager.audioBuffers) {
                        if (!audioManager.audioSources.isEmpty() && !(audioManager.stopDelay > 0.0f)) {
                            audioManager.stopDelay = 0.1f;
                            if (!audioManager.isPlaying) {
                                audioManager.play(audioTime);
                            } else {
                                audioManager.startTime = audioTime;
                                audioManager.lastTime = audioTime;
                                audioManager.startNanos = System.nanoTime();
                                audioManager.lastClockOffset = 0.0f;
                                audioManager.clockElapsed = 0.0f;
                                ObjectMap.Values<AudioSourcePair> values = audioManager.audioSources.values();
                                while (values.hasNext()) {
                                    AudioSourcePair audioSource = values.next();
                                    AL10.alSourcef(audioSource.leftSource, AL11.AL_SEC_OFFSET, audioTime - audioSource.startTime);
                                    AL10.alSourcef(audioSource.rightSource, AL11.AL_SEC_OFFSET, audioTime - audioSource.startTime);
                                }
                            }
                        }
                    }
                    this.lastAudioFrame = currentFrame;
                }
            }

            @Override
            public void touchUp(InputEvent inputEvent, float x, float y, int pointer, int button) {
                EditorGlobals.ui.dopesheet.dopesheet.itemList.setWidthFrozen(false);
                autoScrollDirection = 0.0f;
                EditorGlobals.editor.isScrubbing = false;
                float frame = xToFrame(Math.max(15.0f, Math.min(getWidth() - 15.0f, x)));
                if (wrapScrubInLoop && repeatButton.isChecked()) {
                    frame = wrapFrame(frame);
                }
                if (!EditorGlobals.isShiftDown()) {
                    frame = Math.round(frame);
                }
                setCurrentFrame(frame);
                boolean forceUpdate = true;
                EditorGlobals.editor.applyAnimations(false, 0.0f, forceUpdate);
                EditorGlobals.ui.mainToolbar.refreshTransformFields();
                EditorGlobals.editor.audioManager.play(frame / EditorGlobals.editor.project.fps);
            }

            @Override
            public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor fromActor) {
                if (pointer == -1) {
                    EditorGlobals.stage.setScrollFocus(DopesheetTimeline.this);
                }
            }

            @Override
            public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor toActor) {
                if (pointer == -1) {
                    EditorGlobals.stage.setScrollFocus((Actor)null);
                }
            }

            @Override
            public boolean scrolled(InputEvent inputEvent, float x, float y, float amountX, float amountY) {
                int amount = (int)amountY;
                float zoom = timelineZoomSlider.getValue() + 0.03f * -Math.signum(amount);
                timelineZoomSlider.setValue(MathUtils.clamp(zoom, 0.0f, 1.0f));
                return true;
            }
        });
    }

    protected void onPanned(float x, float y) {
    }

    @Override
    public final void layout() {
        if (this.frameLabelCache == null) {
            this.frameLabelCache = EditorGlobals.defaultFont.newFontCache();
        }
        float labelSpacing = Dopesheet.defaultRowHeight + 25.0f * Math.max(0.0f, 1.0f - this.frameWidth / 1.2f);
        int frameStep = EditorGlobals.computeTickStep(labelSpacing, this.frameWidth);
        float stepWidth = frameStep * this.frameWidth;
        float maxX = this.getWidth() + 30.0f;
        BitmapFont font = this.frameLabelCache.getFont();
        this.frameLabelCache.clear();
        if (frameStep == 0) {
            return;
        }
        float loopStart = EditorGlobals.ui.dopesheet.loopStartFrame;
        float loopEnd = EditorGlobals.ui.dopesheet.loopEndFrame;
        int frame = 0;
        GlyphLayout glyphLayout = EditorGlobals.glyphLayout;
        for (float labelX = this.frameOffsetX + this.scrollX; labelX < maxX; labelX += stepWidth) {
            String label = String.valueOf(frame);
            glyphLayout.setText(font, label);
            if (loopStart != -1.0f && loopEnd != -1.0f) {
                this.frameLabelCache.setColor(frame >= loopStart && frame <= loopEnd ? Dopesheet.loopRangeLabelColor : Dopesheet.frameLabelColor);
            } else {
                this.frameLabelCache.setColor(Dopesheet.frameLabelColor);
            }
            this.frameLabelCache.addText(label, Math.round(labelX - glyphLayout.width / 2.0f), 36.0f);
            frame += frameStep;
        }
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        GestureDetector gestureDetector = this.dragAndDrop.getGestureDetector();
        if (!gestureDetector.isPanning() && this.scrollX > 0.0f) {
            Gdx.graphics.requestRendering();
            this.scrollX = Math.max(0.0f, this.scrollX - Math.max(15.0f, this.scrollX * 5.0f) * delta);
            this.invalidate();
            this.flingTime = 0.0f;
            this.flingVelocity = 0.0f;
        }
        if (this.autoScrollDirection != 0.0f) {
            Gdx.graphics.requestRendering();
            float newScrollX = this.scrollX - delta * EditorGlobals.editor.project.fps * this.frameWidth * this.autoScrollDirection;
            if (newScrollX > 0.0f) {
                newScrollX = 0.0f;
            }
            this.scrollPane.setScrollX(-newScrollX);
            this.scrollX = newScrollX;
            float frame;
            if (this.autoScrollDirection > 0.0f) {
                frame = this.xToFrame(this.getWidth() - 15.0f);
            } else {
                frame = this.xToFrame(15.0f);
            }
            boolean movedForward = this.autoScrollDirection > 0.0f && frame > this.lastScrubFrame;
            this.lastScrubFrame = frame;
            float previousFrame = this.currentFrame;
            if (this.wrapScrubInLoop && this.repeatButton.isChecked()) {
                frame = this.wrapFrame(frame);
            }
            if (EditorGlobals.isShiftDown()) {
                this.setCurrentFrame(frame);
            } else {
                this.setCurrentFrame(Math.round(frame));
            }
            EditorGlobals.editor.applyAnimations(movedForward, previousFrame, false);
            EditorGlobals.ui.mainToolbar.refreshTransformFields();
            this.invalidate();
            this.ownerDopesheet.refresh();
        }
        if (this.flingTime > 0.0f) {
            Gdx.graphics.requestRendering();
            float flingFactor = this.flingTime / 0.33f;
            this.isScrollSyncEnabled = false;
            this.setScrollOffset(this.scrollX + this.flingVelocity * flingFactor * delta);
            this.isScrollSyncEnabled = true;
            this.invalidate();
            this.flingTime -= delta;
            if (this.flingTime <= 0.0f) {
                this.flingVelocity = 0.0f;
            }
        }
        float minZoom = MathUtils.clamp(0.8f * (30.0f / EditorGlobals.editor.project.fps), 0.044f, 0.8f);
        float oldZoom = this.frameWidth;
        float zoom = Interpolation.pow2In.apply(minZoom, 150.0f, this.timelineZoomSlider.getVisualValue());
        if (oldZoom != zoom) {
            float scrollFrames = this.scrollX / oldZoom;
            float anchorX = this.scrollX != 0.0f ? this.currentFrame * oldZoom + this.scrollX : this.scrollX;
            if (anchorX < 0.0f || anchorX >= this.getWidth()) {
                anchorX = this.getWidth() / 2.0f;
            }
            float oldAnchorFrames = anchorX / oldZoom;
            float newAnchorFrames = anchorX / zoom;
            this.isScrollSyncEnabled = false;
            if (this.isFramingAll) {
                this.setScrollOffset(0.0f);
            } else {
                this.setScrollOffset(Math.min(0.0f, scrollFrames * zoom - (oldAnchorFrames - newAnchorFrames) * zoom));
            }
            this.isScrollSyncEnabled = true;
            this.frameWidth = zoom;
            this.invalidate();
            if (EditorGlobals.actions != null) {
                this.ownerDopesheet.refresh();
            }
            if (this.timelineZoomSlider.getValue() == this.timelineZoomSlider.getVisualValue()) {
                this.isFramingAll = false;
            }
        }
        float contentWidth = Math.round(this.frameOffsetX + EditorGlobals.editor.getMaxAnimationDuration() * zoom) + 25;
        contentWidth -= this.getWidth() - this.scrollPane.getWidth();
        if (contentWidth != this.scrollContent.getWidth()) {
            this.isScrollSyncEnabled = false;
            this.scrollContent.setWidth(contentWidth);
            this.scrollPane.invalidate();
            this.scrollPane.validate();
            this.scrollPane.setScrollX(-this.scrollX);
            this.isScrollSyncEnabled = true;
        }
        boolean overscrollX = this.scrollPane.getMaxX() == 0.0f && this.scrollX < 0.0f;
        if (this.scrollPane.isForceScrollX() != overscrollX) {
            this.isScrollSyncEnabled = false;
            this.scrollPane.setForceScroll(overscrollX, false);
            this.scrollPane.invalidate();
            this.scrollPane.validate();
            this.isScrollSyncEnabled = true;
        }
        float visualScrollX = this.scrollPane.getScrollX();
        float scrollPaneX = this.scrollPane.getVisualScrollX();
        if (this.isUserScrolling && scrollPaneX != visualScrollX) {
            this.scrollX = -scrollPaneX;
            this.invalidate();
        } else {
            this.isUserScrolling = false;
        }
        if (this.scrollPane.isDragging()) {
            if (Math.abs(this.scrollX - -this.scrollPane.getScrollX()) > 1.0E-5f) {
                this.scrollX = -this.scrollPane.getVisualScrollX();
                this.invalidate();
            }
        }
    }

    public final void setScrollOffset(float offset) {
        this.scrollX = Math.min(35.0f, offset);
        this.scrollPane.setScrollX(-this.scrollX);
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        this.validate();
        float drawWidth = this.getWidth();
        float drawHeight = this.getHeight();
        batch.end();
        ShapeRenderer shapes = EditorGlobals.viewport.shapeRenderer;
        shapes.setTransformMatrix(batch.getTransformMatrix());
        shapes.translate(-0.625f, 0.375f, 0.0f);
        shapes.setProjectionMatrix(batch.getProjectionMatrix());
        float labelSpacing = Dopesheet.defaultRowHeight + 15.0f * Math.max(0.0f, 1.0f - this.frameWidth / 1.2f);
        int frameStep = EditorGlobals.computeTickStep(labelSpacing, this.frameWidth);
        float stepWidth = frameStep * this.frameWidth;
        frameStep = Math.min(frameStep - 1, 4);
        float subTickWidth = stepWidth / (frameStep + 1);
        shapes.begin(ShapeType.Line);
        float loopStart = EditorGlobals.ui.dopesheet.loopStartFrame;
        float loopEnd = EditorGlobals.ui.dopesheet.loopEndFrame;
        float markerY;
        float lineX;
        float duration;
        float frame;
        for (duration = this.frameOffsetX + this.scrollX; duration < drawWidth; duration += stepWidth) {
            if (loopStart != -1.0f && loopEnd != -1.0f) {
                lineX = Math.round((duration - this.frameOffsetX - this.scrollX) / this.frameWidth);
                shapes.setColor(lineX >= loopStart && lineX <= loopEnd ? Dopesheet.loopRangeLabelColor : Dopesheet.frameLabelColor);
            } else {
                shapes.setColor(Dopesheet.frameLabelColor);
            }
            lineX = Math.round(duration);
            shapes.line(lineX, 1.0f, lineX, 16.0f);
            float subTickX = duration + subTickWidth;
            markerY = 0.0f;
            while (markerY < frameStep) {
                if (!(subTickX < 0.0f)) {
                    if (loopStart != -1.0f && loopEnd != -1.0f) {
                        frame = Math.round((subTickX - this.frameOffsetX - this.scrollX) / this.frameWidth);
                        shapes.setColor(frame >= loopStart && frame <= loopEnd ? Dopesheet.loopRangeLabelColor : Dopesheet.frameLabelColor);
                    } else {
                        shapes.setColor(Dopesheet.frameLabelColor);
                    }
                    lineX = Math.round(subTickX);
                    shapes.line(lineX, 1.0f, lineX, 10.0f);
                }
                markerY += 1.0f;
                subTickX += subTickWidth;
            }
        }
        if (loopStart != -1.0f) {
            duration = Math.round(this.frameToX(loopStart));
            shapes.setColor(Dopesheet.loopMarkerColor);
            shapes.line(duration, 0.0f, duration, 16.0f);
        }
        if (loopEnd != -1.0f) {
            duration = Math.round(this.frameToX(loopEnd));
            shapes.setColor(Dopesheet.loopMarkerColor);
            shapes.line(duration, 0.0f, duration, 16.0f);
        }
        duration = EditorGlobals.editor.getMaxAnimationDuration();
        lineX = Math.round(this.frameToX(this.currentFrame));
        GhostingPrefs ghosting = EditorGlobals.prefs.ghosting;
        markerY = 15.0f;
        if (ghosting.showFramesBefore) {
            shapes.setColor(EditorGlobals.adjustLightness(EditorGlobals.tempColorWithAlpha(ghosting.framesBeforeTint, 1.0f), 0.15f, 0.75f));
            frame = this.currentFrame;
            if (frame > duration) {
                frame = duration;
            }
            if (duration > 0.0f) {
                if (ghosting.loop && frame - ghosting.framesBefore < 0.0f) {
                    float beforeWrapX = Math.round(this.frameToX((duration + (frame - ghosting.framesBefore)) % duration));
                    float beforeEndX = Math.round(this.frameToX(duration));
                    shapes.line(lineX, markerY, this.frameToX(0.0f), markerY);
                    shapes.line(beforeWrapX, markerY, beforeEndX, markerY);
                } else {
                    float frameX = Math.round(this.frameToX(frame));
                    float beforeStartX = Math.round(this.frameToX(Math.max(0.0f, frame - ghosting.framesBefore)));
                    shapes.line(frameX, markerY, beforeStartX, markerY);
                }
            }
            if (ghosting.anchor) {
                float anchorBefore = frame;
                frame = anchorBefore - anchorBefore % ghosting.framesStep;
                frame += ghosting.framesStep;
            }
            int beforeCount = duration == 0.0f ? 1 : Math.min(200, (int)(ghosting.framesBefore / ghosting.framesStep));
            for (frameStep = 0; frameStep < beforeCount; ++frameStep) {
                frame -= ghosting.framesStep;
                if (frame < 0.0f) {
                    if (!ghosting.loop) break;
                    frame += duration;
                }
                stepWidth = Math.round(this.frameToX(frame));
                shapes.line(stepWidth, markerY - 3.0f, stepWidth, markerY + 4.0f);
            }
        }
        if (ghosting.showFramesAfter) {
            shapes.setColor(EditorGlobals.adjustLightness(EditorGlobals.tempColorWithAlpha(ghosting.framesAfterTint, 1.0f), 0.15f, 0.75f));
            frame = this.currentFrame;
            if (ghosting.loop && frame >= duration) {
                frame = 0.0f;
            }
            if (duration > 0.0f) {
                if (ghosting.loop && frame + ghosting.framesAfter > duration) {
                    float afterWrapX = Math.round(this.frameToX((frame + ghosting.framesAfter) % duration));
                    float afterEndX = Math.round(this.frameToX(duration));
                    shapes.line(lineX, markerY, afterEndX, markerY);
                    shapes.line(this.frameToX(0.0f), markerY, afterWrapX, markerY);
                } else {
                    float afterStart = frame;
                    float afterEnd = frame + ghosting.framesAfter;
                    if (!ghosting.loop) {
                        afterStart = Math.min(duration, afterStart);
                        afterEnd = Math.min(duration, afterEnd);
                    }
                    stepWidth = Math.round(this.frameToX(afterStart));
                    subTickWidth = Math.round(this.frameToX(afterEnd));
                    shapes.line(stepWidth, markerY, subTickWidth, markerY);
                }
            }
            if (ghosting.anchor) {
                float anchorAfter = frame;
                frame = anchorAfter - anchorAfter % ghosting.framesStep;
            }
            int afterCount = duration == 0.0f ? 1 : Math.min(200, (int)(ghosting.framesAfter / ghosting.framesStep));
            for (frameStep = 0; frameStep < afterCount; ++frameStep) {
                frame += ghosting.framesStep;
                if (ghosting.loop) {
                    if (frame >= duration) {
                        frame = duration == 0.0f ? 0.0f : frame - duration;
                    }
                } else if (frame > duration) break;
                stepWidth = Math.round(this.frameToX(frame));
                shapes.line(stepWidth, markerY - 3.0f, stepWidth, markerY + 4.0f);
            }
        }
        shapes.setColor(DopesheetKeyCanvas.durationLineColor);
        lineX = Math.round(this.frameToX(duration));
        shapes.line(lineX, 0.0f, lineX, 16.0f);
        shapes.setColor(UiTheme.current().dopesheet.playheadNeedle);
        lineX = Math.round(this.frameToX(this.currentFrame));
        shapes.line(lineX, 0.0f, lineX, 16.0f);
        if (this.ownerDopesheet.keyCanvas.isOffsetting || this.ownerDopesheet.keyCanvas.offsetWrapKeys.notEmpty()) {
            shapes.setColor(DopesheetKeyCanvas.durationLineColor);
            frame = Math.round(this.frameToX(this.ownerDopesheet.keyCanvas.offsetFrame));
            shapes.line(frame, 0.0f, frame, 16.0f);
        }
        shapes.end();
        batch.begin();
        if (loopStart != -1.0f) {
            frame = Math.round(this.frameToX(loopStart)) - 1;
            this.dopesheetLoopStartArrowDrawable.draw(batch, frame, 14.0f, 6.0f, 6.0f);
        }
        if (loopEnd != -1.0f) {
            frame = Math.round(this.frameToX(loopEnd));
            this.dopesheetLoopEndArrowDrawable.draw(batch, frame - 6.0f, 14.0f, 6.0f, 6.0f);
        }
        this.dopesheetFrameArrowDrawable.draw(batch, lineX - 6.0f, 14.0f, 11.0f, 6.0f);
        FloatArray keyTimeList = this.keyTimes;
        DopesheetFilterPanel filterPanel = this.ownerDopesheet.dopesheetFilterPanel;
        keyTimeList.size = 0;
        int groupCount = this.ownerDopesheet.itemList.timelineGroups.size;
        for (frameStep = 0; frameStep < groupCount; ++frameStep) {
            TimelineGroupModel timelineGroupModel = this.ownerDopesheet.itemList.timelineGroups.get(frameStep);
            int timelineCount = timelineGroupModel.timelines.size;
            for (int j = 0; j < timelineCount; ++j) {
                TimelineModel timelineModel = timelineGroupModel.timelines.get(j);
                if (!filterPanel.isTimelineShown(timelineModel.timelineClass)) continue;
                int insertIndex = 0;
                Object[] keys = timelineModel.keys.items;
                int keyCount = timelineModel.keys.size;
                for (int k = 0; k < keyCount; ++k) {
                    AnimationKey animationKey = (AnimationKey)keys[k];
                    float[] existingTimes = keyTimeList.items;
                    int timeCount = keyTimeList.size;
                    boolean placed = false;
                    while (insertIndex < timeCount) {
                        float existingTime = existingTimes[insertIndex];
                        if (existingTime == animationKey.time) {
                            placed = true;
                            break;
                        }
                        if (existingTime > animationKey.time) {
                            keyTimeList.insert(insertIndex, animationKey.time);
                            placed = true;
                            break;
                        }
                        ++insertIndex;
                    }
                    if (!placed) {
                        keyTimeList.add(animationKey.time);
                    }
                }
            }
        }
        float[] sortedTimes = keyTimeList.items;
        int keyTimeCount = keyTimeList.size;
        for (groupCount = 0; groupCount < keyTimeCount; ++groupCount) {
            float keyX = Math.round(this.frameToX(sortedTimes[groupCount]));
            this.dopesheetTimelineKeyDrawable.draw(batch, keyX - 6.0f, 0.0f, 11.0f, 11.0f);
        }
        this.frameLabelCache.draw(batch);
        if (loopStart != -1.0f) {
            this.drawFrameLabel(batch, loopStart, Integer.toString(Math.round(loopStart)), Dopesheet.loopMarkerColor);
        }
        if (loopEnd != -1.0f) {
            this.drawFrameLabel(batch, loopEnd, Integer.toString(Math.round(loopEnd)), Dopesheet.loopMarkerColor);
        }
        DopesheetKeyCanvas keyCanvas = this.ownerDopesheet.keyCanvas;
        if (keyCanvas.dragCurrentFrame != Integer.MIN_VALUE) {
            float dragDelta = keyCanvas.dragCurrentFrame - keyCanvas.dragStartFrame;
            float dragFrame = Math.max(0.0f, keyCanvas.dragCurrentFrame);
            if (!EditorGlobals.isShiftDown()) {
                this.drawFrameLabel(batch, dragFrame, Integer.toString(Math.round(dragDelta)), DopesheetKeyCanvas.durationLineColor);
            } else {
                String deltaText = Float.toString(Math.round(dragDelta * 10.0f) / 10.0f);
                if (deltaText.endsWith(".0")) {
                    deltaText = deltaText.substring(0, deltaText.length() - 2);
                }
                this.drawFrameLabel(batch, dragFrame, deltaText, DopesheetKeyCanvas.durationLineColor);
            }
        }
        float roundedFrame = Math.round(this.currentFrame * 10.0f) / 10.0f;
        int wholeFrame = Math.round(this.currentFrame);
        if (wholeFrame == roundedFrame || EditorGlobals.editor.isPlayingAnimation()) {
            this.drawFrameLabel(batch, this.currentFrame, Integer.toString(wholeFrame), UiTheme.current().dopesheet.playheadNeedle);
        } else {
            this.drawFrameLabel(batch, this.currentFrame, Float.toString(roundedFrame), UiTheme.current().dopesheet.playheadNeedle);
        }
        this.dopesheetTimelineFadeDrawable.draw(batch, 0.0f, 0.0f, 15.0f, drawHeight);
        batch.draw(this.fadeRightRegion, this.getWidth() - 15.0f, 0.0f, 15.0f, drawHeight);
    }

    private void drawFrameLabel(Batch batch, float frame, String text, Color color) {
        GlyphLayout glyphLayout = EditorGlobals.glyphLayout;
        EditorGlobals.defaultFont.setColor(color);
        glyphLayout.setText(EditorGlobals.defaultFont, text);
        EditorGlobals.defaultFont.draw(batch, text, Math.round(this.frameToX(frame) - glyphLayout.width / 2.0f), 36.0f);
    }

    final float wrapFrame(float frame) {
        float loopStart = EditorGlobals.ui.dopesheet.loopStartFrame;
        float loopEnd = EditorGlobals.ui.dopesheet.loopEndFrame;
        if (!this.repeatButton.isChecked()) {
            loopStart = -1.0f;
            loopEnd = -1.0f;
        }
        float wrapEnd = Integer.MAX_VALUE;
        float loopLength;
        if (loopStart != -1.0f && loopEnd != -1.0f) {
            if (loopStart > loopEnd) {
                loopLength = loopStart;
                loopStart = loopEnd;
                loopEnd = loopLength;
            }
            wrapEnd = loopEnd;
        } else {
            loopStart = 0.0f;
            loopEnd = EditorGlobals.editor.getMaxAnimationDuration();
            if (this.repeatButton.isChecked()) {
                wrapEnd = loopEnd;
            }
        }
        loopLength = wrapEnd - loopStart;
        if (frame < loopStart) {
            if (this.repeatButton.isChecked() && loopLength > 0.0f) {
                while (frame < loopStart) {
                    frame += loopLength;
                }
            } else {
                frame = loopStart;
            }
        } else if (frame >= wrapEnd) {
            if (this.repeatButton.isChecked() && loopLength > 0.0f) {
                while (frame >= wrapEnd) {
                    frame -= loopLength;
                }
            } else {
                frame = wrapEnd;
            }
        }
        return frame;
    }

    public final boolean advancePlayback(float delta) {
        if (EditorGlobals.editor.isScrubbing) {
            return false;
        }
        if (EditorGlobals.actions.selectionBox instanceof PoseSelectionBox || EditorGlobals.isCtrlDown()) {
            return false;
        }
        float newPlaybackFrame = this.playbackFrame;
        float newFrame;
        if (this.playBackwardButton.isChecked()) {
            newFrame = this.currentFrame - delta * EditorGlobals.editor.project.fps;
            newPlaybackFrame -= delta * EditorGlobals.editor.project.fps;
        } else {
            newFrame = this.currentFrame + delta * EditorGlobals.editor.project.fps;
            newPlaybackFrame += delta * EditorGlobals.editor.project.fps;
        }
        this.setCurrentFrame(this.wrapFrame(newFrame));
        this.playbackFrame = this.wrapFrame(newPlaybackFrame);
        return this.currentFrame != newFrame;
    }

    public final void stepForward() {
        float previousFrame = this.currentFrame;
        this.setCurrentFrame(this.wrapFrame(this.currentFrame + 1.0f));
        this.advancePlayback(0.0f);
        EditorGlobals.editor.applyAnimations(true, previousFrame, true);
        EditorGlobals.ui.updateToolbar();
    }

    public final void stepBackward() {
        this.setCurrentFrame(this.wrapFrame(this.currentFrame - 1.0f));
        this.advancePlayback(0.0f);
        boolean forceUpdate = true;
        EditorGlobals.editor.applyAnimations(false, 0.0f, forceUpdate);
        EditorGlobals.ui.updateToolbar();
    }

    public void setCurrentFrame(float frame) {
        if (frame < 0.0f || Float.isInfinite(frame) || Float.isNaN(frame)) {
            frame = 0.0f;
        }
        this.currentFrame = frame;
        this.playbackFrame = frame;
        NumericTextField searchTextField = EditorGlobals.ui.dopesheet.currentFrameField;
        if (EditorGlobals.editor.isPlayingAnimation()) {
            searchTextField.decimals = 0;
        } else {
            searchTextField.decimals = 1;
        }
        searchTextField.setValue(this.ownerDopesheet.timeline.currentFrame);
        if (EditorGlobals.ui.dopesheet.autoScrollButton.isChecked() && !EditorGlobals.editor.isScrubbing && EditorGlobals.editor.isPlayingAnimation()) {
            this.scrollToCurrentFrame(true);
        }
        EditorGlobals.tree.resetEventEditState();
    }

    public final void scrollToCurrentFrame(boolean center) {
        float centerX = this.getWidth() * 0.5f;
        if (center) {
            if (this.currentFrame == this.xToFrame(centerX)) return;
        } else if (!(this.currentFrame < this.xToFrame(this.getWidth() * 0.15f)) && !(this.currentFrame > this.xToFrame(this.getWidth() * 0.85f))) {
            return;
        }
        this.isScrollSyncEnabled = false;
        this.scrollX = Math.min(0.0f, -(this.currentFrame * this.frameWidth - centerX + this.frameOffsetX));
        this.scrollPane.setScrollX(-this.scrollX);
        this.invalidate();
        this.isScrollSyncEnabled = true;
    }

    public final float xToFrame(float x) {
        return Math.max(0.0f, (x - this.frameOffsetX - this.scrollX) / this.frameWidth);
    }

    public final float frameToX(float frame) {
        return this.frameOffsetX + frame * this.frameWidth + this.scrollX;
    }

    public final void updateRepeatButton() {
        boolean hasAnimation = false;
        boolean loopEnabled = false;
        int skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeleton = EditorGlobals.editor.project.skeletons.get(j);
            AnimationModel animation = skeleton.getSelectedAnimation(true);
            if (animation == null) continue;
            if (!hasAnimation) {
                hasAnimation = true;
                loopEnabled = animation.loopEnabled;
                continue;
            }
            if (loopEnabled == animation.loopEnabled) continue;
            return;
        }
        if (hasAnimation) {
            this.repeatButton.setChecked(loopEnabled);
        }
    }

    static final class ScrollPane extends EditorScrollPane {
        private DopesheetTimeline timeline;

        ScrollPane(DopesheetTimeline dopesheetTimeline, Actor actor) {
            super(actor);
            this.timeline = dopesheetTimeline;
        }

        @Override
        public void scrollX(float pixels) {
            super.scrollX(pixels);
            if (this.timeline.isScrollSyncEnabled && !EditorGlobals.isRightButtonPressed()) {
                this.timeline.isUserScrolling = true;
            }
        }
    }

    static final class ToggleClickListener extends ClickListener {
        private float lastClickX = Integer.MAX_VALUE;
        private DopesheetTimeline timeline;

        ToggleClickListener(DopesheetTimeline dopesheetTimeline) {
            this.timeline = dopesheetTimeline;
        }

        @Override
        public void clicked(InputEvent inputEvent, float x, float y) {
            if (this.getTapCount() % 2 == 0 || !EditorGlobals.advancedPrefs.doubleClick) {
                if (Math.abs(this.lastClickX - x) <= this.getTapSquareSize() * 0.66f) {
                    this.timeline.playForwardButton.toggle();
                }
                this.lastClickX = Integer.MAX_VALUE;
            } else {
                this.lastClickX = x;
            }
        }
    }
}
