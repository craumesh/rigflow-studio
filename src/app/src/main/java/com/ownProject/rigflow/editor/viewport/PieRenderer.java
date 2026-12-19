package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ImmediateModeRenderer;
import com.badlogic.gdx.graphics.glutils.ImmediateModeRenderer20;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class PieRenderer {
    private ImmediateModeRenderer immediateModeRenderer;
    private final Matrix4 combinedMatrix = new Matrix4();
    public TextureRegion editorPieSmallRegion;
    public TextureRegion editorPieLargeRegion;
    public TextureRegion editorPieLinkedSmallRegion;
    public TextureRegion editorPieLinkedLargeRegion;
    public TextureRegion editorPieSmallSelectedRegion;
    public TextureRegion editorPieLargeSelectedRegion;

    public PieRenderer() {
        this.immediateModeRenderer = new ImmediateModeRenderer20(2500, false, true, 1);
        this.editorPieSmallRegion = EditorGlobals.skin.getRegion("editor/pie-small");
        this.editorPieLargeRegion = EditorGlobals.skin.getRegion("editor/pie-large");
        this.editorPieLinkedSmallRegion = EditorGlobals.skin.getRegion("editor/pie-linked-small");
        this.editorPieLinkedLargeRegion = EditorGlobals.skin.getRegion("editor/pie-linked-large");
        this.editorPieSmallSelectedRegion = EditorGlobals.skin.getRegion("editor/pie-small-selected");
        this.editorPieLargeSelectedRegion = EditorGlobals.skin.getRegion("editor/pie-large-selected");
    }

    public void begin(Matrix4 transformMatrix, Matrix4 projectionMatrix, Texture texture) {
        this.combinedMatrix.set(projectionMatrix).mul(transformMatrix);
        texture.bind();
        Gdx.gl.glEnable(GL20.GL_TEXTURE_2D);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        this.immediateModeRenderer.begin(this.combinedMatrix, GL20.GL_TRIANGLE_STRIP);
    }

    public void end() {
        this.immediateModeRenderer.end();
    }

    public void drawSlice(TextureRegion region, float x, float y, float width, float height, float startAngle, float endAngle, Color color) {
        if (startAngle > endAngle) {
            float swap = startAngle;
            startAngle = endAngle;
            endAngle = swap;
        }
        if (endAngle < 0.0f) {
            endAngle += 360.0f;
        }
        if (startAngle < 0.0f) {
            startAngle += 360.0f;
        }
        if (startAngle > endAngle) {
            float swap = startAngle;
            startAngle = endAngle;
            endAngle = swap;
        }
        if (this.immediateModeRenderer.getMaxVertices() - this.immediateModeRenderer.getNumVertices() <= 16) {
            this.immediateModeRenderer.end();
            this.immediateModeRenderer.begin(this.combinedMatrix, GL20.GL_TRIANGLE_STRIP);
        }
        float topY = y + height;
        float rightX = x + width;
        float centerX = x + width / 2.0f;
        float centerY = y + height / 2.0f;
        float uMin = region.getU();
        float uMax = region.getU2();
        float vMin = region.getV();
        float vMax = region.getV2();
        float uSpan = uMax - uMin;
        float vSpan = vMin - vMax;
        float centerU = uMin + uSpan / 2.0f;
        float centerV = vMax + vSpan / 2.0f;
        float topRightAngle = (float)Math.atan2(width, height) * MathUtils.radiansToDegrees;
        float bottomRightAngle = 180.0f - topRightAngle;
        float bottomLeftAngle = topRightAngle + 180.0f;
        float topLeftAngle = 360.0f - topRightAngle;
        float red = color.r;
        float green = color.g;
        float blue = color.b;
        float alpha = color.a;
        this.immediateModeRenderer.color(red, green, blue, alpha);
        this.immediateModeRenderer.texCoord(centerU, centerV);
        this.immediateModeRenderer.vertex(centerX, centerY, 0.0f);
        this.immediateModeRenderer.color(red, green, blue, alpha);
        this.immediateModeRenderer.texCoord(centerU, centerV);
        this.immediateModeRenderer.vertex(centerX, centerY, 0.0f);
        this.emitSliceEdgeVertex(x, y, width, height, startAngle, centerX, centerY, uMin, vMax, uSpan, vSpan, topRightAngle, bottomRightAngle, bottomLeftAngle, topLeftAngle, red, green, blue, alpha);
        this.immediateModeRenderer.color(red, green, blue, alpha);
        this.immediateModeRenderer.texCoord(centerU, centerV);
        this.immediateModeRenderer.vertex(centerX, centerY, 0.0f);
        if (endAngle > topRightAngle) {
            if (startAngle < topRightAngle) {
                this.immediateModeRenderer.color(red, green, blue, alpha);
                this.immediateModeRenderer.texCoord(uMax, vMin);
                this.immediateModeRenderer.vertex(rightX, topY, 0.0f);
            }
            if (endAngle > bottomRightAngle) {
                if (startAngle < bottomRightAngle) {
                    this.immediateModeRenderer.color(red, green, blue, alpha);
                    this.immediateModeRenderer.texCoord(uMax, vMax);
                    this.immediateModeRenderer.vertex(rightX, y, 0.0f);
                    this.immediateModeRenderer.color(red, green, blue, alpha);
                    this.immediateModeRenderer.texCoord(uMax, vMax);
                    this.immediateModeRenderer.vertex(rightX, y, 0.0f);
                    this.immediateModeRenderer.color(red, green, blue, alpha);
                    this.immediateModeRenderer.texCoord(centerU, centerV);
                    this.immediateModeRenderer.vertex(centerX, centerY, 0.0f);
                }
                if (endAngle > bottomLeftAngle) {
                    if (startAngle < bottomLeftAngle) {
                        this.immediateModeRenderer.color(red, green, blue, alpha);
                        this.immediateModeRenderer.texCoord(uMin, vMax);
                        this.immediateModeRenderer.vertex(x, y, 0.0f);
                    }
                    if (endAngle > topLeftAngle && startAngle < topLeftAngle) {
                        this.immediateModeRenderer.color(red, green, blue, alpha);
                        this.immediateModeRenderer.texCoord(uMin, vMin);
                        this.immediateModeRenderer.vertex(x, topY, 0.0f);
                        this.immediateModeRenderer.color(red, green, blue, alpha);
                        this.immediateModeRenderer.texCoord(uMin, vMin);
                        this.immediateModeRenderer.vertex(x, topY, 0.0f);
                        this.immediateModeRenderer.color(red, green, blue, alpha);
                        this.immediateModeRenderer.texCoord(centerU, centerV);
                        this.immediateModeRenderer.vertex(centerX, centerY, 0.0f);
                    }
                }
            }
        }
        this.emitSliceEdgeVertex(x, y, width, height, endAngle, centerX, centerY, uMin, vMax, uSpan, vSpan, topRightAngle, bottomRightAngle, bottomLeftAngle, topLeftAngle, red, green, blue, alpha);
    }

    public TextureRegion selectRegionBySize(int flags, TextureRegion largeRegion, TextureRegion smallRegion) {
        return (flags & 2) == 2 ? largeRegion : smallRegion;
    }

    private void emitSliceEdgeVertex(float x, float y, float width, float height, float angleDeg, float centerX, float centerY, float uMin, float vMax, float uSpan, float vSpan, float topRightAngle, float bottomRightAngle, float bottomLeftAngle, float topLeftAngle, float red, float green, float blue, float colorAlpha) {
        float radians = angleDeg * MathUtils.degreesToRadians;
        float sin = (float)Math.sin(radians);
        float cos = (float)Math.cos(radians);
        float distance = angleDeg >= topRightAngle && angleDeg <= bottomRightAngle || angleDeg >= bottomLeftAngle && angleDeg <= topLeftAngle ? Math.abs(width / 2.0f / sin) : Math.abs(height / 2.0f / cos);
        float edgeX = centerX + distance * sin;
        float edgeY = centerY + distance * cos;
        float u = uMin + uSpan * ((edgeX - x) / width);
        float v = vMax + vSpan * ((edgeY - y) / height);
        this.immediateModeRenderer.color(red, green, blue, colorAlpha);
        this.immediateModeRenderer.texCoord(u, v);
        this.immediateModeRenderer.vertex(edgeX, edgeY, 0.0f);
        this.immediateModeRenderer.color(red, green, blue, colorAlpha);
        this.immediateModeRenderer.texCoord(u, v);
        this.immediateModeRenderer.vertex(edgeX, edgeY, 0.0f);
    }
}

