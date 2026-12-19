package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.BitmapFontCache;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.Pools;
import com.ownProject.rigflow.editor.BackgroundType;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.action.BonePoseTool;
import com.ownProject.rigflow.editor.action.EditorActionManager;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.graphics.g2d.TwoColorPolygonBatch;
import com.ownProject.rigflow.editor.mesh.MeshEditMode;
import com.ownProject.rigflow.editor.mesh.MeshUvToolRenderer;
import com.ownProject.rigflow.editor.mesh.weights.PathEditMode;
import com.ownProject.rigflow.editor.mesh.weights.WeightsSelectionTool;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.ColorableModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.PointAttachmentModel;
import com.ownProject.rigflow.editor.model.RegionAttachmentModel;
import com.ownProject.rigflow.editor.model.RenderPassContext;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.model.SkinPlaceholderModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.model.TransformableModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.path.PolygonEditMode;
import com.ownProject.rigflow.editor.playback.PlaybackViewportBounds;
import com.ownProject.rigflow.editor.properties.constraint.ConstraintTypeFilterButton;
import com.ownProject.rigflow.editor.runtime.attachment.Attachment;
import com.ownProject.rigflow.editor.tool.BoneCreateTool;
import com.ownProject.rigflow.editor.tool.BoneTipTool;
import com.ownProject.rigflow.editor.tool.PoseSelectionBox;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.tool.TransformSelectionBox;
import com.ownProject.rigflow.editor.tool.mode.BoneSelectMode;
import com.ownProject.rigflow.editor.tool.mode.InteractiveEditMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.ui.color.ColorChooserDialog;
import com.ownProject.rigflow.editor.viewport.shader.ViewportGridShader;

public final class ViewportRenderer {
    public static Color DEFAULT_BG_COLOR = new Color(0x4F4F4FFF);
    private static final Color NAME_LABEL_COLOR = Color.WHITE;
    private static Color SELECTED_NAME_LABEL_COLOR = new Color(0.67f, 1.0f, 1.0f, 1.0f);
    public static final Color STATUS_SELECTED_COLOR = EditorUi.headerColor;
    public static final Color STATUS_HOVER_COLOR = new Color(0.89f, 0.89f, 0.89f, 1.0f);
    private static final Color DIMMED_NAME_LABEL_COLOR = new Color(1.0f, 1.0f, 1.0f, 0.4f);
    private static Color SELECTED_OUTLINE_COLOR = Color.CYAN;
    public static final Color HOVER_OUTLINE_COLOR = new Color(1.0f, 1.0f, 1.0f, 1.0f);
    private static Color HIDDEN_HOVER_OUTLINE_COLOR = new Color(0.65f, 0.65f, 0.65f, 1.0f);
    public static final Color DIMMED_SKELETON_COLOR = new Color(1.0f, 1.0f, 1.0f, 0.5f);
    private static final Color ORIGIN_AXIS_COLOR = new Color(0.075f, 0.085f, 0.1f, 1.0f);
    public LineRenderer lineRenderer;
    public TwoColorPolygonBatch twoColorPolygonBatch;
    public ShapeRenderer shapeRenderer;
    public ArrowRenderer arrowRenderer;
    public OrthographicCamera mainCamera;
    public OrthographicCamera camera;
    public ToolHandleRenderer toolHandleRenderer;
    public VertexAttachmentRenderer vertexRenderer;
    public MeshUvToolRenderer meshUvRenderer;
    public PathAttachmentRenderer pathRenderer;
    public BoneRenderer boneRenderer;
    private ViewportGridShader gridShader;
    private MotionTrailRenderer motionTrailRenderer;
    private TextureRegion checkerboardRegion;
    public Array<PlaybackViewportBounds> nameLabels = new Array<>();
    public BitmapFontCache fontCache;
    public ViewportClippingContext clippingStats;
    private ViewportGridHelper ghostingRenderer;
    public boolean hideSelection;
    public boolean isRenderingGhosting;
    public float overlayFadeAlpha;
    private float overlayFadeProgress;
    private Interpolation interpolation = Interpolation.pow2Out;
    public PieRenderer pieRenderer;
    public boolean isDraggingSlider;
    public boolean isEditingPathConstraint;
    private final Vector3 tempVec3A = new Vector3();
    private final Color outlineShadowColor = new Color();
    private final Vector2 tempDirA = new Vector2();
    private final Vector2 tempDirB = new Vector2();
    private final Vector2 tempCornerDir = new Vector2();
    private final Vector2 tempCornerStart = new Vector2();
    private FloatArray regionHullVertices = new FloatArray();
    public boolean isSecondaryViewport;
    private TextureRegion editorPointSmallRegion;
    private TextureRegion editorPointLargeRegion;

    public ViewportRenderer() {
        EditorGlobals.viewport = this;
        Gdx.gl.glLineWidth(1.3f);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        this.fontCache = EditorGlobals.defaultFont.newFontCache();
        this.lineRenderer = new LineRenderer(true);
        this.twoColorPolygonBatch = new TwoColorPolygonBatch(18100);
        this.twoColorPolygonBatch.setBlendFunction(-1, -1);
        this.twoColorPolygonBatch.setPremultipliedAlpha(true);
        this.arrowRenderer = new ArrowRenderer();
        this.shapeRenderer = new ShapeRenderer();
        this.clippingStats = new ViewportClippingContext();
        this.ghostingRenderer = new ViewportGridHelper();
        this.pieRenderer = new PieRenderer();
        this.camera = this.mainCamera = new OrthographicCamera();
        this.camera.zoom = 1.0f;
        this.toolHandleRenderer = new ToolHandleRenderer();
        this.vertexRenderer = new VertexAttachmentRenderer();
        this.meshUvRenderer = new MeshUvToolRenderer();
        this.pathRenderer = new PathAttachmentRenderer();
        this.boneRenderer = new BoneRenderer();
        if (Gdx.gl20 != null) {
            this.gridShader = new ViewportGridShader();
        }
        this.motionTrailRenderer = new MotionTrailRenderer();
        this.checkerboardRegion = new TextureRegion(new Texture("bg-checkers.png"));
        this.editorPointSmallRegion = EditorGlobals.skin.getRegion("editor/point-small");
        this.editorPointLargeRegion = EditorGlobals.skin.getRegion("editor/point-large");
    }

