package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Event;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ActorGestureListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.utils.Scaling;
import com.badlogic.gdx.utils.StreamUtils;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.ExportImage;
import com.ownProject.rigflow.editor.export.ExportSettings;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import com.ownProject.rigflow.editor.export.PreviewTimeoutException;
import com.ownProject.rigflow.editor.export.encoder.ImageSequenceEncoder;
import com.ownProject.rigflow.editor.playback.AnimationPlaybackController;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.viewport.ViewportContainer;
import com.ownProject.rigflow.editor.viewport.ViewportRenderer;
import com.ownProject.rigflow.editor.viewport.ViewportZoomPanel;
import java.io.Serializable;
import java.util.concurrent.ThreadPoolExecutor;

public final class ExportPreviewPanel extends Table implements Runnable {
    final ExportDialog parentDialog;
    public OrthographicCamera orthographicCamera;
    public ViewportZoomPanel viewportZoomPanel;
    public Actor canvas;
    final Vector3 savedCameraPosition = new Vector3();
    final float[] zoomBounds = new float[4];
    int cropDragEdges = 0;
    float cropX;
    float cropY;
    float cropWidth;
    float cropHeight;
    float targetCropX;
    float targetCropY;
    float targetCropWidth;
    float targetCropHeight;
    float boundsX;
    float boundsY;
    float boundsWidth;
    float boundsHeight;
    float targetBoundsX;
    float targetBoundsY;
    float targetBoundsWidth;
    float targetBoundsHeight;
    float fullWidth;
    float fullHeight;
    boolean isDraggingCrop;
    boolean isCropFollowingTarget;
    private long lastRefreshFrameId;
    final ThreadPoolExecutor threadPoolExecutor = EditorGlobals.createThreadPool(1, 300, "ExportPreview", true, true);
    Texture previewTexture;
    boolean isZoomFitPending;
    boolean isAwaitingFirstPreview = true;
    Container messageContainer;
    private Label messageLabel;
    public Cell contentCell;
    public ExportImagePanel exportImagePanel;
    AnimatedProgressBar progressBar;
    Action progressBarAction;
    boolean isPreviewAborted;
    public boolean isAutoCropPending;
    ImageSequenceEncoder imageSequenceEncoder;
    public boolean isRefreshSuspended;
    public final ChangeListener changeListener = new ChangeListener() {
        @Override
        public void changed(ChangeEvent changeEvent, Actor actor) {
            if (actor instanceof NumericSlider && ((NumericSlider)actor).slider.isDragging()) {
                boolean isFrameSlider = exportImagePanel != null && exportImagePanel.playbackControlsBar != null && actor == exportImagePanel.playbackControlsBar.frameSlider;
                if (!isFrameSlider) {
                    return;
                }
            }
            parentDialog.exportPreviewPanel.requestRefresh();
        }
    };

