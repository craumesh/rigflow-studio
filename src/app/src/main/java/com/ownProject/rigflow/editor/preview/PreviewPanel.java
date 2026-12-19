package com.ownProject.rigflow.editor.preview;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.ActorGestureListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.graphics.g2d.TwoColorPolygonBatch;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.EditorAnimation;
import com.ownProject.rigflow.editor.model.RenderPassContext;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.animation.Animation;
import com.ownProject.rigflow.editor.runtime.animation.TrackEntry;
import com.ownProject.rigflow.editor.ui.pane.EditorPane;
import com.ownProject.rigflow.editor.ui.pane.PaneHeaderProvider;
import com.ownProject.rigflow.editor.ui.settings.IconButtonPopupMenu;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.viewport.ViewportRenderState;
import com.ownProject.rigflow.editor.viewport.ViewportZoomPanel;

public final class PreviewPanel extends Table implements PaneHeaderProvider {
    IconButtonPopupMenu settingsPopup;
    public EditorCheckBox hideControlsCheckBox;
    public EditorCheckBox playCurrentAnimationCheckBox;
    public OrthographicCamera activeCamera;
    public OrthographicCamera setupCamera;
    public OrthographicCamera animateCamera;
    public final ViewportZoomPanel viewportZoomPanel;
    public Actor viewportWidget;
    public PreviewTrackControls previewTrackControls;
    final Vector3 savedCameraPosition = new Vector3();
    final Array<AnimationModel> stalePreviewTracks = new Array<>();
    float frameAccumulator;
    private Table settingsButtonTable;
    ImageButton paneSettingsButton;
    boolean isControlsHidden;
    public boolean isRendering;

