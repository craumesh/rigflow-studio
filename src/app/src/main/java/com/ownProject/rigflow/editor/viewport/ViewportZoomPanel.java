package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.input.GestureDetector;
import com.badlogic.gdx.input.GestureDetector.GestureAdapter;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.ProgressBar;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.settings.SettingsDialog;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.HoverCursorInputListener;

public class ViewportZoomPanel {
    private float flingVelocityX;
    private float flingVelocityY;
    private float flingTimer;
    public boolean isPanning;
    public boolean isGesturePanning;
    private boolean isMovePanActive;
    public boolean zoomEnabled = true;
    public final boolean horizontal;
    public Table table;
    public Slider editorZoomSlider;
    public Button zoomResetButton;
    public Button zoomFitButton;
    public float targetZoom = 1.0f;
    public float startZoom;
    public float zoomAnimTime;
    public boolean zoomToCursor;
    public boolean isDragZooming;
    private Vector2 dragStartPos = new Vector2();
    public boolean adjustPositionOnZoom = true;
    public boolean isZooming;
    private float pinchStartZoom;
    Actor actor;
    public OrthographicCamera orthographicCamera;
    public final Vector2 centerOffset = new Vector2();
    private Vector3 savedCameraPos = new Vector3();
    private Vector3 tempUnprojectVec = new Vector3();
    public float baseMaxZoom;
    float maxZoom = this.baseMaxZoom = 6.0f;
    private GestureDetector gestureDetector = new GestureDetector(0.0f, 0.3f, 1.1f, 0.15f, new GestureAdapter() {
        @Override
        public boolean pan(float x, float y, float deltaX, float deltaY) {
            onPan(x, y, deltaX, deltaY);
            return true;
        }

        @Override
        public boolean fling(float velocityX, float velocityY, int button) {
            onFling(velocityX, velocityY);
            return true;
        }
    });

    public ViewportZoomPanel(Actor viewportActor, OrthographicCamera camera) {
        this(viewportActor, camera, false);
    }