    public void renderBackground(OrthographicCamera cam, boolean clearScreen, float alpha, boolean drawOriginAxes) {
        float panLimit = EditorGlobals.advancedPrefs.getBoneScaleFactor() * 20000.0f;
        cam.position.x = MathUtils.clamp(cam.position.x, -panLimit, panLimit);
        cam.position.y = MathUtils.clamp(cam.position.y, -panLimit, panLimit);
        cam.update();
        this.lineRenderer.setProjectionMatrix(cam.combined);
        this.lineRenderer.getTransformMatrix().idt();
        this.twoColorPolygonBatch.setTransformMatrix(this.lineRenderer.getTransformMatrix());
        this.twoColorPolygonBatch.setProjectionMatrix(this.lineRenderer.getProjectionMatrix());
        this.twoColorPolygonBatch.setTransformMatrix(this.lineRenderer.getTransformMatrix());
        this.twoColorPolygonBatch.setProjectionMatrix(this.lineRenderer.getProjectionMatrix());
        float viewWidth = Gdx.graphics.getWidth();
        float viewHeight = Gdx.graphics.getHeight();
        float screenHeight = viewHeight;
        this.shapeRenderer.getTransformMatrix().idt();
        this.shapeRenderer.translate(0.375f, 0.375f, 0.0f);
        this.shapeRenderer.getProjectionMatrix().setToOrtho2D(0.0f, 0.0f, viewWidth, viewHeight);
        if (com.ownProject.rigflow.editor.live.StagePostProcessConfig.isOverrideBackgroundActive()) {
            Color override = com.ownProject.rigflow.editor.live.StagePostProcessConfig.active().clearColorForMode();
            if (clearScreen) {
                Gdx.gl.glClearColor(override.r, override.g, override.b, override.a);
                Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
            } else {
                this.shapeRenderer.setColor(override);
                this.shapeRenderer.begin(ShapeType.Filled);
                this.shapeRenderer.rect(0.0f, 0.0f, viewWidth, viewHeight);
                this.shapeRenderer.end();
            }
            return;
        }
        Color bgColor = EditorGlobals.advancedPrefs.bgColor;
        if (clearScreen) {
            Gdx.gl.glClearColor(bgColor.r, bgColor.g, bgColor.b, 1.0f);
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        }
        Color gradientColor = EditorGlobals.advancedPrefs.bgGradientColor;
        if (gradientColor.a > 0.0f) {
            Color bottomColor = EditorGlobals.altTempColor(bgColor).lerp(gradientColor, gradientColor.a);
            bottomColor.a = alpha;
            bgColor = EditorGlobals.tempColorWithAlphaAlt(bgColor, alpha);
            if (alpha < 1.0f) {
                Gdx.gl.glEnable(GL20.GL_BLEND);
            }
            this.shapeRenderer.begin(ShapeType.Filled);
            Color rectTopColor = bgColor;
            this.shapeRenderer.rect(0.0f, 0.0f, viewWidth, viewHeight, bottomColor, bottomColor, rectTopColor, rectTopColor);
            this.shapeRenderer.end();
            if (alpha < 1.0f) {
                Gdx.gl.glDisable(GL20.GL_BLEND);
            }
        } else if (!clearScreen) {
            bgColor.mul(alpha);
            if (alpha < 1.0f) {
                Gdx.gl.glEnable(GL20.GL_BLEND);
            }
            this.shapeRenderer.setColor(bgColor);
            this.shapeRenderer.begin(ShapeType.Filled);
            this.shapeRenderer.rect(0.0f, 0.0f, viewWidth, viewHeight);
            this.shapeRenderer.end();
            if (alpha < 1.0f) {
                Gdx.gl.glDisable(GL20.GL_BLEND);
            }
        }
        float gridPos;
        float tileX;
        if (EditorGlobals.advancedPrefs.bgType == BackgroundType.checkers) {
            float tileSize = 256.0f * (EditorGlobals.advancedPrefs.bgSize / 32.0f);
            float tilesX = EditorGlobals.ceilSnap(cam.viewportWidth * cam.zoom / tileSize);
            viewHeight = cam.position.x + cam.viewportWidth / 2.0f * cam.zoom;
            if (viewHeight % tileSize != 0.0f) {
                tilesX += 1.0f;
                float rawRight = viewHeight;
                viewHeight = rawRight - (rawRight % tileSize - tileSize);
            }
            float tilesY = EditorGlobals.ceilSnap(cam.viewportHeight * cam.zoom / tileSize) + 2.0f;
            gridPos = cam.position.y + cam.viewportHeight / 2.0f * cam.zoom;
            if (gridPos % tileSize != 0.0f) {
                tilesY += 1.0f;
                float rawTop = gridPos;
                gridPos = rawTop - (rawTop % tileSize - tileSize);
            }
            Color checkerColor = EditorGlobals.tempColor(EditorGlobals.advancedPrefs.bgTypeColor);
            checkerColor.a *= alpha;
            this.lineRenderer.setColor(checkerColor);
            this.lineRenderer.begin();
            int col = 0;
            while (col <= tilesX) {
                int row = 0;
                while (row <= tilesY) {
                    tileX = viewHeight - tileSize - col * tileSize;
                    float tileY = gridPos - tileSize - row * tileSize;
                    this.lineRenderer.draw(this.checkerboardRegion, tileX, tileY, tileSize, tileSize);
                    ++row;
                }
                ++col;
            }
            this.lineRenderer.end();
        }
        int shaderGridType = ViewportGridShader.GRID_NONE;
        if (EditorGlobals.advancedPrefs.bgTypeColor.a > 0.0f) {
            if (EditorGlobals.advancedPrefs.bgType == BackgroundType.lines) {
                shaderGridType = ViewportGridShader.GRID_LINES;
            } else if (EditorGlobals.advancedPrefs.bgType == BackgroundType.squares) {
                shaderGridType = ViewportGridShader.GRID_SQUARES;
            } else if (EditorGlobals.advancedPrefs.bgType == BackgroundType.dots) {
                shaderGridType = ViewportGridShader.GRID_DOTS;
            }
        }
        if ((drawOriginAxes || shaderGridType != ViewportGridShader.GRID_NONE)
                && this.gridShader != null && this.gridShader.isAvailable()) {
            cam.project(this.tempVec3A.set(0.0f, 0.0f, 0.0f));
            float originX = this.tempVec3A.x;
            float originY = this.tempVec3A.y;
            float gridStep = EditorGlobals.advancedPrefs.bgSize;
            gridStep = Math.max(8.0f, cam.project(this.tempVec3A.set(gridStep, 0.0f, 0.0f)).x - originX);
            this.gridShader.render(this.lineRenderer, viewWidth, screenHeight, originX, originY,
                    shaderGridType, gridStep, EditorGlobals.advancedPrefs.bgTypeColor, drawOriginAxes, alpha);
            return;
        }
        if (drawOriginAxes) {
            if (alpha < 1.0f) {
                Gdx.gl.glEnable(GL20.GL_BLEND);
            }
            this.shapeRenderer.setColor(EditorGlobals.tempColorWithAlpha(ORIGIN_AXIS_COLOR, alpha));
            this.shapeRenderer.begin(ShapeType.Line);
            cam.project(this.tempVec3A.set(0.0f, 0.0f, 0.0f));
            this.tempVec3A.x = EditorGlobals.floorSnap(this.tempVec3A.x);
            this.tempVec3A.y = EditorGlobals.floorSnap(this.tempVec3A.y);
            this.shapeRenderer.line(-99999.0f, this.tempVec3A.y, 99999.0f, this.tempVec3A.y);
            this.shapeRenderer.line(this.tempVec3A.x, -99999.0f, this.tempVec3A.x, 99999.0f);
            this.shapeRenderer.end();
            if (alpha < 1.0f) {
                Gdx.gl.glDisable(GL20.GL_BLEND);
            }
        }
        if (EditorGlobals.advancedPrefs.bgTypeColor.a > 0.0f && EditorGlobals.advancedPrefs.bgType != BackgroundType.solid && EditorGlobals.advancedPrefs.bgType != BackgroundType.checkers) {
            Color gridColor = EditorGlobals.tempColor(EditorGlobals.advancedPrefs.bgTypeColor);
            gridColor.a *= alpha;
            cam.project(this.tempVec3A.set(0.0f, 0.0f, 0.0f));
            float originX = this.tempVec3A.x;
            viewHeight = this.tempVec3A.y;
            float gridStep = EditorGlobals.advancedPrefs.bgSize;
            gridStep = cam.project(this.tempVec3A.set(gridStep, 0.0f, 0.0f)).x - originX;
            if (gridStep < 8.0f) {
                gridStep = 8.0f;
            }
            if (gridColor.a < 1.0f) {
                Gdx.gl.glEnable(GL20.GL_BLEND);
            }
            if (EditorGlobals.advancedPrefs.bgType == BackgroundType.lines) {
                this.shapeRenderer.setColor(gridColor);
                this.shapeRenderer.begin(ShapeType.Line);
                for (gridPos = originX + gridStep; gridPos <= viewWidth; gridPos += gridStep) {
                    float lineXPos = EditorGlobals.floorSnap(gridPos);
                    this.shapeRenderer.line(lineXPos, -9999.0f, lineXPos, 9999.0f);
                }
                for (gridPos = originX - gridStep; gridPos >= 0.0f; gridPos -= gridStep) {
                    float lineXNeg = EditorGlobals.floorSnap(gridPos);
                    this.shapeRenderer.line(lineXNeg, -9999.0f, lineXNeg, 9999.0f);
                }
                for (gridPos = viewHeight + gridStep; gridPos <= screenHeight; gridPos += gridStep) {
                    float lineYPos = EditorGlobals.floorSnap(gridPos);
                    this.shapeRenderer.line(-9999.0f, lineYPos, 9999.0f, lineYPos);
                }
                for (gridPos = viewHeight - gridStep; gridPos >= 0.0f; gridPos -= gridStep) {
                    float lineYNeg = EditorGlobals.floorSnap(gridPos);
                    this.shapeRenderer.line(-9999.0f, lineYNeg, 9999.0f, lineYNeg);
                }
                this.shapeRenderer.end();
            } else if (EditorGlobals.advancedPrefs.bgType == BackgroundType.squares) {
                if (gridStep < 8.0f) {
                    gridStep = 8.0f;
                }
                this.shapeRenderer.setColor(gridColor);
                this.shapeRenderer.begin(ShapeType.Filled);
                gridPos = 3.0f;
                float squareOffset = -1.0f;
                float squareX;
                for (squareX = originX + gridStep; squareX <= viewWidth; squareX += gridStep) {
                    float snappedXPos = EditorGlobals.floorSnap(squareX + squareOffset);
                    for (tileX = viewHeight + gridStep; tileX <= screenHeight; tileX += gridStep) {
                        float squareSizeA = gridPos;
                        this.shapeRenderer.rect(snappedXPos, EditorGlobals.floorSnap(tileX + squareOffset), squareSizeA, squareSizeA);
                    }
                    for (tileX = viewHeight; tileX >= 0.0f; tileX -= gridStep) {
                        float squareSizeB = gridPos;
                        this.shapeRenderer.rect(snappedXPos, EditorGlobals.floorSnap(tileX + squareOffset), squareSizeB, squareSizeB);
                    }
                }
                for (squareX = originX; squareX >= 0.0f; squareX -= gridStep) {
                    float snappedXNeg = EditorGlobals.floorSnap(squareX + squareOffset);
                    for (tileX = viewHeight + gridStep; tileX <= screenHeight; tileX += gridStep) {
                        float squareSizeC = gridPos;
                        this.shapeRenderer.rect(snappedXNeg, EditorGlobals.floorSnap(tileX + squareOffset), squareSizeC, squareSizeC);
                    }
                    for (tileX = viewHeight; tileX >= 0.0f; tileX -= gridStep) {
                        float squareSizeD = gridPos;
                        this.shapeRenderer.rect(snappedXNeg, EditorGlobals.floorSnap(tileX + squareOffset), squareSizeD, squareSizeD);
                    }
                }
                this.shapeRenderer.end();
            } else if (EditorGlobals.advancedPrefs.bgType == BackgroundType.dots) {
                this.shapeRenderer.setColor(gridColor);
                this.shapeRenderer.translate(0.125f, 0.125f, 0.0f);
                this.shapeRenderer.begin(ShapeType.Point);
                for (gridPos = originX + gridStep; gridPos <= viewWidth; gridPos += gridStep) {
                    float snappedDotXPos = EditorGlobals.floorSnap(gridPos);
                    float dotYPos;
                    for (dotYPos = viewHeight + gridStep; dotYPos <= screenHeight; dotYPos += gridStep) {
                        this.shapeRenderer.point(snappedDotXPos, EditorGlobals.floorSnap(dotYPos), 0.0f);
                    }
                    for (dotYPos = viewHeight; dotYPos >= 0.0f; dotYPos -= gridStep) {
                        this.shapeRenderer.point(snappedDotXPos, EditorGlobals.floorSnap(dotYPos), 0.0f);
                    }
                }
                for (gridPos = originX; gridPos >= 0.0f; gridPos -= gridStep) {
                    float snappedDotXNeg = EditorGlobals.floorSnap(gridPos);
                    float dotYNeg;
                    for (dotYNeg = viewHeight + gridStep; dotYNeg <= screenHeight; dotYNeg += gridStep) {
                        this.shapeRenderer.point(snappedDotXNeg, EditorGlobals.floorSnap(dotYNeg), 0.0f);
                    }
                    for (dotYNeg = viewHeight; dotYNeg >= 0.0f; dotYNeg -= gridStep) {
                        this.shapeRenderer.point(snappedDotXNeg, EditorGlobals.floorSnap(dotYNeg), 0.0f);
                    }
                }
                this.shapeRenderer.end();
                this.shapeRenderer.translate(0.875f, 0.875f, 0.0f);
            }
            if (gridColor.a < 1.0f) {
                Gdx.gl.glDisable(GL20.GL_BLEND);
            }
        }
    }