    public PreviewPanel() {
        this.setupCamera = new OrthographicCamera();
        this.animateCamera = new OrthographicCamera();
        this.activeCamera = this.setupCamera;
        this.paneSettingsButton = new ImageButton(EditorGlobals.skin, "paneSettings");
        this.hideControlsCheckBox = new EditorCheckBox(EditorGlobals.localize("Hide controls"));
        this.playCurrentAnimationCheckBox = new EditorCheckBox(EditorGlobals.localize("Play current animation"));
        this.settingsPopup = new IconButtonPopupMenu(this.paneSettingsButton);
        this.settingsPopup.defaults().pad(1.0f, 5.0f, 1.0f, 5.0f).left();
        this.settingsPopup.add(this.hideControlsCheckBox).row();
        this.settingsPopup.add(this.playCurrentAnimationCheckBox).row();
        this.settingsPopup.pack();
        new EditorTooltip(this.playCurrentAnimationCheckBox, EditorGlobals.localizeTooltip("When an animation is made active for editing, it is played in the preview"));
        this.settingsButtonTable = new Table().padBottom(1.0f);
        this.settingsButtonTable.add(this.paneSettingsButton).expand().fill().size(EditorGlobals.buttonHeight);
        this.viewportWidget = new Actor() {
            @Override
            public void act(float delta) {
                viewportZoomPanel.update(delta);
                super.act(delta);
            }

            @Override
            public void draw(Batch gdxBatch, float parentAlpha) {
                gdxBatch.end();
                savedCameraPosition.set(activeCamera.position);
                try (ViewportRenderState savedState = ViewportRenderState.save(EditorGlobals.viewport)) {
                    Vector2 offset = viewportZoomPanel.computeCenterOffset(activeCamera.zoom);
                    activeCamera.position.add(-offset.x, -offset.y, 0.0f);
                    activeCamera.update();
                    EditorGlobals.viewport.renderBackground(activeCamera, false, 1.0f, true);
                    float delta;
                    float step = delta = Math.min(Gdx.graphics.getDeltaTime(), 0.033333335f) * previewTrackControls.previewspeedSlider.value / 100.0f;
                    if (!EditorGlobals.ui.playbackPanel.interpolatedButton.isChecked()) {
                        frameAccumulator += delta;
                        delta = 1.0f / EditorGlobals.editor.project.fps;
                        step = frameAccumulator - frameAccumulator % delta;
                        frameAccumulator -= step;
                    }
                    int skeletonCount = EditorGlobals.editor.project.skeletons.size;
                    int count;
                    for (int j = 0; j < skeletonCount; ++j) {
                        SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(j);
                        stalePreviewTracks.addAll(skeletonModel.previewTracks);
                        skeletonModel.previewTracks.clear();
                        if (skeletonModel.visible) {
                            PreviewAnimationState skeletonItem = skeletonModel.animationState;
                            Array<TrackEntry> tracks = skeletonItem.tracks;
                            count = tracks.size;
                            for (int k = 0; k < count; ++k) {
                                refreshTrackEntry(tracks.get(k), true, false);
                            }
                        }
                        for (AnimationModel animation : stalePreviewTracks) {
                            if (animation.selected) continue;
                            animation.invalidateAnimation();
                        }
                        stalePreviewTracks.clear();
                    }
                    TwoColorPolygonBatch batch = EditorGlobals.viewport.twoColorPolygonBatch;
                    try (RenderPassContext.Scope ignored = RenderPassContext.suppressEditorDeform()) {
                        isRendering = true;
                        batch.setProjectionMatrix(activeCamera.combined);
                        int skeletonTotal = EditorGlobals.editor.project.skeletons.size;
                        for (skeletonCount = 0; skeletonCount < skeletonTotal; ++skeletonCount) {
                            SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(skeletonCount);
                            if (!skeletonModel.visible) continue;
                            count = skeletonModel.previewTracks.size;
                            for (int j = 0; j < count; ++j) {
                                skeletonModel.previewTracks.get(j).rebuildAnimation();
                            }
                            Skeleton skeleton = skeletonModel.previewSkeleton;
                            skeleton.setPosition(0.0f, 0.0f);
                            skeleton.setToSetupPose();
                            skeletonModel.animationState.update(step);
                            if (com.ownProject.rigflow.editor.live.LiveStudioPanel.isStateMachinePreviewEnabled()) {
                                com.ownProject.rigflow.editor.live.LiveStudioPanel.stateMachine().step(step);
                                Gdx.graphics.requestRendering();
                            }
                            if (skeletonModel.animationState.apply(skeleton)) {
                                Gdx.graphics.requestRendering();
                            }
                            skeleton.updateWorldTransform();
                            skeleton.color.set(1.0f, 1.0f, 1.0f, 1.0f);
                            EditorGlobals.viewport.clippingStats.drawSkeleton(skeleton, null, false);
                        }
                    }
                    finally {
                        isRendering = false;
                    }
                    batch.setBlendFunction(-1, -1);
                    EditorPane editorPane = EditorPane.findParentPane(EditorGlobals.ui.topBar);
                    float top = 0.0f - 3.0f;
                    float bottom = editorPane.getHeight() - top;
                    Vector2 screenPos = editorPane.localToStageCoordinates(EditorGlobals.tempVec2B.set(0.0f, top)).scl(EditorGlobals.editor.uiScale);
                    EditorGlobals.stage.stageToScreenCoordinates(screenPos);
                    Vector3 worldPos = EditorGlobals.ui.topBar.viewportZoomPanel.orthographicCamera.unproject(EditorGlobals.legacyScreenCoords(EditorGlobals.tempVec3A.set(screenPos, 0.0f)));
                    EditorGlobals.ui.topBar.viewportZoomPanel.orthographicCamera.unproject(EditorGlobals.legacyScreenCoords(EditorGlobals.tempVec3B.set(screenPos.add(editorPane.getWidth(), -bottom), 0.0f))).sub(worldPos);
                }
                finally {
                    Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
                    activeCamera.position.set(savedCameraPosition);
                    gdxBatch.begin();
                }
            }
        };
        this.previewTrackControls = new PreviewTrackControls(this);
        this.viewportZoomPanel = new ViewportZoomPanel(this.viewportWidget, this.activeCamera) {
            @Override
            public boolean isPanButton(int button) {
                return EditorGlobals.isRightButton(button) || EditorGlobals.isLeftButton(button);
            }
        };
        Container viewportContainer = new Container(this.viewportWidget);
        viewportContainer.setClip(true);
        Drawable background = EditorGlobals.skin.getDrawable("bg-paneInner");
        Container controlsContainer = viewportContainer;
        controlsContainer.setBackground(background);
        controlsContainer.fill().minSize(0.0f);
        controlsContainer = new Container(this.previewTrackControls).pad(1.0f, 5.0f, 1.0f, 1.0f);
        controlsContainer.align(controlsContainer.getAlign() | Align.right);
        controlsContainer.align(controlsContainer.getAlign() & ~Align.left);
        controlsContainer.fillY();
        Value maxWidth = (Value)(new Value() {
            @Override
            public float get(Actor actor) {
                return (int)Math.max(previewTrackControls.getMinWidth(), (getWidth() - 20.0f) * 0.4f);
            }
        });
        if (maxWidth == null) {
            throw new IllegalArgumentException("maxWidth cannot be null.");
        }
        controlsContainer.maxWidth(maxWidth);
        controlsContainer.setTouchable(Touchable.enabled);
        this.background(EditorGlobals.skin.getDrawable("bg-paneContent")).pad(4.0f);
        this.add(viewportContainer).grow();
        this.add(controlsContainer).fill();
        this.addActor(this.viewportZoomPanel.table);
        this.viewportZoomPanel.table.setPosition(5.0f, 5.0f);
        this.viewportWidget.addListener(new InputListener() {
            @Override
            public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor fromActor) {
                if (pointer == -1) {
                    EditorGlobals.stage.setScrollFocus(viewportWidget);
                }
            }

            @Override
            public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor toActor) {
                if (pointer == -1) {
                    EditorGlobals.stage.setScrollFocus(null);
                }
            }

            @Override
            public boolean mouseMoved(InputEvent inputEvent, float x, float y) {
                EditorGlobals.stage.setScrollFocus(viewportWidget);
                Vector2 stagePos = EditorGlobals.stage.stageToScreenCoordinates(EditorGlobals.tempVec2(inputEvent.getStageX(), inputEvent.getStageY()));
                viewportZoomPanel.onMouseMoved(stagePos.x, stagePos.y);
                return false;
            }

            @Override
            public boolean scrolled(InputEvent inputEvent, float x, float y, float amountX, float amountY) {
                int amount = (int)amountY;
                return viewportZoomPanel.onScrolled(amount);
            }
        });
        this.viewportWidget.addListener(new ActorGestureListener(10.0f, 0.3f, 1.1f, 0.15f) {
            @Override
            public void touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                viewportZoomPanel.onTouchDown(button, false);
            }

            @Override
            public void touchUp(InputEvent inputEvent, float x, float y, int pointer, int button) {
                viewportZoomPanel.onTouchUp();
            }

            @Override
            public void pan(InputEvent inputEvent, float x, float y, float deltaX, float deltaY) {
                if (!viewportZoomPanel.isPanning) {
                    return;
                }
                Vector2 stagePos = EditorGlobals.stage.stageToScreenCoordinates(EditorGlobals.tempVec2(inputEvent.getStageX(), inputEvent.getStageY()));
                viewportZoomPanel.onPan(stagePos.x, stagePos.y, deltaX, -deltaY);
            }

            @Override
            public void fling(InputEvent inputEvent, float velocityX, float velocityY, int button) {
                viewportZoomPanel.onFling(velocityX, -velocityY);
            }

            @Override
            public void zoom(InputEvent inputEvent, float initialDistance, float distance) {
                viewportZoomPanel.onZoomPinch(initialDistance, distance);
            }
        });
        this.paneSettingsButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (paneSettingsButton.isChecked()) {
                    settingsPopup.showMenu();
                }
            }
        });
        this.hideControlsCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                PreviewPanel panel = PreviewPanel.this;
                Container<?> controlsContainer = (Container<?>)panel.previewTrackControls.getParent();
                boolean isChanged = false;
                if (panel.hideControlsCheckBox.isChecked()) {
                    if (!panel.isControlsHidden) {
                        panel.isControlsHidden = true;
                        controlsContainer.setClip(true);
                        isChanged = true;
                    }
                } else if (panel.isControlsHidden) {
                    panel.isControlsHidden = false;
                    isChanged = true;
                }
                if (isChanged) {
                    controlsContainer.clearActions();
                    float duration = EditorGlobals.advancedPrefs.animations ? 0.3f : 0.1f;
                    if (panel.isControlsHidden) {
                        controlsContainer.addAction(Actions.fadeOut(duration, Interpolation.smooth2));
                    } else {
                        controlsContainer.addAction(Actions.fadeIn(duration, Interpolation.smooth2));
                    }
                    float startWidth = controlsContainer.getWidth();
                    float endWidth = panel.isControlsHidden ? 0.0f : controlsContainer.getPrefWidth();
                    Cell<Actor> cell = ((Table)controlsContainer.getParent()).<Actor>getCell(controlsContainer);
                    panel.previewTrackControls.addAction(new PreviewControlsWidthAction(panel, duration, cell, startWidth, endWidth, controlsContainer));
                }
            }
        });
        this.playCurrentAnimationCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                for (SkeletonModel item : EditorGlobals.editor.project.skeletons) {
                    previewTrackControls.playCurrentAnimation(item);
                }
            }
        });
    }

    @Override
    public void act(float delta) {
        this.activeCamera = EditorGlobals.editor.animateMode ? this.animateCamera : this.setupCamera;
        this.viewportZoomPanel.orthographicCamera = this.activeCamera;
        super.act(delta);
    }

    @Override
    public void layout() {
        super.layout();
        this.viewportZoomPanel.table.setVisible(this.getWidth() - (this.previewTrackControls.getParent().getWidth() + 12.0f) - 30.0f > 0.0f);
    }

     void refreshTrackEntry(TrackEntry entry, boolean checkTimelines, boolean isMixingFrom) {
        if (entry == null) {
            return;
        }
        TrackEntry mixingFrom = entry.mixingFrom;
        if (mixingFrom != null) {
            this.refreshTrackEntry(mixingFrom, checkTimelines, true);
        }
        if (!isMixingFrom) {
            TrackEntry nextEntry = entry.next;
            if (nextEntry != null) {
                this.refreshTrackEntry(nextEntry, false, false);
            }
        }
        Animation animation = entry.animation;
        if (animation instanceof EditorAnimation) {
            AnimationModel animationModel = ((EditorAnimation)animation).animationModel;
            if (!animationModel.skeleton.animations.contains(animationModel, true)) {
                animationModel.skeleton.animationState.clearTrack(entry.trackIndex);
                return;
            }
            if (!animationModel.skeleton.previewTracks.contains(animationModel, true)) {
                animationModel.skeleton.previewTracks.add(animationModel);
                this.stalePreviewTracks.removeValue(animationModel, true);
            }
            if (checkTimelines) {
                PreviewAnimationState previewState = animationModel.skeleton.animationState;
                if (entry.timelineMode.size != animation.timelines.size) {
                    previewState.animationsChanged = true;
                }
            }
        }
    }

    @Override
    public Table getHeaderTable() {
        return this.settingsButtonTable;
    }

    @Override
    public float getPrefWidth() {
        return 640.0f;
    }

    static final class PreviewControlsWidthAction extends TemporalAction {
        private Cell<Actor> cell;
        private float startWidth;
        private float endWidth;
        private Container container;
        private PreviewPanel previewPanel;

        PreviewControlsWidthAction(PreviewPanel panel, float duration, Cell<Actor> cell, float startWidth, float endWidth, Container controlsContainer) {
            super(duration);
            this.previewPanel = panel;
            this.cell = cell;
            this.startWidth = startWidth;
            this.endWidth = endWidth;
            this.container = controlsContainer;
        }

        @Override
        public void update(float percent) {
            this.cell.width(Math.round(Interpolation.smooth2.apply(this.startWidth, this.endWidth, percent)));
            this.previewPanel.previewTrackControls.invalidateHierarchy();
        }

        @Override
        public void end() {
            if (this.endWidth != 0.0f) {
                this.cell.minWidth(Value.minWidth);
                this.cell.prefWidth(Value.prefWidth);
                Value maxWidth = Value.maxWidth;
                Cell<Actor> targetCell = this.cell;
                if (maxWidth == null) {
                    throw new IllegalArgumentException("maxWidth cannot be null.");
                }
                targetCell.maxWidth(maxWidth);
                this.container.setClip(false);
            }
        }
    }
}
