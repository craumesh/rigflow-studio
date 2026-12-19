package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class ToolHandleRenderer {
    public static final Color AXIS_HOVER_COLOR = new Color(1.0f, 1.0f, 1.0f, 1.0f);
    public static final Color AXIS_X_COLOR = new Color(1.0f, 0.0f, 0.0f, 1.0f);
    public static final Color AXIS_Y_COLOR = new Color(0.0f, 1.0f, 0.0f, 1.0f);
    private static final Color ROTATE_TOOL_COLOR = new Color(1.0f, 0.0f, 0.0f, 1.0f);
    public static final Color SELECTION_BOX_FILL_COLOR = new Color(0x0060FF3F);
    public static final Color SELECTION_BOX_BORDER_COLOR = new Color(0x0060FFFF);
    private static final Color POSE_HANDLE_COLOR = Color.RED;
    private static final Color POSE_HANDLE_ACTIVE_COLOR = Color.GREEN;
    public static final Color LENGTH_TOOL_COLOR = Color.RED;
    private static final Color ORIGIN_COLOR = Color.WHITE;
    private static final Color ORIGIN_HOVER_COLOR = Color.WHITE;
    public OrthographicCamera camera;
    public ShapeRenderer shapeRenderer;
    public LineRenderer lineRenderer;
    private Drawable editorToolTranslateDrawable;
    private Drawable editorToolRotateDrawable;
    private Drawable editorToolScaleDrawable;
    private Drawable editorToolPoseDrawable;
    public Drawable editorToolLengthDrawable;
    public TextureRegion editorToolShearCircleRegion;
    public TextureRegionDrawable editorToolShearLineDrawable;
    public TextureRegionDrawable editorToolShearLineShadowDrawable;
    private Drawable editorToolOriginOverDrawable;
    private Drawable editorToolOriginDrawable;
    public Drawable editorPathConstraintDrawable;

    public ToolHandleRenderer() {
        this.lineRenderer = EditorGlobals.viewport.lineRenderer;
        this.shapeRenderer = EditorGlobals.viewport.shapeRenderer;
        this.camera = EditorGlobals.viewport.camera;
        this.editorToolTranslateDrawable = EditorGlobals.skin.getDrawable("editor/tool-translate");
        this.editorToolRotateDrawable = EditorGlobals.skin.getDrawable("editor/tool-rotate");
        this.editorToolScaleDrawable = EditorGlobals.skin.getDrawable("editor/tool-scale");
        this.editorToolShearLineDrawable = (TextureRegionDrawable)EditorGlobals.skin.getDrawable("editor/tool-shear-line");
        this.editorToolShearLineShadowDrawable = (TextureRegionDrawable)EditorGlobals.skin.getDrawable("editor/tool-shear-line-shadow");
        this.editorToolShearCircleRegion = EditorGlobals.skin.getRegion("editor/tool-shear-circle");
        this.editorToolPoseDrawable = EditorGlobals.skin.getDrawable("editor/tool-pose");
        this.editorToolLengthDrawable = EditorGlobals.skin.getDrawable("editor/tool-length");
        this.editorToolOriginDrawable = EditorGlobals.skin.getDrawable("editor/tool-origin");
        this.editorToolOriginOverDrawable = EditorGlobals.skin.getDrawable("editor/tool-originOver");
        this.editorPathConstraintDrawable = EditorGlobals.skin.getDrawable("editor/pathConstraint");
    }

    public void setToolColor(Color color) {
        this.lineRenderer.setColor(EditorGlobals.tempColorWithAlpha(color, EditorGlobals.lerpViewportFade(0.35f, 1.0f)));
    }

    private void drawOriginHandle(boolean isHovered, float x, float y) {
        if (EditorGlobals.isCtrlDown()) {
            isHovered = false;
        }
        this.setToolColor(isHovered ? ORIGIN_HOVER_COLOR : ORIGIN_COLOR);
        float width = this.editorToolOriginDrawable.getMinWidth();
        float height = this.editorToolOriginDrawable.getMinHeight();
        Vector3 screenPos = new Vector3();
        this.camera.project(screenPos.set(x, y, 0.0f));
        screenPos.x = (int)(screenPos.x - width / 2.0f);
        screenPos.y = (int)(screenPos.y - width / 2.0f);
        this.lineRenderer.getProjectionMatrix().setToOrtho2D(0.0f, 0.0f, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        this.lineRenderer.begin();
        if (isHovered) {
            this.editorToolOriginOverDrawable.draw(this.lineRenderer, screenPos.x, screenPos.y, width, height);
        }
        this.editorToolOriginDrawable.draw(this.lineRenderer, screenPos.x, screenPos.y, width, height);
        this.lineRenderer.end();
        this.lineRenderer.setProjectionMatrix(this.camera.combined);
    }

    public void drawTranslateHandles(float x, float y, float angleX, float angleY, boolean hoverX, boolean hoverY) {
        float zoomScale = this.camera.zoom * EditorGlobals.editor.uiScale;
        angleX -= 90.0f;
        angleY -= 90.0f;
        Matrix4 transformMatrix = this.lineRenderer.getTransformMatrix();
        transformMatrix.trn(x, y, 0.0f);
        transformMatrix.scl(zoomScale, zoomScale, 1.0f);
        float handleWidth = this.editorToolTranslateDrawable.getMinWidth();
        float handleHeight = this.editorToolTranslateDrawable.getMinHeight();
        transformMatrix.rotate(0.0f, 0.0f, 1.0f, angleY);
        this.lineRenderer.begin();
        this.setToolColor(hoverY ? AXIS_HOVER_COLOR : AXIS_Y_COLOR);
        this.editorToolTranslateDrawable.draw(this.lineRenderer, -handleWidth / 2.0f, -handleHeight / 2.0f + 20.0f, handleWidth, handleHeight);
        this.lineRenderer.end();
        transformMatrix.rotate(0.0f, 0.0f, 1.0f, -angleY + angleX);
        this.lineRenderer.begin();
        this.setToolColor(hoverX ? AXIS_HOVER_COLOR : AXIS_X_COLOR);
        this.editorToolTranslateDrawable.draw(this.lineRenderer, -handleWidth / 2.0f, -handleHeight / 2.0f + 20.0f, handleWidth, handleHeight);
        this.lineRenderer.end();
        transformMatrix.rotate(0.0f, 0.0f, 1.0f, -angleX);
        transformMatrix.scl(1.0f / zoomScale, 1.0f / zoomScale, 1.0f);
        transformMatrix.trn(-x, -y, 0.0f);
        this.lineRenderer.setColor(Color.WHITE);
    }

    public void drawRotateHandle(float x, float y, float rotation, Boolean originHovered) {
        if (originHovered != null) {
            this.drawOriginHandle(originHovered, x, y);
        }
        float zoomScale = this.camera.zoom * EditorGlobals.editor.uiScale;
        Matrix4 transformMatrix = this.lineRenderer.getTransformMatrix();
        transformMatrix.scl(zoomScale, zoomScale, 1.0f);
        transformMatrix.trn(x, y, 0.0f);
        transformMatrix.rotate(0.0f, 0.0f, 1.0f, rotation - 90.0f);
        this.lineRenderer.begin();
        this.setToolColor(ROTATE_TOOL_COLOR);
        float handleWidth = this.editorToolRotateDrawable.getMinWidth();
        float handleHeight = this.editorToolRotateDrawable.getMinHeight();
        this.editorToolRotateDrawable.draw(this.lineRenderer, -handleWidth / 2.0f, -handleHeight / 2.0f, handleWidth, handleHeight);
        this.lineRenderer.end();
        transformMatrix.rotate(0.0f, 0.0f, 1.0f, -(rotation - 90.0f));
        transformMatrix.scl(1.0f / zoomScale, 1.0f / zoomScale, 1.0f);
        transformMatrix.trn(-x, -y, 0.0f);
        this.lineRenderer.setColor(Color.WHITE);
    }

    public void drawScaleHandles(float x, float y, float scaleX, float scaleY, float angleX, float angleY, boolean hoverX, boolean hoverY, Boolean originHovered) {
        if (originHovered != null) {
            this.drawOriginHandle(originHovered, x, y);
        }
        float zoomScale = this.camera.zoom * EditorGlobals.editor.uiScale;
        float extraHeight = 5.0f;
        float drawOffsetX = -13.0f;
        float drawOffsetY = -33.0f;
        angleX -= 90.0f;
        angleY -= 90.0f;
        Matrix4 transformMatrix = this.lineRenderer.getTransformMatrix();
        transformMatrix.trn(x, y, 0.0f);
        transformMatrix.scl(zoomScale, zoomScale, 1.0f);
        transformMatrix.rotate(0.0f, 0.0f, 1.0f, angleY);
        this.lineRenderer.begin();
        this.setToolColor(hoverY ? AXIS_HOVER_COLOR : AXIS_Y_COLOR);
        float handleWidth = this.editorToolScaleDrawable.getMinWidth();
        float handleHeight = Math.max(this.editorToolScaleDrawable.getMinHeight(), (this.editorToolScaleDrawable.getMinHeight() + extraHeight) * scaleY);
        this.editorToolScaleDrawable.draw(this.lineRenderer, drawOffsetX, drawOffsetY + 18.0f, handleWidth, handleHeight);
        this.lineRenderer.end();
        transformMatrix.rotate(0.0f, 0.0f, 1.0f, -angleY + angleX);
        this.lineRenderer.begin();
        this.setToolColor(hoverX ? AXIS_HOVER_COLOR : AXIS_X_COLOR);
        handleWidth = this.editorToolScaleDrawable.getMinWidth();
        handleHeight = Math.max(this.editorToolScaleDrawable.getMinHeight(), (this.editorToolScaleDrawable.getMinHeight() + extraHeight) * scaleX);
        this.editorToolScaleDrawable.draw(this.lineRenderer, drawOffsetX, drawOffsetY + 18.0f, handleWidth, handleHeight);
        this.lineRenderer.end();
        transformMatrix.rotate(0.0f, 0.0f, 1.0f, -angleX);
        transformMatrix.scl(1.0f / zoomScale, 1.0f / zoomScale, 1.0f);
        transformMatrix.trn(-x, -y, 0.0f);
        this.lineRenderer.setColor(Color.WHITE);
    }

    public void drawPoseHandle(float x, float y, boolean isActive, float rotation) {
        float zoomScale = this.camera.zoom * EditorGlobals.editor.uiScale;
        float activeScale = isActive ? 1.3f : 1.0f;
        float drawWidth = this.editorToolPoseDrawable.getMinWidth() * zoomScale * activeScale;
        zoomScale = this.editorToolPoseDrawable.getMinHeight() * zoomScale * activeScale;
        Matrix4 transformMatrix = this.lineRenderer.getTransformMatrix();
        transformMatrix.trn(x, y, 0.0f);
        transformMatrix.rotate(0.0f, 0.0f, 1.0f, rotation);
        this.lineRenderer.begin();
        this.setToolColor(isActive ? POSE_HANDLE_ACTIVE_COLOR : POSE_HANDLE_COLOR);
        this.editorToolPoseDrawable.draw(this.lineRenderer, -drawWidth / 2.0f, -zoomScale / 2.0f, drawWidth, zoomScale);
        this.lineRenderer.end();
        transformMatrix.rotate(0.0f, 0.0f, 1.0f, -rotation);
        transformMatrix.trn(-x, -y, 0.0f);
        this.lineRenderer.setColor(Color.WHITE);
    }
}