    public ViewportZoomPanel(Actor viewportActor, OrthographicCamera camera, boolean horizontal) {
        this.actor = viewportActor;
        this.orthographicCamera = camera;
        this.horizontal = horizontal;
        ViewportZoomPanel panel = this;
        this.table = new Table();
        panel.table.getColor().a = horizontal ? 1.0f : 0.43f;
        panel.editorZoomSlider = new Slider(0.0f, panel.maxZoom - 0.02f, 0.001f, !horizontal, EditorGlobals.skin,
                horizontal ? "editorZoomHoriz" : "editorZoom");
        panel.editorZoomSlider.setName("viewportzoom");
        panel.editorZoomSlider.setValue(panel.maxZoom - 1.0f);
        Interpolation interpolation = Interpolation.pow3In;
        panel.editorZoomSlider.setVisualInterpolation(interpolation);
        interpolation = Interpolation.pow3InInverse;
        panel.editorZoomSlider.setVisualInterpolationInverse(interpolation);
        if (horizontal) {
            panel.zoomResetButton = EditorGlobals.createImageButton("zoom-magnifier", UiStyleNames.BTN_GHOST_ACTION);
            panel.zoomResetButton.pad(0.0f);
            panel.zoomFitButton = EditorGlobals.createImageButton("zoom-fit", UiStyleNames.BTN_GHOST_ACTION);
            panel.zoomFitButton.pad(0.0f);
        } else {
            panel.zoomResetButton = EditorGlobals.createImageButton("zoom-magnifier", "blank");
            panel.zoomResetButton.padLeft(panel.zoomResetButton.getPadLeft() + 1.0f);
            panel.zoomResetButton.padRight(panel.zoomResetButton.getPadRight() - 1.0f);
            panel.zoomResetButton.padBottom(-1.0f);
            panel.zoomFitButton = EditorGlobals.createImageButton("zoom-fit", "blank");
            panel.zoomFitButton.padTop(0.0f);
        }
        new EditorTooltip(panel.zoomResetButton, EditorGlobals.localizeTooltip("Zoom to 100%"), "Zoom To 100%");
        new EditorTooltip(panel.zoomFitButton, EditorGlobals.localizeTooltip("Zoom to fit"), "Zoom To Fit");
        this.layoutControls();
        ViewportZoomPanel thisPanel = this;
        thisPanel.zoomResetButton.addListener(new ZoomResetButtonListener(thisPanel));
        thisPanel.zoomResetButton.addListener(new HoverCursorInputListener(EditorCursor.hand));
        thisPanel.zoomFitButton.addListener(new ZoomFitButtonListener(thisPanel));
        thisPanel.zoomFitButton.addListener(new HoverCursorInputListener(EditorCursor.hand));
        thisPanel.table.setTouchable(Touchable.enabled);
        if (!horizontal) {
            thisPanel.table.addListener(new InputListener() {
                @Override
                public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor fromActor) {
                    if (pointer != -1) {
                        return;
                    }
                    if (fromActor != null && thisPanel.table.isAscendantOf(fromActor)) {
                        return;
                    }
                    thisPanel.table.clearActions();
                    float fadeDuration = 0.3f;
                    thisPanel.table.addAction(Actions.alpha(1.0f, fadeDuration, null));
                }

                @Override
                public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor toActor) {
                    if (pointer != -1) {
                        return;
                    }
                    if (toActor != null && thisPanel.table.isAscendantOf(toActor)) {
                        return;
                    }
                    thisPanel.table.clearActions();
                    float fadeDuration = EditorGlobals.advancedPrefs.animations ? 1.4f : 0.5f;
                    thisPanel.table.addAction(Actions.sequence(Actions.delay(0.7f), Actions.alpha(0.43f, fadeDuration, null)));
                }
            });
        }
        thisPanel.editorZoomSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ProgressBar slider = (ProgressBar)thisPanel.editorZoomSlider;
                thisPanel.targetZoom = thisPanel.maxZoom - slider.getValue();
                if (thisPanel.zoomAnimTime <= 0.0f) {
                    thisPanel.startZoom = thisPanel.orthographicCamera.zoom;
                    thisPanel.zoomAnimTime = 0.5f;
                    thisPanel.zoomToCursor = false;
                }
            }
        });
    }

    public final void layoutControls() {
        this.table.clearChildren();
        if (this.horizontal) {
            this.table.add(this.editorZoomSlider).width(76.0f).height(18.0f).spaceRight(2.0f);
            this.table.add(this.zoomResetButton).size(22.0f, 20.0f).spaceRight(1.0f);
            this.table.add(this.zoomFitButton).size(22.0f, 20.0f);
        } else {
            this.table.add(this.editorZoomSlider).height(94.0f).row();
            this.table.add(this.zoomResetButton).row();
            this.table.add(this.zoomFitButton);
        }
        this.table.pack();
    }

    public float getHorizontalMargin() {
        return 15.0f;
    }

    public float getBottomMargin() {
        return 0.0f;
    }

    public Vector2 computeCenterOffset(float zoom) {
        this.savedCameraPos.set(this.orthographicCamera.position);
        float savedZoom = this.orthographicCamera.zoom;
        this.orthographicCamera.position.set(0.0f, 0.0f, 0.0f);
        this.orthographicCamera.zoom = zoom;
        this.orthographicCamera.update();
        this.centerOffset.set(this.actor.getWidth() / 2.0f, this.actor.getHeight() / 2.0f);
        EditorGlobals.stage.stageToScreenCoordinates(this.actor.localToStageCoordinates(this.centerOffset));
        this.orthographicCamera.unproject(EditorGlobals.legacyScreenCoords(this.tempUnprojectVec.set(this.centerOffset, 0.0f)));
        this.centerOffset.set(this.tempUnprojectVec.x, this.tempUnprojectVec.y);
        this.orthographicCamera.position.set(this.savedCameraPos);
        this.orthographicCamera.zoom = savedZoom;
        this.orthographicCamera.update();
        return this.centerOffset;
    }

    public final void onTouchDown(int button, boolean ignoreButton) {
        if (this.isGesturePanning && this.isZooming) {
            this.dragStartPos.set(Gdx.input.getX(), Gdx.input.getY());
        }
        if (!this.isGesturePanning) {
            this.pinchStartZoom = this.targetZoom;
            if (ignoreButton) {
                this.isPanning = false;
                this.isZooming = false;
            } else {
                this.isPanning = this.isPanButton(button);
                this.isZooming = EditorGlobals.isCtrlDown();
            }
        }
        this.flingTimer = 0.0f;
    }

    public final void onTouchUp() {
        this.isMovePanActive = false;
        if (!this.isGesturePanning) {
            this.isPanning = false;
            this.isDragZooming = false;
        }
    }

    public final void setPanMode(boolean active, boolean zoomMode, boolean trackCursor) {
        if (active) {
            this.isZooming = zoomMode;
            this.isPanning = true;
            this.isGesturePanning = true;
            this.dragStartPos.set(Gdx.input.getX(), Gdx.input.getY());
            this.flingTimer = 0.0f;
            this.gestureDetector.reset();
            this.gestureDetector.touchDown(Gdx.input.getX(), Gdx.input.getY(), 0, Input.Buttons.LEFT);
            this.isMovePanActive = trackCursor;
        } else {
            this.gestureDetector.reset();
            this.gestureDetector.touchUp(Gdx.input.getX(), Gdx.input.getY(), 0, Input.Buttons.LEFT);
            this.isZooming = false;
            this.isPanning = false;
            this.isDragZooming = false;
            this.isGesturePanning = false;
        }
    }

    public final void onMouseMoved(float x, float y) {
        if (this.isGesturePanning && this.isMovePanActive) {
            this.gestureDetector.touchDragged(x, y, 0);
        }
    }

    public final void onPan(float x, float y, float deltaX, float deltaY) {
        this.screenToWorld(EditorGlobals.setTempVec2B(x, y));
        if (!this.isPanning) {
            this.isZooming = EditorGlobals.isCtrlDown();
            this.isPanning = true;
            this.dragStartPos.set(x, y);
        }
        if (this.isZooming) {
            this.zoomToCursor = true;
            this.isDragZooming = true;
            Slider slider = this.editorZoomSlider;
            this.editorZoomSlider.setValue(MathUtils.clamp(slider.getValue() + deltaY * 0.006f, slider.getMinValue(), slider.getMaxValue()));
        } else {
            this.orthographicCamera.position.sub(deltaX * this.orthographicCamera.zoom, -deltaY * this.orthographicCamera.zoom, 0.0f);
            this.orthographicCamera.update();
        }
    }

    public final boolean onFling(float velocityX, float velocityY) {
        if (this.isZooming) {
            return false;
        }
        if (Math.abs(velocityX) > 150.0f) {
            this.flingTimer = 0.23f;
            this.flingVelocityX = velocityX / 2.0f * this.targetZoom;
        }
        if (Math.abs(velocityY) > 150.0f) {
            this.flingTimer = 0.23f;
            this.flingVelocityY = -velocityY / 2.0f * this.targetZoom;
        }
        return true;
    }

    public final void onZoomPinch(float initialDistance, float distance) {
        if (!this.zoomEnabled) {
            return;
        }
        this.targetZoom = this.pinchStartZoom + (initialDistance - distance) / 200.0f;
        if (this.targetZoom < 0.02f) {
            this.targetZoom = 0.02f;
        }
        if (this.targetZoom > this.maxZoom) {
            this.targetZoom = this.maxZoom;
        }
        Slider slider = this.editorZoomSlider;
        this.editorZoomSlider.setValue(MathUtils.clamp(this.maxZoom - this.targetZoom, slider.getMinValue(), slider.getMaxValue()));
        this.orthographicCamera.zoom = this.startZoom = this.targetZoom;
        this.zoomAnimTime = 0.0f;
        this.zoomToCursor = true;
        this.isDragZooming = false;
    }

    public final boolean onScrolled(int amount) {
        if (!this.canScrollZoom()) {
            return false;
        }
        if (!this.zoomEnabled) {
            return false;
        }
        float normalizedZoom = Math.min(1.2f, (this.targetZoom - 0.02f) / (this.maxZoom - 0.02f) * 3.5f);
        this.targetZoom += Interpolation.pow2.apply(0.02f, 0.2f, normalizedZoom) * Math.signum(amount) * EditorGlobals.advancedPrefs.getBoneScaleFactor();
        if (this.targetZoom < 0.02f) {
            this.targetZoom = 0.02f;
        }
        if (this.targetZoom > this.maxZoom) {
            this.targetZoom = this.maxZoom;
        }
        Slider slider = this.editorZoomSlider;
        this.editorZoomSlider.setValue(MathUtils.clamp(this.maxZoom - this.targetZoom, slider.getMinValue(), slider.getMaxValue()));
        this.zoomAnimTime = 0.5f;
        this.startZoom = this.orthographicCamera.zoom;
        this.zoomToCursor = true;
        this.isDragZooming = false;
        return true;
    }

    private Vector2 screenToWorld(Vector2 screenPos) {
        this.orthographicCamera.unproject(EditorGlobals.legacyScreenCoords(EditorGlobals.tempVec3A.set(screenPos.y, screenPos.y, 0.0f)));
        return screenPos.set(EditorGlobals.tempVec3A.x, EditorGlobals.tempVec3A.y);
    }

    public final void update(float delta) {
        this.maxZoom = this.baseMaxZoom * EditorGlobals.advancedPrefs.getBoneScaleFactor();
        this.editorZoomSlider.setRange(0.0f, this.maxZoom - 0.02f);
        float panDeltaY;
        float panDeltaX;
        float flingFactor;
        if (this.flingTimer > 0.0f) {
            Gdx.graphics.requestRendering();
            flingFactor = this.flingTimer / 0.23f;
            panDeltaX = this.flingVelocityX * flingFactor * delta;
            panDeltaY = this.flingVelocityY * flingFactor * delta;
            this.orthographicCamera.position.sub(panDeltaX, panDeltaY, 0.0f);
            this.flingTimer -= delta;
            if (this.flingTimer <= 0.0f) {
                this.flingVelocityX = 0.0f;
                this.flingVelocityY = 0.0f;
            }
        }
        if (this.zoomAnimTime > 0.0f && !(EditorGlobals.ui.getTopDialog() instanceof SettingsDialog)) {
            Gdx.graphics.requestRendering();
            this.zoomAnimTime = Math.max(0.0f, this.zoomAnimTime - delta);
            flingFactor = this.actor.getWidth() - 30.0f;
            panDeltaX = this.actor.getHeight() - (0.0f + 50.0f);
            panDeltaY = 0.0f + this.getBottomMargin() + 15.0f;
            Vector2 centerStagePos = EditorGlobals.tempVec2B.set(flingFactor / 2.0f + 15.0f, panDeltaX / 2.0f + panDeltaY);
            this.actor.localToStageCoordinates(centerStagePos).scl(EditorGlobals.editor.uiScale);
            Vector3 beforeWorldPos = EditorGlobals.tempVec3A;
            if (this.orthographicCamera.zoom < this.targetZoom) {
                float focusScreenY;
                if (this.zoomToCursor && EditorGlobals.advancedPrefs.zoomToMouse && !this.isDragZooming) {
                    panDeltaY = Gdx.input.getX() - centerStagePos.x;
                    float mouseOffsetY = (Gdx.graphics.getHeight() - 1 - Gdx.input.getY()) - centerStagePos.y;
                    panDeltaX = centerStagePos.x - panDeltaY;
                    focusScreenY = (Gdx.graphics.getHeight() - 1) - centerStagePos.y + mouseOffsetY;
                } else {
                    panDeltaX = centerStagePos.x;
                    focusScreenY = (Gdx.graphics.getHeight() - 1) - centerStagePos.y;
                }
                Vector2 offsetOut = this.computeCenterOffset(1.0f);
                this.orthographicCamera.unproject(EditorGlobals.legacyScreenCoords(beforeWorldPos.set(panDeltaX -= offsetOut.x, focusScreenY += offsetOut.y, 0.0f)));
                this.orthographicCamera.zoom = this.zoomAnimTime == 0.0f ? this.targetZoom : Interpolation.pow2Out.apply(this.startZoom, this.targetZoom, 1.0f - this.zoomAnimTime / 0.5f);
                this.orthographicCamera.update();
                if (this.adjustPositionOnZoom) {
                    Vector3 afterWorldPos = EditorGlobals.tempVec3B;
                    this.orthographicCamera.unproject(EditorGlobals.legacyScreenCoords(afterWorldPos.set(panDeltaX, focusScreenY, 0.0f)));
                    beforeWorldPos.sub(afterWorldPos);
                    this.orthographicCamera.position.add(beforeWorldPos);
                }
            } else {
                float zoomInScreenY;
                if (this.zoomToCursor && EditorGlobals.advancedPrefs.zoomToMouse) {
                    panDeltaX = this.isDragZooming ? this.dragStartPos.x : (float)Gdx.input.getX();
                    zoomInScreenY = this.isDragZooming ? this.dragStartPos.y : (float)Gdx.input.getY();
                } else {
                    panDeltaX = centerStagePos.x;
                    zoomInScreenY = (Gdx.graphics.getHeight() - 1) - centerStagePos.y;
                }
                Vector2 offsetIn = this.computeCenterOffset(1.0f);
                this.orthographicCamera.unproject(EditorGlobals.legacyScreenCoords(beforeWorldPos.set(panDeltaX -= offsetIn.x, zoomInScreenY += offsetIn.y, 0.0f)));
                this.orthographicCamera.zoom = this.zoomAnimTime == 0.0f ? this.targetZoom : Interpolation.pow2Out.apply(this.startZoom, this.targetZoom, 1.0f - this.zoomAnimTime / 0.5f);
                this.orthographicCamera.update();
                if (this.adjustPositionOnZoom) {
                    Vector3 afterZoomInPos = EditorGlobals.tempVec3B;
                    this.orthographicCamera.unproject(EditorGlobals.legacyScreenCoords(afterZoomInPos.set(panDeltaX, zoomInScreenY, 0.0f)));
                    this.orthographicCamera.position.add(beforeWorldPos.sub(afterZoomInPos));
                }
            }
        }
    }

    public final void setZoom(float zoom) {
        this.maxZoom = this.baseMaxZoom * EditorGlobals.advancedPrefs.getBoneScaleFactor();
        this.editorZoomSlider.setRange(0.0f, this.maxZoom - 0.02f);
        this.editorZoomSlider.setValue(this.maxZoom - zoom);
    }

    protected boolean isPanButton(int button) {
        return EditorGlobals.isRightButton(button);
    }

    protected boolean canScrollZoom() {
        return !EditorGlobals.ui.isDialogOpen();
    }

    protected float[] computeFitBounds() {
        Editor editor = EditorGlobals.editor;
        float[] bounds = editor.computeSelectionBounds(editor.project.skeletons, false, true, EditorGlobals.prefs.showBones, EditorGlobals.prefs.showRegions, EditorGlobals.prefs.showOthers, false);
        if (MathUtils.isZero(bounds[2]) && MathUtils.isZero(bounds[3])) {
            Editor editorAllBones = EditorGlobals.editor;
            bounds = editorAllBones.computeSelectionBounds(editorAllBones.project.skeletons, false, true, true, true, EditorGlobals.prefs.showOthers, false);
            if (MathUtils.isZero(bounds[2]) && MathUtils.isZero(bounds[3])) {
                Editor editorAllVisible = EditorGlobals.editor;
                bounds = editorAllVisible.computeSelectionBounds(editorAllVisible.project.skeletons, false, true, true, true, true, false);
                if (MathUtils.isZero(bounds[2]) && MathUtils.isZero(bounds[3])) {
                    Editor editorAll = EditorGlobals.editor;
                    bounds = editorAll.computeSelectionBounds(editorAll.project.skeletons, false, true, true, true, true, true);
                }
            }
        }
        return bounds;
    }

    public static ViewportZoomPanel getActiveZoomPanel() {
        Actor scrollFocus = EditorGlobals.stage.getScrollFocus();
        if (scrollFocus == EditorGlobals.ui.viewportContainer.overlayActor) {
            return EditorGlobals.ui.viewportContainer.viewportZoomPanel;
        }
        if (scrollFocus == EditorGlobals.ui.previewPanel.viewportWidget) {
            return EditorGlobals.ui.previewPanel.viewportZoomPanel;
        }
        return EditorGlobals.ui.topBar.viewportZoomPanel;
    }
}