    public ExportPreviewPanel(ExportDialog exportDialog) {
        this.parentDialog = exportDialog;
        this.orthographicCamera = new OrthographicCamera();
        this.canvas = new Actor() {
            @Override
            public void act(float delta) {
                viewportZoomPanel.update(delta);
                float targetY;
                if (!exportImagePanel.cropCheckBox.isChecked()) {
                    targetCropWidth = fullWidth;
                    targetCropHeight = fullHeight;
                } else {
                    targetCropWidth = exportImagePanel.cropWidthField.getValue();
                    targetCropHeight = exportImagePanel.cropHeightField.getValue();
                    if (exportImagePanel.sizeModeSelectBox.getSelection().first().equals(EditorGlobals.localize("Fit"))) {
                        float fitWidth = Integer.MAX_VALUE;
                        targetY = Integer.MAX_VALUE;
                        boolean hasFitWidth = !exportImagePanel.fitWidthField.getText().isEmpty();
                        boolean hasFitHeight = !exportImagePanel.fitHeightField.getText().isEmpty();
                        if (hasFitWidth || hasFitHeight) {
                            if (hasFitWidth) {
                                fitWidth = (int)exportImagePanel.fitWidthField.getValue();
                            }
                            if (hasFitHeight) {
                                targetY = (int)exportImagePanel.fitHeightField.getValue();
                            }
                            Vector2 fitted = Scaling.fit.apply(targetCropWidth, targetCropHeight, fitWidth, targetY);
                            if (exportImagePanel.enlargeCheckBox.isChecked() || fitted.x <= targetCropWidth || fitted.y <= targetCropHeight) {
                                targetCropWidth = EditorGlobals.ceilSnap(fitted.x);
                                targetCropHeight = EditorGlobals.ceilSnap(fitted.y);
                            }
                        }
                    } else {
                        targetCropWidth = EditorGlobals.ceilSnap(targetCropWidth * exportImagePanel.scaleSlider.value / 100.0f);
                        targetCropHeight = EditorGlobals.ceilSnap(targetCropHeight * exportImagePanel.scaleSlider.value / 100.0f);
                    }
                }
                targetCropX = -EditorGlobals.floorSnap(targetCropWidth / 2.0f);
                targetCropY = -EditorGlobals.floorSnap(targetCropHeight / 2.0f);
                if (isCropFollowingTarget) {
                    float targetX = targetCropX;
                    targetY = targetCropY;
                    float targetWidth = targetCropWidth;
                    float targetHeight = targetCropHeight;
                    EditorGlobals.animateTowards(EditorGlobals.tempVec2(cropX, cropY), EditorGlobals.setTempVec2B(targetX, targetY), 1000.0f, 6500.0f, 1000.0f, delta);
                    cropX = EditorGlobals.tempVec2A.x;
                    cropY = EditorGlobals.tempVec2A.y;
                    EditorGlobals.animateTowards(EditorGlobals.tempVec2(cropWidth, cropHeight), EditorGlobals.setTempVec2B(targetWidth, targetHeight), 1000.0f, 6500.0f, 1000.0f, delta);
                    cropWidth = EditorGlobals.tempVec2A.x;
                    cropHeight = EditorGlobals.tempVec2A.y;
                }
                float boundsX = targetBoundsX;
                targetY = targetBoundsY;
                float boundsWidth = targetBoundsWidth;
                float boundsHeight = targetBoundsHeight;
                EditorGlobals.animateTowards(EditorGlobals.tempVec2(ExportPreviewPanel.this.boundsX, boundsY), EditorGlobals.setTempVec2B(boundsX, targetY), 1000.0f, 6500.0f, 1000.0f, delta);
                ExportPreviewPanel.this.boundsX = EditorGlobals.tempVec2A.x;
                boundsY = EditorGlobals.tempVec2A.y;
                EditorGlobals.animateTowards(EditorGlobals.tempVec2(ExportPreviewPanel.this.boundsWidth, ExportPreviewPanel.this.boundsHeight), EditorGlobals.setTempVec2B(boundsWidth, boundsHeight), 1000.0f, 6500.0f, 1000.0f, delta);
                ExportPreviewPanel.this.boundsWidth = EditorGlobals.tempVec2A.x;
                ExportPreviewPanel.this.boundsHeight = EditorGlobals.tempVec2A.y;
                super.act(delta);
            }

            @Override
            public void draw(Batch gdxBatch, float parentAlpha) {
                gdxBatch.end();
                int screenWidth = Gdx.graphics.getWidth();
                int screenHeight = Gdx.graphics.getHeight();
                Serializable savedPosition;
                if (orthographicCamera.viewportWidth != screenWidth || orthographicCamera.viewportHeight != screenHeight) {
                    savedPosition = EditorGlobals.tempVec3A.set(orthographicCamera.position);
                    orthographicCamera.setToOrtho(false, screenWidth, screenHeight);
                    orthographicCamera.position.set((Vector3)savedPosition);
                }
                savedCameraPosition.set(orthographicCamera.position);
                savedPosition = viewportZoomPanel.computeCenterOffset(orthographicCamera.zoom);
                orthographicCamera.position.add(-((Vector2)savedPosition).x, -((Vector2)savedPosition).y, 0.0f);
                orthographicCamera.update();
                EditorGlobals.viewport.renderBackground(orthographicCamera, false, parentAlpha, false);
                if (!isAwaitingFirstPreview) {
                    OrthographicCamera previousCamera = EditorGlobals.viewport.camera;
                    EditorGlobals.viewport.camera = orthographicCamera;
                    EditorGlobals.viewport.lineRenderer.begin();
                    if (previewTexture != null) {
                        EditorGlobals.viewport.lineRenderer.setColor(1.0f, 1.0f, 1.0f, parentAlpha);
                        float textureX = -EditorGlobals.floorSnap(previewTexture.getWidth() / 2.0f);
                        float textureY = -EditorGlobals.floorSnap(previewTexture.getHeight() / 2.0f);
                        EditorGlobals.viewport.lineRenderer.draw(previewTexture, textureX, textureY);
                    }
                    EditorGlobals.viewport.drawBoundsBox(EditorGlobals.floorSnap(ExportPreviewPanel.this.boundsX), EditorGlobals.floorSnap(boundsY), EditorGlobals.ceilSnap(ExportPreviewPanel.this.boundsWidth), EditorGlobals.ceilSnap(ExportPreviewPanel.this.boundsHeight), ViewportRenderer.HOVER_OUTLINE_COLOR, parentAlpha);
                    if (exportImagePanel.cropCheckBox.isChecked() && !isAutoCropPending) {
                        EditorGlobals.viewport.drawBoundsBox(EditorGlobals.floorSnap(cropX), EditorGlobals.floorSnap(cropY), EditorGlobals.ceilSnap(cropWidth), EditorGlobals.ceilSnap(cropHeight), ViewportContainer.BOUNDS_OVERLAY_COLOR, parentAlpha);
                    }
                    EditorGlobals.viewport.lineRenderer.end();
                    EditorGlobals.viewport.camera = previousCamera;
                }
                orthographicCamera.position.set(savedCameraPosition);
                gdxBatch.begin();
            }
        };
        this.viewportZoomPanel = new ExportPreviewZoomPanel(this, this.canvas, this.orthographicCamera);
        this.viewportZoomPanel.baseMaxZoom = 14.0f;
        this.messageLabel = EditorGlobals.createLabel();
        this.progressBar = new AnimatedProgressBar(0.0f, 1.0f, 1.0E-4f, false);
        this.progressBar.getStyle().background = null;
        NinePatchDrawable baseDrawable = (NinePatchDrawable)EditorGlobals.skin.newDrawable(this.progressBar.getStyle().knobBefore);
        float knobHeight = 2.0f;
        baseDrawable.setMinHeight(knobHeight);
        NinePatch patch = baseDrawable.getPatch();
        patch.getColor().a = 0.0f;
        this.progressBar.getStyle().knobBefore = (Drawable)baseDrawable;
        this.progressBar.isIndeterminate = true;
        this.progressBar.barOffsetY = 0.0f;
        this.progressBar.barHeightOffset = 0.0f;
        this.progressBar.animationSpeed = 1.5f;
        this.progressBar.pulseAlpha = 0.6f;
        Container container = new Container(this.canvas);
        container.setClip(true);
        Drawable gdxDrawable = EditorGlobals.skin.getDrawable("bg-paneInner");
        container.setBackground(gdxDrawable);
        container.fill().minSize(0.0f);
        this.background(EditorGlobals.skin.getDrawable("bg-dialogRight")).pad(17.0f, 5.0f, 19.0f, 18.0f);
        this.add(container).fill().expand().minWidth(0.0f).row();
        this.contentCell = this.add().fill();
        Table zoomParent = (Table)this;
        zoomParent.addActor(((ExportPreviewPanel)zoomParent).viewportZoomPanel.table);
        this.viewportZoomPanel.table.setX(5.0f);
        gdxDrawable = EditorGlobals.skin.getDrawable("bg-mainToolbar");
        Container labelContainer = new Container(this.messageLabel);
        labelContainer.setBackground(gdxDrawable);
        this.messageContainer = labelContainer.pad(0.0f, 6.0f, 3.0f, 6.0f);
        this.messageContainer.setTouchable(Touchable.disabled);
        this.messageContainer.setVisible(false);
        Table messageParent = (Table)this;
        messageParent.addActor(((ExportPreviewPanel)messageParent).messageContainer);
        this.canvas.addListener(new InputListener() {
            private float dragStartX;
            private float dragStartY;
            private float startCropX;
            private float startCropY;
            private float startCropWidth;
            private float startCropHeight;
            private float cropScale;
            private float startFieldX;
            private float startFieldY;
            private float startFieldWidth;
            private float startFieldHeight;

            @Override
            public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor fromActor) {
                if (pointer == -1) {
                    EditorGlobals.stage.setScrollFocus(canvas);
                }
            }

            @Override
            public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor toActor) {
                if (pointer == -1) {
                    EditorGlobals.stage.setScrollFocus((Actor)null);
                }
                EditorGlobals.editor.setCursor(EditorCursor.none);
            }

            @Override
            public boolean mouseMoved(InputEvent inputEvent, float x, float y) {
                EditorGlobals.stage.setScrollFocus(canvas);
                Vector2 stagePos = EditorGlobals.stage.stageToScreenCoordinates(EditorGlobals.tempVec2(inputEvent.getStageX(), inputEvent.getStageY()));
                this.updateCropHover(stagePos);
                viewportZoomPanel.onMouseMoved(stagePos.x, stagePos.y);
                return false;
            }

            private void updateCropHover(Vector2 stagePoint) {
                cropDragEdges = 0;
                if (exportImagePanel.cropCheckBox.isChecked()) {
                    savedCameraPosition.set(orthographicCamera.position);
                    Vector2 zoomOffset = viewportZoomPanel.computeCenterOffset(orthographicCamera.zoom);
                    orthographicCamera.position.add(-zoomOffset.x, -zoomOffset.y, 0.0f);
                    orthographicCamera.update();
                    float cropWidth = ExportPreviewPanel.this.cropWidth;
                    float cropHeight = ExportPreviewPanel.this.cropHeight;
                    float cropX = ExportPreviewPanel.this.cropX;
                    float cropY = ExportPreviewPanel.this.cropY;
                    Vector3 worldPoint = orthographicCamera.unproject(EditorGlobals.legacyScreenCoords(EditorGlobals.tempVec3A.set(stagePoint.x, stagePoint.y, 0.0f)));
                    worldPoint.sub(cropX, cropY, 0.0f);
                    float tolerance = 10.0f * orthographicCamera.zoom;
                    if (worldPoint.x > -tolerance && worldPoint.x < cropWidth + tolerance && worldPoint.y > -tolerance && worldPoint.y < cropHeight + tolerance) {
                        cropDragEdges = 1;
                        if (worldPoint.x > -tolerance && worldPoint.x < tolerance) {
                            cropDragEdges |= 8;
                        }
                        if (worldPoint.x > cropWidth - tolerance && worldPoint.x < cropWidth + tolerance) {
                            cropDragEdges |= 0x10;
                        }
                        if (worldPoint.y > -tolerance && worldPoint.y < tolerance) {
                            cropDragEdges |= 4;
                        }
                        if (worldPoint.y > cropHeight - tolerance && worldPoint.y < cropHeight + tolerance) {
                            cropDragEdges |= 2;
                        }
                    }
                    EditorCursor cursor = EditorCursor.none;
                    if ((cropDragEdges & 8) != 0) {
                        cursor = (cropDragEdges & 2) != 0 ? EditorCursor.nw : ((cropDragEdges & 4) != 0 ? EditorCursor.sw : EditorCursor.ew);
                    } else if ((cropDragEdges & 0x10) != 0) {
                        cursor = (cropDragEdges & 2) != 0 ? EditorCursor.ne : ((cropDragEdges & 4) != 0 ? EditorCursor.se : EditorCursor.ew);
                    } else if ((cropDragEdges & 2) != 0) {
                        cursor = EditorCursor.ns;
                    } else if ((cropDragEdges & 4) != 0) {
                        cursor = EditorCursor.ns;
                    } else if (cropDragEdges != 0) {
                        cursor = EditorCursor.move;
                    }
                    EditorGlobals.editor.setCursor(cursor);
                    orthographicCamera.position.set(savedCameraPosition);
                }
            }

            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                if (button != Input.Buttons.LEFT) {
                    return false;
                }
                Vector2 point = EditorGlobals.stage.stageToScreenCoordinates(EditorGlobals.tempVec2(inputEvent.getStageX(), inputEvent.getStageY()));
                this.updateCropHover(point);
                if (cropDragEdges == 0) {
                    return false;
                }
                if (!isCropFollowingTarget) {
                    return false;
                }
                isCropFollowingTarget = false;
                isDraggingCrop = true;
                Vector3 worldPoint = orthographicCamera.unproject(EditorGlobals.legacyScreenCoords(EditorGlobals.tempVec3B.set(point.x, point.y, 0.0f)));
                this.dragStartX = worldPoint.x;
                this.dragStartY = worldPoint.y;
                this.startFieldX = exportImagePanel.cropXField.getValue();
                this.startFieldY = exportImagePanel.cropYField.getValue();
                this.startFieldWidth = exportImagePanel.cropWidthField.getValue();
                this.startFieldHeight = exportImagePanel.cropHeightField.getValue();
                cropX = targetCropX;
                ExportPreviewPanel.this.cropY = targetCropY;
                ExportPreviewPanel.this.cropWidth = targetCropWidth;
                ExportPreviewPanel.this.cropHeight = targetCropHeight;
                this.cropScale = MathUtils.isEqual(ExportPreviewPanel.this.cropWidth, this.startFieldWidth) ? ExportPreviewPanel.this.cropHeight / this.startFieldHeight : ExportPreviewPanel.this.cropWidth / this.startFieldWidth;
                this.startCropX = cropX;
                this.startCropY = ExportPreviewPanel.this.cropY;
                this.startCropWidth = ExportPreviewPanel.this.cropWidth;
                this.startCropHeight = ExportPreviewPanel.this.cropHeight;
                return true;
            }

