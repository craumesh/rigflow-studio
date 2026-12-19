package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ActorGestureListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.pane.EditorPane;
import com.ownProject.rigflow.editor.ui.pane.EditorViewManager;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;

public final class ViewportContainer extends Table {
    public static final Color BOUNDS_OVERLAY_COLOR = new Color(UiTheme.OBSIDIAN.accentAnimate);
    public OrthographicCamera camera;
    public OrthographicCamera setupCamera;
    public OrthographicCamera animateCamera;
    public ViewportZoomPanel viewportZoomPanel;
    public Actor overlayActor;
    final Vector3 savedCameraPos = new Vector3();
    private Vector3 tempPos = new Vector3();
    final Vector3 lastViewportOrigin = new Vector3();
    final Vector3 lastViewportSize = new Vector3();
    float boundsFadeTimer;
    boolean isDraggingBounds;

    public ViewportContainer() {
        this.setupCamera = new OrthographicCamera();
        this.animateCamera = new OrthographicCamera();
        this.camera = this.setupCamera;
        this.viewportZoomPanel = new ViewportZoomPanel(this, this.camera);
        this.overlayActor = new Actor() {
            @Override
            public void act(float delta) {
                viewportZoomPanel.update(delta);
                if (boundsFadeTimer > 0.0f) {
                    boundsFadeTimer -= delta * 2.0f;
                    if (boundsFadeTimer > 0.0f) {
                        Gdx.graphics.requestRendering();
                    } else {
                        boundsFadeTimer = 0.0f;
                    }
                }
                super.act(delta);
            }

            @Override
            public void draw(Batch batch, float parentAlpha) {
                batch.end();
                savedCameraPos.set(camera.position);
                Vector2 panOffset = viewportZoomPanel.computeCenterOffset(camera.zoom);
                camera.position.add(-panOffset.x, -panOffset.y, 0.0f);
                camera.update();
                EditorGlobals.viewport.render(camera, true);
                EditorGlobals.viewport.camera = EditorGlobals.viewport.mainCamera;
                EditorPane pane = EditorPane.findParentPane(EditorGlobals.ui.topBar);
                float bottomOffset = 0.0f - 3.0f;
                float paneHeight = pane.getHeight() - bottomOffset;
                Vector2 screenPoint = pane.localToStageCoordinates(EditorGlobals.tempVec2B.set(0.0f, bottomOffset)).scl(EditorGlobals.editor.uiScale);
                EditorGlobals.stage.stageToScreenCoordinates(screenPoint);
                Vector3 worldOrigin = EditorGlobals.ui.topBar.viewportZoomPanel.orthographicCamera.unproject(EditorGlobals.legacyScreenCoords(EditorGlobals.tempVec3A.set(screenPoint, 0.0f)));
                Vector3 worldSize = EditorGlobals.ui.topBar.viewportZoomPanel.orthographicCamera.unproject(EditorGlobals.legacyScreenCoords(EditorGlobals.tempVec3B.set(screenPoint.add(pane.getWidth(), -paneHeight), 0.0f))).sub(worldOrigin);
                if (EditorViewManager.isCameraAnimating) {
                    boundsFadeTimer = -2.0f;
                } else if (boundsFadeTimer < 0.0f) {
                    lastViewportOrigin.set(worldOrigin);
                    lastViewportSize.set(worldSize);
                    boundsFadeTimer += 1.0f;
                    Gdx.graphics.requestRendering();
                }
                if (!lastViewportOrigin.equals(worldOrigin) || !lastViewportSize.equals(worldSize) || EditorGlobals.ui.topBar.viewportZoomPanel.isPanning || viewportZoomPanel.isPanning || viewportZoomPanel.isDragZooming || viewportZoomPanel.zoomAnimTime > 0.0f || isDraggingBounds) {
                    if (!EditorViewManager.isCameraAnimating && boundsFadeTimer >= 0.0f) {
                        lastViewportOrigin.set(worldOrigin);
                        lastViewportSize.set(worldSize);
                        boundsFadeTimer = 2.0f;
                    }
                    Gdx.graphics.requestRendering();
                }
                if (boundsFadeTimer > 0.0f) {
                    Gdx.gl.glEnable(GL20.GL_BLEND);
                    EditorGlobals.viewport.shapeRenderer.setColor(EditorGlobals.tempColorWithAlpha(ViewportContainer.BOUNDS_OVERLAY_COLOR, Interpolation.pow2Out.apply(Math.min(1.0f, boundsFadeTimer / 1.4f))));
                    EditorGlobals.viewport.shapeRenderer.begin(ShapeType.Line);
                    EditorGlobals.viewport.shapeRenderer.rect(worldOrigin.x, worldOrigin.y, worldSize.x, worldSize.y);
                    EditorGlobals.viewport.shapeRenderer.end();
                }
                camera.position.set(savedCameraPos);
                batch.begin();
            }
        };
        this.overlayActor.addListener(new InputListener() {
            @Override
            public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor fromActor) {
                if (pointer == -1) {
                    EditorGlobals.stage.setScrollFocus(overlayActor);
                }
            }

            @Override
            public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor toActor) {
                if (pointer == -1) {
                    EditorGlobals.stage.setScrollFocus((Actor)null);
                }
            }

            @Override
            public boolean mouseMoved(InputEvent inputEvent, float x, float y) {
                EditorGlobals.stage.setScrollFocus(overlayActor);
                Vector2 screenCoords = EditorGlobals.stage.stageToScreenCoordinates(EditorGlobals.tempVec2(inputEvent.getStageX(), inputEvent.getStageY()));
                viewportZoomPanel.onMouseMoved(screenCoords.x, screenCoords.y);
                return false;
            }

            @Override
            public boolean scrolled(InputEvent inputEvent, float x, float y, float amountX, float amountY) {
                int amount = (int)amountY;
                return viewportZoomPanel.onScrolled(amount);
            }
        });
        this.overlayActor.addListener(new ActorGestureListener(10.0f, 0.3f, 1.1f, 0.15f) {
            private float dragX;
            private float dragY;

            @Override
            public void touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                viewportZoomPanel.onTouchDown(button, false);
                if (EditorGlobals.isLeftButton(button) && !viewportZoomPanel.isGesturePanning) {
                    isDraggingBounds = true;
                    this.dragX = x;
                    this.dragY = y;
                    centerMainViewportAt(x, y);
                }
            }

            @Override
            public void touchUp(InputEvent inputEvent, float x, float y, int pointer, int button) {
                viewportZoomPanel.onTouchUp();
                isDraggingBounds = false;
            }

            @Override
            public void pan(InputEvent inputEvent, float x, float y, float deltaX, float deltaY) {
                if (isDraggingBounds) {
                    this.dragX += deltaX;
                    this.dragY += deltaY;
                    centerMainViewportAt(this.dragX, this.dragY);
                }
                if (!EditorGlobals.isRightButtonPressed() && !viewportZoomPanel.isPanning) {
                    return;
                }
                Vector2 screenCoords = EditorGlobals.stage.stageToScreenCoordinates(EditorGlobals.tempVec2(inputEvent.getStageX(), inputEvent.getStageY()));
                viewportZoomPanel.onPan(screenCoords.x, screenCoords.y, deltaX, -deltaY);
            }

            @Override
            public void fling(InputEvent inputEvent, float velocityX, float velocityY, int button) {
                if (!EditorGlobals.isRightButton(button) && !viewportZoomPanel.isGesturePanning) {
                    return;
                }
                viewportZoomPanel.onFling(velocityX, -velocityY);
            }

            @Override
            public void zoom(InputEvent inputEvent, float initialDistance, float distance) {
                viewportZoomPanel.onZoomPinch(initialDistance, distance);
            }
        });
        Container container = new Container(this.overlayActor);
        container.setClip(true);
        Drawable backgroundDrawable = EditorGlobals.skin.getDrawable("bg-paneInner");
        container.setBackground(backgroundDrawable);
        container.fill().minSize(0.0f);
        this.add(container).fill().expand();
        this.background(EditorGlobals.skin.getDrawable("bg-paneContent")).pad(4.0f);
        this.addActor(this.viewportZoomPanel.table);
        this.viewportZoomPanel.table.setPosition(5.0f, 5.0f);
    }

    void centerMainViewportAt(float x, float y) {
        Vector2 screenPoint = EditorGlobals.stage.stageToScreenCoordinates(this.overlayActor.localToStageCoordinates(EditorGlobals.tempVec2C.set(x, y)));
        Vector3 worldPoint = this.viewportZoomPanel.orthographicCamera.unproject(EditorGlobals.legacyScreenCoords(EditorGlobals.tempVec3A.set(screenPoint, 0.0f)));
        EditorPane mainPane = EditorPane.findParentPane(EditorGlobals.ui.topBar);
        Vector2 paneStagePos = mainPane.localToStageCoordinates(EditorGlobals.tempVec2(0.0f, 0.0f));
        float bottomOffset = 0.0f;
        float paneWidth = mainPane.getWidth();
        float paneHeight = mainPane.getHeight() - bottomOffset + 3.0f;
        Vector2 panOffset = EditorGlobals.ui.topBar.viewportZoomPanel.computeCenterOffset(1.0f);
        EditorGlobals.ui.topBar.viewportZoomPanel.orthographicCamera.position.x = ((Gdx.graphics.getWidth() / 2) - paneWidth / 2.0f - paneStagePos.x + panOffset.x) * EditorGlobals.ui.topBar.viewportZoomPanel.targetZoom + worldPoint.x;
        EditorGlobals.ui.topBar.viewportZoomPanel.orthographicCamera.position.y = ((Gdx.graphics.getHeight() / 2) - bottomOffset - paneHeight / 2.0f - paneStagePos.y + panOffset.y) * EditorGlobals.ui.topBar.viewportZoomPanel.targetZoom + worldPoint.y;
    }

    @Override
    public void act(float delta) {
        this.camera = EditorGlobals.editor.animateMode ? this.animateCamera : this.setupCamera;
        this.viewportZoomPanel.orthographicCamera = this.camera;
        super.act(delta);
    }
}