    public void render(OrthographicCamera cam, boolean secondaryViewport) {
        this.camera = cam;
        this.isSecondaryViewport = secondaryViewport;
        this.toolHandleRenderer.camera = cam;
        this.vertexRenderer.orthographicCamera = cam;
        this.meshUvRenderer.orthographicCamera = cam;
        this.boneRenderer.camera = cam;
        if (EditorGlobals.ui.welcomeScreen.showing && !EditorGlobals.ui.welcomeScreen.hasBeenShown) {
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
            return;
        }
        this.renderBackground(cam, true, 1.0f, true);
        if (!secondaryViewport) {
            int fadeDirection = 1;
            if (EditorGlobals.editor.selectionMgr.selectionBox instanceof BoneTipTool || EditorGlobals.editor.selectionMgr.selectionBox instanceof BoneCreateTool || EditorGlobals.editor.selectionMgr.selectionBox instanceof PoseSelectionBox) {
                fadeDirection = 1;
            } else if (EditorGlobals.ui.topBar.viewportZoomPanel.isPanning) {
                fadeDirection = -1;
            } else if (this.isDraggingSlider) {
                fadeDirection = -1;
            } else if (EditorGlobals.actions.selectionBox != EditorGlobals.actions.poseSelectionBox && EditorGlobals.editor.selectionMgr.selectionBox.isDragging && (!(EditorGlobals.actions.selectionBox instanceof TransformSelectionBox) || !((TransformSelectionBox)EditorGlobals.actions.selectionBox).isDraggingOrigin) && (EditorGlobals.actions.selectionBox != EditorGlobals.actions.createTool || EditorGlobals.actions.createTool.pendingAttachments.isEmpty())) {
                fadeDirection = -1;
            }
            this.overlayFadeProgress = MathUtils.clamp(this.overlayFadeProgress + 2.5f * EditorGlobals.editor.frameDelta * fadeDirection, 0.0f, 1.0f);
            if (this.overlayFadeProgress == 1.0f) {
                this.interpolation = Interpolation.smooth2;
            } else if (fadeDirection == 1) {
                this.interpolation = Interpolation.pow3Out;
            }
            this.overlayFadeAlpha = this.interpolation.apply(this.overlayFadeProgress);
            if (this.overlayFadeAlpha < 1.0f) {
                Gdx.graphics.requestRendering();
            }
        }
        this.shapeRenderer.setTransformMatrix(this.lineRenderer.getTransformMatrix());
        this.shapeRenderer.translate(0.375f * cam.zoom, 0.375f * cam.zoom, 0.0f);
        this.shapeRenderer.setProjectionMatrix(cam.combined);
        boolean isMeshEditMode = !secondaryViewport && EditorGlobals.editor.selectionMgr instanceof MeshEditMode;
        boolean isEditingUvs = isMeshEditMode && MeshEditMode.meshEditDialog.isNotEditingDeformed();
        ViewportToolRenderer viewportToolRenderer = EditorGlobals.editor.selectionMgr.getVertexRenderer();
        SelectionBox weightsTool = EditorGlobals.editor.selectionMgr.selectionBox instanceof WeightsSelectionTool ? (WeightsSelectionTool)EditorGlobals.editor.selectionMgr.selectionBox : null;
        if (weightsTool == null && EditorGlobals.editor.selectionMgr instanceof EditorActionManager) {
            weightsTool = ((EditorActionManager)EditorGlobals.editor.selectionMgr).currentTool;
            weightsTool = weightsTool instanceof WeightsSelectionTool ? weightsTool : null;
        }
        boolean showWeightOverlay = !secondaryViewport && weightsTool != null && EditorGlobals.ui.weightsPanel.isOverlayEnabled();
        boolean isCreatingBones = EditorGlobals.actions.selectionBox == EditorGlobals.actions.createTool || EditorGlobals.actions.selectionBox == EditorGlobals.actions.poseSelectionBox && EditorGlobals.actions.currentTool == EditorGlobals.actions.createTool;
        AttachmentModel attachment = EditorGlobals.tree.getOverAttachment();
        if (EditorGlobals.editor.isPlayingAnimation()) {
            attachment = null;
        } else if (attachment != null) {
            AttachmentModel.hoveredAttachment = attachment;
            attachment.updateAttachment();
            AttachmentModel.hoveredAttachment = null;
        }
        int skeletonCount = EditorGlobals.editor.project.skeletons.size;
        Object[] skeletonItems = EditorGlobals.editor.project.skeletons.items;
        if (!isEditingUvs) {
            boolean postCaptured = !secondaryViewport
                    && StagePostProcessPass.isActive()
                    && StagePostProcessPass.beginCapture(Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
            if (EditorGlobals.advancedPrefs.backfaceCulling) {
                Gdx.gl.glCullFace(GL20.GL_FRONT);
                Gdx.gl.glEnable(GL20.GL_CULL_FACE);
            }
            this.clippingStats.resetStats();
            for (int i = 0; i < skeletonCount; ++i) {
                SkeletonModel skeleton = (SkeletonModel)skeletonItems[i];
                if (!skeleton.visible) continue;
                try (RenderPassContext.Scope ignored = RenderPassContext.suppressEditorDeform()) {
                    this.isRenderingGhosting = true;
                    this.ghostingRenderer.drawGhosting(skeleton, false);
                }
                finally {
                    this.isRenderingGhosting = false;
                }
                Color color = skeleton.runtimeSkeleton.color;
                color.set(this.isSkeletonDimmed(skeleton) ? DIMMED_SKELETON_COLOR : Color.WHITE);
                color.a *= Interpolation.pow2In.apply(Math.min(1.0f, EditorGlobals.editor.project.fadeInAlpha * 6.0f));
                this.clippingStats.drawSkeleton(skeleton.runtimeSkeleton, (Attachment)null, false);
                try (RenderPassContext.Scope ignored = RenderPassContext.suppressEditorDeform()) {
                    this.isRenderingGhosting = true;
                    this.ghostingRenderer.drawGhosting(skeleton, true);
                }
                finally {
                    this.isRenderingGhosting = false;
                }
            }
            this.clippingStats.collectStats = false;
            if (EditorGlobals.advancedPrefs.backfaceCulling) {
                Gdx.gl.glDisable(GL20.GL_CULL_FACE);
            }
            if (postCaptured) {
                StagePostProcessPass.endAndComposite(Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
            }
            if (showWeightOverlay) {
                VertexAttachmentModel weightsAttachment = EditorGlobals.ui.weightsPanel.getAttachment(true);
                if (weightsAttachment instanceof MeshAttachmentModel && weightsAttachment.weighted) {
                    viewportToolRenderer.drawWeightsOverlay((MeshAttachmentModel)weightsAttachment);
                }
            }
            if (!secondaryViewport) {
                this.drawVertexAttachments(EditorGlobals.editor.project.skeletons, true, attachment, isCreatingBones, false, false);
            }
            if (!(secondaryViewport || this.hideSelection && EditorGlobals.editor.hasSelection())) {
                this.boneRenderer.drawBones(EditorGlobals.editor.project.skeletons, EditorGlobals.prefs.showBones || EditorGlobals.editor.selectionMgr instanceof BoneSelectMode, false);
                if (this.motionTrailRenderer != null) {
                    this.motionTrailRenderer.render(this.lineRenderer, cam);
                }
                if (EditorGlobals.prefs.showBones) {
                    Object hoveredModel = ConstraintTypeFilterButton.hoveredModel;
                    if (hoveredModel == null) {
                        ItemTreeNode overNode = (ItemTreeNode)EditorGlobals.selectionHistory.getOverNode();
                        if (overNode != null) {
                            hoveredModel = overNode.getValue();
                        }
                    }
                    if (hoveredModel instanceof IkConstraintModel) {
                        IkConstraintModel ikConstraintModel = (IkConstraintModel)hoveredModel;
                        if (ikConstraintModel.active) {
                            if (ikConstraintModel.bones.size > 1) {
                                this.arrowRenderer.drawConstraintArrows(ikConstraintModel.bones, (TransformableModel)null);
                            }
                            this.arrowRenderer.drawBoneArrow(ikConstraintModel.bones.peek(), ikConstraintModel.targetBone);
                        }
                    } else if (hoveredModel instanceof TransformConstraintModel) {
                        TransformConstraintModel transformConstraintModel = (TransformConstraintModel)hoveredModel;
                        if (transformConstraintModel.active) {
                            this.arrowRenderer.drawConstraintArrows(transformConstraintModel.bones, transformConstraintModel.targetBone);
                        }
                    } else if (hoveredModel instanceof PathConstraintModel) {
                        PathConstraintModel pathConstraintModel = (PathConstraintModel)hoveredModel;
                        if (pathConstraintModel.active) {
                            this.arrowRenderer.drawPathConstraintArrows(pathConstraintModel.bones, pathConstraintModel.targetSlot);
                        }
                    } else if (EditorGlobals.editor.selectionMgr.selectionBox == EditorGlobals.actions.createTool) {
                        this.arrowRenderer.drawBoneParentArrows();
                    }
                }
            }
            if (!secondaryViewport) {
                this.drawPointAttachments(attachment, isCreatingBones, false);
            }
            if (!secondaryViewport) {
                this.drawVertexAttachments(EditorGlobals.editor.project.skeletons, false, attachment, isCreatingBones, false, false);
            }
        }
        boolean isColorDialogOpen = EditorGlobals.ui.getTopDialog() instanceof ColorChooserDialog;
        if (!secondaryViewport && !isColorDialogOpen) {
            if (!(EditorGlobals.editor.selectionMgr instanceof MeshEditMode) || !MeshEditMode.meshEditDialog.isNotEditingDeformed()) {
                for (int j = 0; j < skeletonCount; ++j) {
                    SkeletonModel skeletonModel = (SkeletonModel)skeletonItems[j];
                    if (!skeletonModel.visible) continue;
                    Object[] attachmentItems = skeletonModel.attachments.items;
                    int attachmentCount = skeletonModel.attachments.size;
                    for (int k = 0; k < attachmentCount; ++k) {
                        AttachmentModel attachmentModel = (AttachmentModel)attachmentItems[k];
                        if (!attachmentModel.skinBoundFlag || !(attachmentModel instanceof MeshAttachmentModel) || !attachmentModel.isCurrentAttachment()) continue;
                        MeshAttachmentModel meshAttachmentModel = (MeshAttachmentModel)attachmentModel;
                        if (!meshAttachmentModel.showHull || EditorGlobals.editor.selectionMgr.selectionBox.hoveredTarget == meshAttachmentModel || EditorGlobals.editor.isSelected(meshAttachmentModel)) continue;
                        viewportToolRenderer.setAttachment(meshAttachmentModel);
                        viewportToolRenderer.draw(true);
                    }
                }
            }
            Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
            int selectedCount = EditorGlobals.editor.selectionMgr.selected.size;
            for (int j = 0; j < selectedCount; ++j) {
                Object selectedItem = selectedItems[j];
                if (!(selectedItem instanceof MeshAttachmentModel)) break;
                MeshAttachmentModel mesh = (MeshAttachmentModel)selectedItem;
                if (attachment != mesh && attachment != null && attachment.slot == mesh.slot) continue;
                viewportToolRenderer.setAttachment(mesh);
                viewportToolRenderer.draw(false);
            }
            if (isCreatingBones) {
                for (AttachmentModel pendingAttachment : EditorGlobals.actions.createTool.pendingAttachments) {
                    if (!(pendingAttachment instanceof MeshAttachmentModel)) continue;
                    viewportToolRenderer.setAttachment((MeshAttachmentModel)pendingAttachment);
                    viewportToolRenderer.draw(false);
                }
            }
        }
        if (!(isMeshEditMode || secondaryViewport || isColorDialogOpen || !(this.overlayFadeAlpha > 0.0f) || this.hideSelection && EditorGlobals.editor.hasSelection())) {
            this.drawSelectionOutlines(isCreatingBones, attachment);
        }
        boolean isPoseTool = EditorGlobals.editor.selectionMgr.selectionBox instanceof PoseSelectionBox;
        boolean hasActiveSelection = EditorGlobals.editor.hasSelection() || EditorGlobals.editor.selectionMgr.selectionBox instanceof BonePoseTool;
        if (isColorDialogOpen) {
            hasActiveSelection = false;
        }
        if ((!EditorGlobals.editor.isPlayingAnimation() && !EditorGlobals.editor.isScrubbing && hasActiveSelection || isPoseTool || EditorGlobals.editor.selectionMgr.selectionBox instanceof WeightsSelectionTool) && !secondaryViewport && !this.hideSelection) {
            if (isPoseTool) {
                if (EditorGlobals.editor.selectionMgr == EditorGlobals.actions) {
                    if (EditorGlobals.actions.currentTool.activeTarget != null) {
                        EditorGlobals.actions.currentTool.render();
                    }
                } else if (EditorGlobals.editor.selectionMgr instanceof MeshEditMode) {
                    MeshEditMode meshEditMode = (MeshEditMode)EditorGlobals.editor.selectionMgr;
                    if (meshEditMode.savedSelectionBox != null && meshEditMode.savedSelectionBox.activeTarget != null) {
                        meshEditMode.savedSelectionBox.render();
                    }
                }
            }
            EditorGlobals.editor.selectionMgr.selectionBox.render();
        }
        cam.update();
        this.lineRenderer.setProjectionMatrix(cam.combined);
        this.shapeRenderer.setProjectionMatrix(cam.combined);
        this.lineRenderer.getTransformMatrix().idt();
        this.shapeRenderer.setTransformMatrix(this.lineRenderer.getTransformMatrix());
        if (!secondaryViewport && !isEditingUvs && WarpCanvasOverlay.activeDeformer() != null) {
            WarpCanvasOverlay.render(this.shapeRenderer, 6.0f * cam.zoom);
        }
        if (EditorGlobals.editor.selectionMgr.selectionBox instanceof WeightsSelectionTool || EditorGlobals.ui.weightsPanel.sizeSlider.slider.isDragging() || EditorGlobals.ui.weightsPanel.featherSlider.slider.isDragging()) {
            EditorGlobals.actions.weightsTool.renderBrush();
        }
        if (EditorGlobals.ui.softSelectionPanel.meshsizeSlider.slider.isDragging() || EditorGlobals.ui.softSelectionPanel.meshfeatherSlider.slider.isDragging()) {
            EditorGlobals.ui.softSelectionPanel.drawSoftSelectionRadius();
        }
        if (!(isEditingUvs || secondaryViewport || EditorGlobals.editor.isPlayingAnimation() || EditorGlobals.editor.isScrubbing)) {
            this.collectNameLabels(this.nameLabels, EditorGlobals.editor.project.skeletons, false);
            this.drawNameLabels(this.nameLabels, EditorGlobals.stage.getBatch());
        }
        this.isSecondaryViewport = false;
    }

    public void collectNameLabels(Array<PlaybackViewportBounds> outLabels, Array<SkeletonModel> skeletons, boolean updateAttachments) {
        int skeletonCount = skeletons.size;
        Object[] skeletonItems = skeletons.items;
        if (EditorGlobals.prefs.showBones) {
            for (int i = 0; i < skeletonCount; ++i) {
                SkeletonModel skeletonModel = (SkeletonModel)skeletonItems[i];
                if (!skeletonModel.visible) continue;
                for (BoneModel bone : skeletonModel.bones) {
                    if (!bone.showName) continue;
                    this.addBoneNameLabel(outLabels, bone);
                }
            }
            if (EditorGlobals.prefs.boneNames) {
                for (int i = 0; i < skeletonCount; ++i) {
                    SkeletonModel skeletonModel = (SkeletonModel)skeletonItems[i];
                    if (!skeletonModel.visible) continue;
                    for (BoneModel bone : skeletonModel.bones) {
                        if (bone.showName) continue;
                        this.addBoneNameLabel(outLabels, bone);
                    }
                }
            }
        }
        if (EditorGlobals.prefs.showRegions || EditorGlobals.prefs.showOthers) {
            boolean showRegionNames = EditorGlobals.prefs.regionNames && EditorGlobals.prefs.showRegions;
            boolean showOtherNames = EditorGlobals.prefs.othersNames && EditorGlobals.prefs.showOthers;
            for (int skelIndex = 0; skelIndex < skeletonCount; ++skelIndex) {
                SkeletonModel skeletonWithNamed = (SkeletonModel)skeletonItems[skelIndex];
                if (!skeletonWithNamed.visible) continue;
                SkinModel activeSkin = skeletonWithNamed.skin;
                Object[] attachmentItems = skeletonWithNamed.attachments.items;
                int attachmentCount = skeletonWithNamed.attachments.size;
                for (int attIndex = 0; attIndex < attachmentCount; ++attIndex) {
                    AttachmentModel attachment = (AttachmentModel)attachmentItems[attIndex];
                    if (!attachment.deformEnabled) continue;
                    this.addAttachmentNameLabel(outLabels, attachment, activeSkin, updateAttachments, true, true);
                }
            }
            if (showRegionNames || showOtherNames) {
                for (int skelIndex = 0; skelIndex < skeletonCount; ++skelIndex) {
                    SkeletonModel skeletonWithDefault = (SkeletonModel)skeletonItems[skelIndex];
                    if (!skeletonWithDefault.visible) continue;
                    SkinModel activeSkin = skeletonWithDefault.skin;
                    Object[] attachmentItems = skeletonWithDefault.attachments.items;
                    int attachmentCount = skeletonWithDefault.attachments.size;
                    for (int attIndex = 0; attIndex < attachmentCount; ++attIndex) {
                        AttachmentModel attachment = (AttachmentModel)attachmentItems[attIndex];
                        if (attachment.deformEnabled) continue;
                        this.addAttachmentNameLabel(outLabels, attachment, activeSkin, updateAttachments, showRegionNames, showOtherNames);
                    }
                }
            }
        }
    }

    public void drawNameLabels(Array<PlaybackViewportBounds> labels, Batch batch) {
        if (labels.notEmpty()) {
            int labelCount = labels.size;
            for (int j = 0; j < labelCount; ++j) {
                labels.get(j).drawn = false;
            }
            batch.begin();
            this.drawNameLabelPass(labels, batch, true);
            this.drawNameLabelPass(labels, batch, false);
            batch.end();
        }
    }

    public void drawVertexAttachments(Array<SkeletonModel> skeletons, boolean skipSelected, AttachmentModel previewAttachment, boolean isCreating, boolean forceShowOthers, boolean ignoreSkeletonVisibility) {
        VertexAttachmentModel editedAttachment = null;
        if (EditorGlobals.editor.selectionMgr instanceof PathEditMode) {
            editedAttachment = ((PathEditMode)EditorGlobals.editor.selectionMgr).pathAttachmentModel;
        } else if (EditorGlobals.editor.selectionMgr instanceof PolygonEditMode) {
            editedAttachment = ((PolygonEditMode)EditorGlobals.editor.selectionMgr).editedAttachment;
        }
        int skeletonCount = skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(j);
            if (!ignoreSkeletonVisibility && !skeletonModel.visible) continue;
            SkinModel activeSkin = skeletonModel.skin;
            Object[] attachmentItems = skeletonModel.attachments.items;
            int attachmentCount = skeletonModel.attachments.size;
            for (int k = 0; k < attachmentCount; ++k) {
                AttachmentModel attachmentModel = (AttachmentModel)attachmentItems[k];
                if (!attachmentModel.skinBoundFlag) continue;
                VertexAttachmentRenderer renderer;
                if (attachmentModel instanceof BoundingBoxAttachmentModel || attachmentModel instanceof ClippingAttachmentModel) {
                    renderer = this.vertexRenderer;
                } else {
                    if (!(attachmentModel instanceof PathAttachmentModel)) continue;
                    renderer = this.pathRenderer;
                }
                boolean isSelected = EditorGlobals.editor.isSelected(attachmentModel);
                if (isSelected == skipSelected || !attachmentModel.slot.visible || previewAttachment != attachmentModel && (editedAttachment != attachmentModel && !attachmentModel.isCurrentAttachment() || previewAttachment != null && previewAttachment.slot == attachmentModel.slot || !forceShowOthers && !EditorGlobals.prefs.showOthers && !isSelected) || attachmentModel.hasSkinPlaceholder() && (activeSkin == null || attachmentModel.skin != activeSkin || !attachmentModel.skinPlaceholder.isCurrentAttachment())) continue;
                renderer.setAttachment((VertexAttachmentModel)attachmentModel);
                renderer.forceSelected = isCreating && EditorGlobals.actions.createTool.pendingAttachments.contains(attachmentModel, true);
                renderer.draw(false);
            }
        }
    }

    private void drawPointAttachments(AttachmentModel previewAttachment, boolean isCreating, boolean forceShowOthers) {
        VertexAttachmentModel editedAttachment = null;
        if (EditorGlobals.editor.selectionMgr instanceof PathEditMode) {
            editedAttachment = ((PathEditMode)EditorGlobals.editor.selectionMgr).pathAttachmentModel;
        } else if (EditorGlobals.editor.selectionMgr instanceof PolygonEditMode) {
            editedAttachment = ((PolygonEditMode)EditorGlobals.editor.selectionMgr).editedAttachment;
        }
        this.lineRenderer.begin();
        int skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (int j = 0; j < skeletonCount; ++j) {
            SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(j);
            if (!skeletonModel.visible) continue;
            SkinModel activeSkin = skeletonModel.skin;
            Object[] attachmentItems = skeletonModel.attachments.items;
            int attachmentCount = skeletonModel.attachments.size;
            for (int k = 0; k < attachmentCount; ++k) {
                AttachmentModel attachmentModel = (AttachmentModel)attachmentItems[k];
                if (!attachmentModel.skinBoundFlag || !(attachmentModel instanceof PointAttachmentModel) || !attachmentModel.slot.visible || previewAttachment != attachmentModel && (editedAttachment != attachmentModel && !attachmentModel.isCurrentAttachment() || previewAttachment != null && previewAttachment.slot == attachmentModel.slot || !forceShowOthers && !EditorGlobals.prefs.showOthers && !EditorGlobals.editor.isSelected(attachmentModel)) || attachmentModel.hasSkinPlaceholder() && (activeSkin == null || attachmentModel.skin != activeSkin || !attachmentModel.skinPlaceholder.isCurrentAttachment())) continue;
                boolean isPendingCreate = isCreating && EditorGlobals.actions.createTool.pendingAttachments.contains(attachmentModel, true);
                this.drawPointAttachment((PointAttachmentModel)attachmentModel, isPendingCreate);
            }
        }
        this.lineRenderer.end();
    }

    private void drawPointAttachment(PointAttachmentModel pointAttachmentModel, boolean isPendingCreate) {
        float zoomScale = this.camera.zoom * EditorGlobals.editor.uiScale;
        Color pointColor = EditorGlobals.tempColorMain;
        if (EditorGlobals.editor.isSelected(pointAttachmentModel) || isPendingCreate) {
            pointColor.set(BoneRenderer.SELECTED_COLOR);
        } else if (pointAttachmentModel == EditorGlobals.editor.selectionMgr.selectionBox.hoveredTarget || EditorGlobals.tree.getOverItem() == pointAttachmentModel) {
            pointColor.set(BoneRenderer.HOVERED_COLOR);
        } else {
            pointColor.set(pointAttachmentModel.color);
        }
        this.lineRenderer.setColor(pointColor.premultiplyAlpha());
        TextureRegion smallRegion = this.editorPointSmallRegion;
        TextureRegion smallRegionHeight = this.editorPointSmallRegion;
        float smallMaxDim = Math.max(smallRegion.getRegionWidth(), smallRegionHeight.getRegionHeight());
        TextureRegion largeRegion = this.editorPointLargeRegion;
        TextureRegion largeRegionHeight = this.editorPointLargeRegion;
        float largeMaxDim = Math.max(largeRegion.getRegionWidth(), largeRegionHeight.getRegionHeight());
        float drawWidth = 7.0f * EditorGlobals.advancedPrefs.getBoneScaleFactor();
        float screenSize = drawWidth / zoomScale;
        TextureRegion iconRegion = screenSize <= smallMaxDim ? this.editorPointSmallRegion : this.editorPointLargeRegion;
        if (screenSize >= largeMaxDim) {
            drawWidth = largeMaxDim * zoomScale;
        }
        TextureRegion iconForHeight = iconRegion;
        TextureRegion iconForWidth = iconRegion;
        zoomScale = drawWidth * iconForHeight.getRegionHeight() / iconForWidth.getRegionWidth();
        Vector2 worldPos = pointAttachmentModel.getWorldPosition(EditorGlobals.tempVec2A);
        screenSize = worldPos.x - drawWidth / 2.0f;
        float drawY = worldPos.y - zoomScale + zoomScale / 2.0f;
        this.lineRenderer.draw(iconRegion, screenSize, worldPos.y - zoomScale + zoomScale / 2.0f, drawWidth / 2.0f, zoomScale / 2.0f, drawWidth, zoomScale, 1.0f, 1.0f, pointAttachmentModel.getWorldRotation());
    }

    private void addBoneNameLabel(Array<PlaybackViewportBounds> outLabels, BoneModel bone) {
        if (!bone.active) {
            return;
        }
        if (!bone.visible) {
            return;
        }
        GlyphLayout layout = EditorGlobals.glyphLayout;
        EditorGlobals.glyphLayout.setText(EditorGlobals.defaultFont, bone.name);
        Vector2 midPoint = Editor.localToWorld(bone, EditorGlobals.tempVec2(bone.length / 2.0f, 0.0f));
        float zoomFactor = this.camera.zoom;
        if (zoomFactor < 0.34f) {
            zoomFactor = Interpolation.linear.apply(0.2675f, 0.34f, (zoomFactor - 0.02f) / 0.32f);
        } else if (zoomFactor < 1.0f) {
            zoomFactor = Interpolation.pow2In.apply(0.34f, 1.0f, (zoomFactor - 0.34f) / 0.65999997f);
        }
        BitmapFont font = EditorGlobals.defaultFont;
        midPoint.y -= font.getData().xHeight / 3.0f / zoomFactor;
        this.addNameLabelBounds(outLabels, bone, bone.name, midPoint.x - layout.width / 2.0f * this.camera.zoom, midPoint.y, layout.width, layout.height, !this.isBoneDimmed(bone));
    }

    private void addAttachmentNameLabel(Array<PlaybackViewportBounds> outLabels, AttachmentModel attachment, SkinModel skinModel, boolean updateAttachment, boolean showRegionNames, boolean showOtherNames) {
        if (!attachment.slot.visible) {
            return;
        }
        if (attachment.hasSkinPlaceholder()) {
            return;
        }
        if (!attachment.isCurrentAttachment()) {
            return;
        }
        String labelText = attachment.name;
        if (attachment.isSkinPlaceholder()) {
            AttachmentModel skinAttachment = ((SkinPlaceholderModel)attachment).getSkinAttachment();
            if (skinAttachment == null || skinModel == null || skinAttachment.skin != skinModel) {
                return;
            }
            attachment = skinAttachment;
        }
        if (!attachment.skinBoundFlag) {
            return;
        }
        if (updateAttachment) {
            attachment.updateAttachment();
        }
        if (showRegionNames && attachment instanceof RegionAttachmentModel) {
            ((RegionAttachmentModel)attachment).getWorldPosition(EditorGlobals.tempVec2A);
        } else if (showRegionNames && attachment instanceof MeshAttachmentModel) {
            ((MeshAttachmentModel)attachment).getCenter(EditorGlobals.tempVec2A);
        } else {
            if (!showOtherNames) return;
            if (attachment instanceof BoundingBoxAttachmentModel) {
                ((BoundingBoxAttachmentModel)attachment).getCenter(EditorGlobals.tempVec2A);
            } else if (attachment instanceof ClippingAttachmentModel) {
                ((ClippingAttachmentModel)attachment).getCenter(EditorGlobals.tempVec2A);
            } else if (attachment instanceof PathAttachmentModel) {
                ((PathAttachmentModel)attachment).getCenter(EditorGlobals.tempVec2A);
            } else {
                if (!(attachment instanceof PointAttachmentModel)) return;
                ((PointAttachmentModel)attachment).getWorldPosition(EditorGlobals.tempVec2A);
            }
        }
        GlyphLayout layout = EditorGlobals.glyphLayout;
        layout.setText(EditorGlobals.defaultFont, labelText);
        float zoom = this.camera.zoom;
        float yOffset = 0.0f;
        if (!(attachment instanceof PathAttachmentModel) && EditorGlobals.actions.selectionBox.activeTarget == attachment) {
            yOffset = -(layout.height / 2.0f + 25.0f);
        }
        BitmapFont font = EditorGlobals.defaultFont;
        this.addNameLabelBounds(outLabels, attachment, labelText, EditorGlobals.tempVec2A.x - layout.width / 2.0f * zoom, EditorGlobals.tempVec2A.y - font.getData().capHeight + (layout.height / 2.0f + yOffset) * zoom, layout.width, layout.height, true);
    }

    private void addNameLabelBounds(Array<PlaybackViewportBounds> outLabels, Object target, String name, float x, float y, float width, float height, boolean active) {
        Vector3 screenPos = this.camera.project(EditorGlobals.tempVec3A.set(x, y + height, 0.0f));
        Vector2 stagePos = EditorGlobals.tempVec2A.set(screenPos.x, (Gdx.graphics.getHeight() - 1) - screenPos.y);
        EditorGlobals.stage.screenToStageCoordinates(stagePos);
        PlaybackViewportBounds labelBounds = Pools.obtain(PlaybackViewportBounds.class);
        labelBounds.target = target;
        labelBounds.itemName = name;
        labelBounds.selected = EditorGlobals.editor.isSelected(target);
        labelBounds.active = active;
        labelBounds.set(stagePos.x - 7.0f, stagePos.y - height - 7.0f, width + 14.0f, height + 14.0f);
        outLabels.add(labelBounds);
    }

    private void drawNameLabelPass(Array<PlaybackViewportBounds> labels, Batch batch, boolean drawSelected) {
        int labelCount = labels.size;
        for (int j = 0; j < labelCount; ++j) {
            PlaybackViewportBounds labelBounds = labels.get(j);
            if (labelBounds.selected != drawSelected) continue;
            boolean overlapsDrawn = false;
            for (int k = 0; k < labelCount; ++k) {
                PlaybackViewportBounds otherBounds = labels.get(k);
                if (!otherBounds.drawn || (!drawSelected ? k >= j && !otherBounds.selected : k >= j || otherBounds.selected != drawSelected)) continue;
                if (labelBounds.overlaps(otherBounds)) {
                    overlapsDrawn = true;
                    break;
                }
            }
            if (overlapsDrawn) continue;
            labelBounds.drawn = true;
            Object target = labelBounds.target;
            Color color;
            if (!labelBounds.active) {
                color = DIMMED_NAME_LABEL_COLOR;
            } else if (labelBounds.selected || target == EditorGlobals.editor.selectionMgr.selectionBox.hoveredTarget) {
                color = SELECTED_NAME_LABEL_COLOR;
            } else if (target instanceof BoneModel) {
                color = EditorGlobals.tempColorMain.set(((BoneModel)target).color);
                if (color.equals(BoneModel.defaultColor)) {
                    color = NAME_LABEL_COLOR;
                } else {
                    EditorGlobals.adjustLightness(color);
                }
            } else {
                color = target instanceof BoundingBoxAttachmentModel || target instanceof ClippingAttachmentModel || target instanceof PointAttachmentModel || target instanceof PathAttachmentModel ? EditorGlobals.adjustLightness(EditorGlobals.tempColorMain.set(((ColorableModel)target).getColor())) : NAME_LABEL_COLOR;
            }
            this.drawOutlinedText(batch, labelBounds.itemName, labelBounds.x, labelBounds.y + labelBounds.height - 4.0f, labelBounds.width, color);
        }
    }

    public void drawOutlinedText(Batch batch, String text, float x, float y, float targetWidth, Color color) {
        BitmapFontCache cache = this.fontCache;
        this.outlineShadowColor.set(Color.BLACK);
        this.outlineShadowColor.a = Interpolation.exp10In.apply(color.a);
        cache.setColor(this.outlineShadowColor);
        cache.setText(text, x - 1.0f, y, targetWidth, Align.center, false);
        cache.draw(batch);
        cache.translate(2.0f, 0.0f);
        cache.draw(batch);
        cache.translate(-1.0f, -1.0f);
        cache.draw(batch);
        cache.translate(0.0f, 2.0f);
        cache.draw(batch);
        cache.translate(-2.0f, -1.0f);
        cache.draw(batch);
        cache.translate(4.0f, 0.0f);
        cache.draw(batch);
        cache.translate(-2.0f, -2.0f);
        cache.draw(batch);
        cache.translate(0.0f, 4.0f);
        cache.draw(batch);
        cache.translate(-1.0f, -1.0f);
        cache.draw(batch);
        cache.translate(2.0f, 0.0f);
        cache.draw(batch);
        cache.translate(0.0f, -2.0f);
        cache.draw(batch);
        cache.translate(-2.0f, 0.0f);
        cache.draw(batch);
        cache.translate(1.0f, 1.0f);
        cache.setColors(color);
        cache.draw(batch);
    }

    private void drawSelectionOutlines(boolean isCreating, AttachmentModel previewAttachment) {
        Object hoveredTarget = EditorGlobals.editor.selectionMgr.selectionBox.hoveredTarget;
        boolean forceOutline = false;
        int skeletonCount;
        AttachmentModel attachmentModel;
        int attIndex;
        Object[] attachmentItems;
        int skelIndex;
        if (EditorGlobals.editor.outlineShader.isCompiled) {
            skeletonCount = EditorGlobals.editor.project.skeletons.size;
            for (skelIndex = 0; skelIndex < skeletonCount; ++skelIndex) {
                SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(skelIndex);
                if (!skeletonModel.visible) continue;
                attachmentItems = skeletonModel.attachments.items;
                int attachmentCount = skeletonModel.attachments.size;
                for (attIndex = 0; attIndex < attachmentCount; ++attIndex) {
                    attachmentModel = (AttachmentModel)attachmentItems[attIndex];
                    if (!attachmentModel.skinBoundFlag || previewAttachment != attachmentModel && (!attachmentModel.isCurrentAttachment() || previewAttachment != null && previewAttachment.slot == attachmentModel.slot)) continue;
                    Color color = null;
                    boolean isSelected = EditorGlobals.editor.isSelected(attachmentModel);
                    if (isSelected) {
                        color = SELECTED_OUTLINE_COLOR;
                    } else if (isCreating && EditorGlobals.actions.createTool.pendingAttachments.contains(attachmentModel, true)) {
                        color = SELECTED_OUTLINE_COLOR;
                    } else if (attachmentModel == hoveredTarget || previewAttachment == attachmentModel) {
                        color = HOVER_OUTLINE_COLOR;
                    }
                    if (color == null || !(attachmentModel instanceof RegionAttachmentModel) && !(attachmentModel instanceof MeshAttachmentModel)) continue;
                    color = EditorGlobals.tempColorWithAlpha(color, (isSelected ? 0.9f : 1.0f) * this.overlayFadeAlpha * Interpolation.pow2In.apply(EditorGlobals.editor.project.fadeInAlpha));
                    this.clippingStats.drawAttachmentOutline(color, attachmentModel.slot.runtimeSlot, attachmentModel.getAttachment(), Math.min(5.0f, this.camera.zoom));
                }
            }
        }
        Gdx.gl.glBlendFunc(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
        this.lineRenderer.begin();
        skeletonCount = EditorGlobals.editor.project.skeletons.size;
        for (skelIndex = 0; skelIndex < skeletonCount; ++skelIndex) {
            SkeletonModel skeletonModel = EditorGlobals.editor.project.skeletons.get(skelIndex);
            if (!skeletonModel.visible) continue;
            attachmentItems = skeletonModel.attachments.items;
            int attachmentCount = skeletonModel.attachments.size;
            for (attIndex = 0; attIndex < attachmentCount; ++attIndex) {
                attachmentModel = (AttachmentModel)attachmentItems[attIndex];
                if (!attachmentModel.skinBoundFlag || previewAttachment != attachmentModel && (!attachmentModel.isCurrentAttachment() || previewAttachment != null && previewAttachment.slot == attachmentModel.slot)) continue;
                boolean isSelected = EditorGlobals.editor.isSelected(attachmentModel) || forceOutline;
                if (EditorGlobals.editor.outlineShader.isCompiled && !forceOutline) {
                    if (isSelected && !EditorGlobals.editor.animateMode) {
                        this.lineRenderer.setColor(SELECTED_OUTLINE_COLOR);
                        this.drawAttachmentBounds(attachmentModel, false);
                        continue;
                    }
                    if (attachmentModel != hoveredTarget && previewAttachment != attachmentModel) continue;
                    isCreating = attachmentModel.isViewportVisible(false, false);
                    Color color = isCreating || previewAttachment == attachmentModel ? (isSelected ? SELECTED_OUTLINE_COLOR : HOVER_OUTLINE_COLOR) : HIDDEN_HOVER_OUTLINE_COLOR;
                    this.lineRenderer.setColor(color);
                    this.drawAttachmentBounds(attachmentModel, true);
                    continue;
                }
                if (isSelected) {
                    this.lineRenderer.setColor(SELECTED_OUTLINE_COLOR);
                    this.drawAttachmentBounds(attachmentModel, false);
                    continue;
                }
                if (attachmentModel != hoveredTarget && previewAttachment != attachmentModel) continue;
                this.lineRenderer.setColor(HOVER_OUTLINE_COLOR);
                this.drawAttachmentBounds(attachmentModel, true);
            }
        }
        this.lineRenderer.end();
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    private void drawAttachmentBounds(AttachmentModel attachmentModel, boolean isHover) {
        EditorGlobals.tempColorAlt.set(this.lineRenderer.getColor()).mul(1.0f, 1.0f, 1.0f, EditorGlobals.getViewportFade() * Interpolation.pow2In.apply(EditorGlobals.editor.project.fadeInAlpha));
        this.lineRenderer.setColor(EditorGlobals.tempColorWithAlpha(EditorGlobals.tempColorAlt, isHover ? 1.0f : 0.7f).premultiplyAlpha());
        if (attachmentModel instanceof RegionAttachmentModel) {
            float[] coords = ((RegionAttachmentModel)attachmentModel).worldVertices;
            Vector2 cornerA = EditorGlobals.tempVec2(coords[0], coords[1]);
            Vector2 cornerB = EditorGlobals.setTempVec2B(coords[2], coords[3]);
            Vector2 cornerC = EditorGlobals.setTempVec2C(coords[4], coords[5]);
            Vector2 cornerD = EditorGlobals.setTempVec2D(coords[6], coords[7]);
            this.lineRenderer.drawLine(cornerA, cornerB, isHover);
            this.lineRenderer.drawLine(cornerB, cornerC, isHover);
            this.lineRenderer.drawLine(cornerC, cornerD, isHover);
            this.lineRenderer.drawLine(cornerD, cornerA, isHover);
            this.lineRenderer.setColor(EditorGlobals.tempColorAlt.premultiplyAlpha());
            this.regionHullVertices.size = 0;
            this.regionHullVertices.addAll(cornerA.x, cornerA.y, cornerB.x, cornerB.y, cornerC.x, cornerC.y, cornerD.x, cornerD.y);
            if (!isHover) {
                this.drawPolygonCorners(this.regionHullVertices, 8);
            }
        } else if (!EditorGlobals.editor.isSelected(attachmentModel) && attachmentModel instanceof VertexAttachmentModel) {
            if (attachmentModel instanceof PathAttachmentModel) {
                return;
            }
            VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)attachmentModel;
            if (vertexAttachmentModel.hullLength < 6) {
                return;
            }
            if (attachmentModel instanceof MeshAttachmentModel) {
                float[] floatArray = vertexAttachmentModel.worldVertices.items;
                int lastEdgeIndex = vertexAttachmentModel.hullLength - 2;
                for (int j = 0; j < lastEdgeIndex; j += 2) {
                    this.lineRenderer.drawLine(floatArray[j], floatArray[j + 1], floatArray[j + 2], floatArray[j + 3], isHover);
                }
                this.lineRenderer.drawLine(floatArray[0], floatArray[1], floatArray[vertexAttachmentModel.hullLength - 2], floatArray[vertexAttachmentModel.hullLength - 1], isHover);
            }
            this.lineRenderer.setColor(EditorGlobals.tempColorAlt.premultiplyAlpha());
            if (!isHover) {
                this.drawPolygonCorners(vertexAttachmentModel.worldVertices, vertexAttachmentModel.hullLength);
            }
        }
    }

    public void drawBoundsBox(float x, float y, float width, float height, Color color, float alpha) {
        float zoom = this.camera.zoom;
        this.lineRenderer.setColor(EditorGlobals.tempColorWithAlpha(HOVER_OUTLINE_COLOR, 0.35f * alpha));
        this.lineRenderer.drawStraightLine(x, y, x + width, y, zoom);
        this.lineRenderer.drawStraightLine(x, y, x, y + height, zoom);
        this.lineRenderer.drawStraightLine(x + width, y + height, x + width, y, zoom);
        this.lineRenderer.drawStraightLine(x + width, y + height, x, y + height, zoom);
        this.lineRenderer.setColor(EditorGlobals.tempColorWithAlpha(color, alpha));
        this.drawCornerBrackets(x, y, width, height);
        this.drawCornerBrackets(x + width, y, -width, height);
        this.drawCornerBrackets(x, y + height, width, -height);
        this.drawCornerBrackets(x + width, y + height, -width, -height);
    }

    private void drawCornerBrackets(float x, float y, float width, float height) {
        float zoom = this.camera.zoom;
        float bracketLen = Math.min(15.0f * zoom, Math.min(Math.abs(width), Math.abs(height)) / 4.0f);
        float dirX = Math.signum(width);
        float dirY = Math.signum(height);
        float thickness = 2.0f;
        float xOffset = dirX < 0.0f ? 0.0f : zoom;
        float yOffset = dirY < 0.0f ? 0.0f : zoom;
        float xInset = dirX * zoom;
        if (dirX < 0.0f) {
            xInset *= 2.0f;
        }
        this.lineRenderer.drawStraightLine(x - xInset, y + yOffset, x + bracketLen * dirX, y + yOffset, thickness * -dirY * zoom);
        this.lineRenderer.drawStraightLine(x + xOffset, y, x + xOffset, y + bracketLen * dirY, thickness * -dirX * zoom);
    }

    private void drawPolygonCorners(FloatArray vertices, int vertexCount) {
        float[] items = vertices.items;
        float zoom = this.camera.zoom;
        float lineWidth = 2.5f * zoom;
        float maxBracketLen = 15.0f * zoom;
        Vector2 firstVertex = EditorGlobals.tempVec2(items[0], items[1]);
        Vector2 currVertex = EditorGlobals.setTempVec2B(firstVertex);
        vertexCount -= 2;
        Vector2 prevVertex = EditorGlobals.setTempVec2C(items[vertexCount], items[vertexCount + 1]);
        float firstEdgeLen = Math.min(maxBracketLen, currVertex.dst(prevVertex) / 4.0f);
        float prevEdgeLen = firstEdgeLen;
        for (int j = 0; j < vertexCount; j += 2) {
            Vector2 nextVertex = EditorGlobals.tempVec2D.set(items[j + 2], items[j + 3]);
            float nextEdgeLen = Math.min(maxBracketLen, currVertex.dst(nextVertex) / 4.0f);
            Vector2 prevDir = this.tempDirA.set(prevVertex).sub(currVertex).nor();
            Vector2 nextDir = this.tempDirB.set(nextVertex).sub(currVertex).nor();
            if (Math.abs(prevDir.crs(nextDir)) > 0.5f) {
                this.drawCornerAngle(currVertex, prevVertex, prevEdgeLen, nextVertex, nextEdgeLen, lineWidth);
            }
            prevEdgeLen = nextEdgeLen;
            prevVertex.set(currVertex);
            currVertex.set(nextVertex);
        }
        this.drawCornerAngle(currVertex, prevVertex, prevEdgeLen, firstVertex, firstEdgeLen, lineWidth);
    }

    private void drawCornerAngle(Vector2 corner, Vector2 prevPoint, float prevLen, Vector2 nextPoint, float nextLen, float lineWidth) {
        float overlap = lineWidth * 0.2f;
        lineWidth /= this.camera.zoom;
        this.tempCornerDir.set(nextPoint).sub(corner).nor();
        this.tempDirA.set(this.tempCornerDir).scl(-overlap);
        this.tempCornerStart.set(corner).add(this.tempDirA);
        this.lineRenderer.drawLine(this.tempCornerStart, this.tempCornerDir.scl(nextLen + overlap).add(this.tempCornerStart), lineWidth, false);
        this.tempCornerDir.set(prevPoint).sub(corner).nor();
        this.tempDirA.set(this.tempCornerDir).scl(-overlap);
        this.tempCornerStart.set(corner).add(this.tempDirA);
        this.lineRenderer.drawLine(this.tempCornerStart, this.tempCornerDir.scl(prevLen + overlap).add(this.tempCornerStart), lineWidth, false);
    }

    public boolean isBoneDimmed(BoneModel bone) {
        if (EditorGlobals.editor.selectionMgr instanceof InteractiveEditMode && !((InteractiveEditMode)EditorGlobals.editor.selectionMgr).isValidTarget(bone)) {
            return true;
        }
        if (!EditorGlobals.advancedPrefs.dimSkeletons) {
            return false;
        }
        boolean dimmed = false;
        if (EditorGlobals.actions.selected.notEmpty() && bone != EditorGlobals.actions.selectionBox.hoveredTarget) {
            Object[] selectedItems = EditorGlobals.actions.selected.orderedItems().items;
            int selectedCount;
            boolean hasSameSkeleton;
            if (EditorGlobals.actions.isSelectionOfType(AttachmentModel.class)) {
                hasSameSkeleton = false;
                selectedCount = EditorGlobals.actions.selected.size;
                for (int k = 0; k < selectedCount; ++k) {
                    Object selectedItem = selectedItems[k];
                    if (((AttachmentModel)selectedItem).getActiveSkeleton() != bone.skeleton) continue;
                    hasSameSkeleton = true;
                }
                if (!hasSameSkeleton) {
                    dimmed = true;
                }
            }
            if (EditorGlobals.actions.isSelectionOfType(BoneModel.class)) {
                hasSameSkeleton = false;
                selectedCount = EditorGlobals.actions.selected.size;
                for (int k = 0; k < selectedCount; ++k) {
                    Object selectedItem = selectedItems[k];
                    if (((BoneModel)selectedItem).skeleton != bone.skeleton) continue;
                    hasSameSkeleton = true;
                }
                if (!hasSameSkeleton) {
                    dimmed = true;
                }
            }
        }
        return dimmed;
    }

    public boolean isSkeletonDimmed(SkeletonModel skeletonModel) {
        if (!EditorGlobals.advancedPrefs.dimSkeletons) {
            return false;
        }
        if (EditorGlobals.editor.selectionMgr instanceof PolygonEditMode) {
            return ((PolygonEditMode)EditorGlobals.editor.selectionMgr).editedAttachment.getActiveSkeleton() != skeletonModel;
        }
        if (EditorGlobals.editor.selectionMgr instanceof MeshEditMode) {
            return ((MeshEditMode)EditorGlobals.editor.selectionMgr).meshAttachmentModel.getActiveSkeleton() != skeletonModel;
        }
        boolean dimmed = false;
        Object[] selectedItems = EditorGlobals.actions.selected.orderedItems().items;
        int index;
        boolean hasSameSkeleton;
        if (EditorGlobals.actions.isSelectionOfType(AttachmentModel.class)) {
            hasSameSkeleton = false;
            for (index = 0; index < EditorGlobals.actions.selected.size; ++index) {
                Object selectedItem = selectedItems[index];
                if (((AttachmentModel)selectedItem).getActiveSkeleton() != skeletonModel) continue;
                hasSameSkeleton = true;
            }
            if (!hasSameSkeleton) {
                dimmed = true;
            }
        }
        if (EditorGlobals.actions.isSelectionOfType(BoneModel.class)) {
            hasSameSkeleton = false;
            for (index = 0; index < EditorGlobals.actions.selected.size; ++index) {
                Object selectedItem = selectedItems[index];
                if (((BoneModel)selectedItem).skeleton != skeletonModel) continue;
                hasSameSkeleton = true;
            }
            if (!hasSameSkeleton) {
                dimmed = true;
            }
        }
        return dimmed;
    }
}