            @Override
            public void touchDragged(InputEvent inputEvent, float x, float y, int pointer) {
                Vector2 point = EditorGlobals.stage.stageToScreenCoordinates(EditorGlobals.tempVec2A.set(inputEvent.getStageX(), inputEvent.getStageY()));
                Vector3 worldPoint = orthographicCamera.unproject(EditorGlobals.legacyScreenCoords(EditorGlobals.tempVec3B.set(point.x, point.y, 0.0f)));
                float pointX = worldPoint.x;
                float pointY = worldPoint.y;
                int horizontalEdges = cropDragEdges;
                if ((horizontalEdges & 8) != 0) {
                    float deltaX = pointX - this.dragStartX;
                    cropX = this.startCropX + deltaX;
                    ExportPreviewPanel.this.cropWidth = this.startCropWidth - deltaX;
                    if (ExportPreviewPanel.this.cropWidth <= 0.0f) {
                        cropX += ExportPreviewPanel.this.cropWidth - 1.0f;
                        ExportPreviewPanel.this.cropWidth = 1.0f;
                    }
                } else {
                    horizontalEdges = cropDragEdges;
                    if ((horizontalEdges & 0x10) != 0) {
                        ExportPreviewPanel.this.cropWidth = this.startCropWidth + (pointX - this.dragStartX);
                        if (ExportPreviewPanel.this.cropWidth <= 0.0f) {
                            ExportPreviewPanel.this.cropWidth = 1.0f;
                        }
                    }
                }
                int verticalEdges = cropDragEdges;
                if ((verticalEdges & 4) != 0) {
                    float deltaY = pointY - this.dragStartY;
                    ExportPreviewPanel.this.cropY = this.startCropY + deltaY;
                    ExportPreviewPanel.this.cropHeight = this.startCropHeight - deltaY;
                    if (ExportPreviewPanel.this.cropHeight <= 0.0f) {
                        ExportPreviewPanel.this.cropY += ExportPreviewPanel.this.cropHeight - 1.0f;
                        ExportPreviewPanel.this.cropHeight = 1.0f;
                    }
                } else {
                    verticalEdges = cropDragEdges;
                    if ((verticalEdges & 2) != 0) {
                        ExportPreviewPanel.this.cropHeight = this.startCropHeight + (pointY - this.dragStartY);
                        if (ExportPreviewPanel.this.cropHeight <= 0.0f) {
                            ExportPreviewPanel.this.cropHeight = 1.0f;
                        }
                    }
                }
                if (cropDragEdges == 1) {
                    cropX = this.startCropX + (pointX - this.dragStartX);
                    ExportPreviewPanel.this.cropY = this.startCropY + (pointY - this.dragStartY);
                }
                exportImagePanel.cropXField.setValue(EditorGlobals.floorSnap(this.startFieldX + (cropX - this.startCropX) / this.cropScale));
                exportImagePanel.cropYField.setValue(EditorGlobals.floorSnap(this.startFieldY + (ExportPreviewPanel.this.cropY - this.startCropY) / this.cropScale));
                exportImagePanel.cropWidthField.setValue(EditorGlobals.ceilSnap(this.startFieldWidth + (ExportPreviewPanel.this.cropWidth - this.startCropWidth) / this.cropScale));
                exportImagePanel.cropHeightField.setValue(EditorGlobals.ceilSnap(this.startFieldHeight + (ExportPreviewPanel.this.cropHeight - this.startCropHeight) / this.cropScale));
            }

            @Override
            public void touchUp(InputEvent inputEvent, float x, float y, int pointer, int button) {
                if (cropDragEdges != 0) {
                    isDraggingCrop = false;
                    cropDragEdges = 0;
                    requestRefresh();
                }
            }

            @Override
            public boolean scrolled(InputEvent inputEvent, float x, float y, float amountX, float amountY) {
                int amount = (int)amountY;
                return viewportZoomPanel.onScrolled(amount);
            }
        });
        this.canvas.addListener(new ActorGestureListener(10.0f, 0.3f, 1.1f, 0.15f) {
            @Override
            public boolean handle(Event event) {
                if (!(event instanceof InputEvent)) {
                    return false;
                }
                if (cropDragEdges != 0) {
                    InputEvent inputEvent = (InputEvent)event;
                    if (inputEvent.getButton() == Input.Buttons.LEFT) {
                        return false;
                    }
                }
                return super.handle(event);
            }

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
        this.addCaptureListener(new InputListener() {
            private boolean isResizeCursorShown;
            private boolean isResizingWidth;
            private boolean isResizingTop;
            private boolean isResizingBottom;
            private boolean isResizing;
            private float dragStartX;
            private float dragStartStageY;
            private float startWidth;
            private float startDialogY;
            private float startDialogHeight;

            @Override
            public boolean mouseMoved(InputEvent inputEvent, float x, float y) {
                if (this.isResizing) {
                    return false;
                }
                this.isResizingTop = false;
                this.isResizingBottom = false;
                this.isResizingWidth = false;
                if (!hasActions() && x < getWidth() - 11.0f && y < getHeight() - 11.0f && y > 11.0f) {
                    if (x > getWidth() - 20.0f) {
                        EditorGlobals.editor.setCursor(EditorCursor.ew);
                        this.isResizingWidth = true;
                    }
                    if (y <= 20.0f) {
                        EditorGlobals.editor.setCursor(this.isResizingWidth ? EditorCursor.se : EditorCursor.ns);
                        this.isResizingBottom = true;
                    } else if (y >= getHeight() - 19.0f) {
                        EditorGlobals.editor.setCursor(this.isResizingWidth ? EditorCursor.sw : EditorCursor.ns);
                        this.isResizingTop = true;
                    }
                }
                if (!this.isResizingWidth && !this.isResizingBottom && !this.isResizingTop && this.isResizeCursorShown) {
                    this.isResizeCursorShown = false;
                    EditorGlobals.editor.setCursor(EditorCursor.none);
                }
                this.isResizeCursorShown = this.isResizingWidth || this.isResizingBottom || this.isResizingTop;
                return false;
            }

            @Override
            public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor toActor) {
                if (this.isResizeCursorShown && pointer == -1) {
                    EditorGlobals.editor.setCursor(EditorCursor.none);
                }
            }

            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                if (!this.isResizeCursorShown || button != Input.Buttons.LEFT) {
                    return false;
                }
                inputEvent.cancel();
                this.isResizing = true;
                this.dragStartX = x;
                this.dragStartStageY = inputEvent.getStageY();
                this.startWidth = getWidth();
                this.startDialogY = parentDialog.getY();
                this.startDialogHeight = parentDialog.getHeight();
                return true;
            }

            @Override
            public void touchDragged(InputEvent inputEvent, float x, float y, int pointer) {
                if (this.isResizingWidth) {
                    setWidth(MathUtils.clamp(this.startWidth + x - this.dragStartX, 100.0f, Math.max(100.0f, EditorGlobals.stage.getWidth() - parentDialog.getRight())));
                }
                if (this.isResizingBottom) {
                    float deltaY = inputEvent.getStageY() - this.dragStartStageY;
                    deltaY = this.startDialogHeight - MathUtils.clamp(this.startDialogHeight - deltaY, parentDialog.minDialogHeight, this.startDialogHeight + this.startDialogY);
                    parentDialog.setY(this.startDialogY + deltaY);
                    parentDialog.setHeight(this.startDialogHeight - deltaY);
                } else if (this.isResizingTop) {
                    parentDialog.setHeight(MathUtils.clamp(this.startDialogHeight + inputEvent.getStageY() - this.dragStartStageY, parentDialog.minDialogHeight, EditorGlobals.stage.getHeight() - this.startDialogY - 35.0f));
                }
            }

            @Override
            public void touchUp(InputEvent inputEvent, float x, float y, int pointer, int button) {
                this.isResizing = false;
            }
        });
        this.setClip(true);
        this.setTouchable(Touchable.enabled);
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        Group group = this.canvas.getParent();
        this.progressBar.setBounds(group.getX(), group.getY() + 2.0f, group.getWidth(), 2.0f);
    }

    @Override
    public void draw(Batch gdxBatch, float parentAlpha) {
        if (this.isZoomFitPending && !this.hasActions()) {
            Gdx.app.postRunnable(new Runnable() {
                @Override
                public void run() {
                    viewportZoomPanel.zoomFitButton.toggle();
                }
            });
            this.isZoomFitPending = false;
        }
        this.parentDialog.keepWithinStage();
        Vector2 dialogTopRight = this.parentDialog.localToStageCoordinates(EditorGlobals.tempVec2A.set(this.parentDialog.getWidth(), 0.0f));
        this.setPosition(dialogTopRight.x - 12.0f, dialogTopRight.y + 45.0f);
        this.setZIndex(this.parentDialog.getZIndex() + 1);
        this.setHeight(this.parentDialog.getHeight() - 74.0f);
        this.validate();
        this.viewportZoomPanel.table.setY(24.0f + this.exportImagePanel.playbackControlsBar.getHeight());
        this.messageContainer.setPosition(Math.round((this.getWidth() - this.messageContainer.getWidth()) / 2.0f) - 6, 27.0f + this.exportImagePanel.playbackControlsBar.getHeight());
        super.draw(gdxBatch, parentAlpha);
    }

    @Override
    public void setVisible(boolean shouldShow) {
        this.requestRefresh();
        this.clearActions();
        float startWidth = this.getWidth();
        float startAlpha = this.getColor().a;
        if (shouldShow) {
            if (!this.hasParent()) {
                EditorGlobals.stage.addActor(this);
                this.setWidth(0.0f);
                this.isAwaitingFirstPreview = true;
            }
            float targetWidth = MathUtils.clamp(EditorGlobals.stage.getWidth() - this.parentDialog.getRight(), 100.0f, 600.0f);
            this.addAction(new TemporalAction(EditorGlobals.advancedPrefs.animations ? 0.4f : 0.2f, Interpolation.pow2Out) {
                @Override
                public void update(float percent) {
                    setWidth(Interpolation.linear.apply(startWidth, targetWidth, percent));
                    getColor().a = Interpolation.linear.apply(startAlpha, 1.0f, percent);
                }
            });
        } else {
            if (!this.hasParent()) {
                return;
            }
            this.addAction(new TemporalAction(EditorGlobals.advancedPrefs.animations ? 0.4f : 0.2f, Interpolation.pow2Out) {
                @Override
                public void update(float percent) {
                    setWidth(Interpolation.linear.apply(startWidth, 0.0f, percent));
                    getColor().a = Interpolation.linear.apply(startAlpha, 0.0f, percent);
                }

                @Override
                public void end() {
                    remove();
                    if (previewTexture != null) {
                        previewTexture.dispose();
                        previewTexture = null;
                        messageContainer.setVisible(false);
                        threadPoolExecutor.submit(new Runnable() {
                            @Override
                            public void run() {
                                StreamUtils.closeQuietly(ExportPreviewPanel.this.imageSequenceEncoder);
                                ExportPreviewPanel.this.imageSequenceEncoder = null;
                            }
                        });
                    }
                }
            });
        }
    }

    public void showMessage(String message) {
        if (!this.messageContainer.isVisible()) {
            this.messageContainer.setVisible(true);
            this.messageContainer.getColor().a = 0.0f;
            this.messageContainer.addAction(Actions.fadeIn(0.7f, Interpolation.fade));
        }
        this.messageLabel.setText(message);
        this.messageContainer.pack();
    }

    public void requestRefresh() {
        EditorGlobals.assertMainThread();
        if (this.isRefreshSuspended) {
            return;
        }
        if (this.lastRefreshFrameId == Gdx.graphics.getFrameId()) {
            return;
        }
        this.lastRefreshFrameId = Gdx.graphics.getFrameId();
        Gdx.app.postRunnable(this);
    }

    private void showError(String message) {
        this.threadPoolExecutor.getQueue().clear();
        this.isPreviewAborted = true;
        this.isAutoCropPending = false;
        this.isCropFollowingTarget = true;
        if (this.previewTexture != null) {
            this.previewTexture.dispose();
            this.previewTexture = null;
        }
        this.showMessage(message);
        this.progressBar.removeAction(this.progressBarAction);
        this.progressBarAction = Actions.sequence(Actions.fadeOut(0.3f, Interpolation.fade), Actions.removeActor());
        this.progressBar.addAction(this.progressBarAction);
    }

    @Override
    public void run() {
        ExportImage exportImage;
        ImageExportOperation operation;
        do {
            EditorGlobals.assertMainThread();
            if (this.exportImagePanel != this.parentDialog.getSelectedPanel()) {
                return;
            }
            if (this.exportImagePanel == null) {
                return;
            }
            if (!this.exportImagePanel.hasExportableAnimations()) {
                return;
            }
            ExportSettings exportSettings = this.exportImagePanel.buildExportSettings();
            exportImage = (ExportImage)exportSettings;
            if (this.isAutoCropPending) {
                exportImage.cropWidth = 0;
            }
            ImageExportOperation createdOperation = null;
            try {
                createdOperation = new ImageExportOperation(exportImage, true, (int)this.exportImagePanel.playbackControlsBar.frameSlider.value);
                if (createdOperation == null) {
                    throw new RuntimeException();
                }
            }
            catch (PreviewTimeoutException previewTimeout) {
                this.showError(EditorGlobals.localize("Too large for preview."));
                return;
            }
            catch (Throwable e) {
                EditorGlobals.logError("Export preview could not be prepared:", e);
                this.showError(EditorGlobals.localize("Error preparing preview."));
                return;
            }
            operation = createdOperation;
            this.exportImagePanel.playbackControlsBar.setFrameCount(operation.fullFrameCount, true);
            if (!this.isAutoCropPending) break;
            this.isAutoCropPending = false;
            this.exportImagePanel.cropXField.setValue(operation.boundsX);
            this.exportImagePanel.cropYField.setValue(operation.boundsY);
            this.exportImagePanel.cropWidthField.setValue(operation.boundsWidth);
            this.exportImagePanel.cropHeightField.setValue(operation.boundsHeight);
            this.canvas.act(0.0f);
            this.cropX = this.targetCropX;
            this.cropY = this.targetCropY;
            this.cropWidth = this.targetCropWidth;
            this.cropHeight = this.targetCropHeight;
        } while (this.hasParent());
        if (!this.hasParent()) {
            return;
        }
        if (!this.exportImagePanel.cropCheckBox.isChecked()) {
            if (operation.controllers.notEmpty()) {
                AnimationPlaybackController controller = operation.controllers.first();
                this.fullWidth = controller.outputWidth;
                this.fullHeight = controller.outputHeight;
            }
            if (this.isAwaitingFirstPreview) {
                this.canvas.act(99999.0f);
                this.cropX = this.targetCropX;
                this.cropY = this.targetCropY;
                this.cropWidth = this.targetCropWidth;
                this.cropHeight = this.targetCropHeight;
            }
        }
        if (operation.controllers.notEmpty()) {
            AnimationPlaybackController controller = operation.controllers.first();
            this.targetBoundsWidth = controller.outputWidth;
            this.targetBoundsHeight = controller.outputHeight;
            this.targetBoundsX = -EditorGlobals.floorSnap(this.targetBoundsWidth / 2.0f);
            this.targetBoundsY = -EditorGlobals.floorSnap(this.targetBoundsHeight / 2.0f);
        }
        if (operation.maxOutputWidth > 4096 || operation.maxOutputHeight > 4096) {
            this.showError(operation.maxOutputWidth + "x" + operation.maxOutputHeight + ", " + EditorGlobals.localize("Too large for preview."));
            return;
        }
        this.isPreviewAborted = false;
        this.threadPoolExecutor.submit(new RenderExportPreviewTask(this, exportImage, operation));
    }
}

