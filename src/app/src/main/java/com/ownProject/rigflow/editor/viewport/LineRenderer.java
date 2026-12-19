package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.Vector2;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class LineRenderer extends SpriteBatch {
    private final TextureRegion lineRegion;
    private final TextureRegion dashedLineRegion;
    private final float[] lineVertices = new float[20];
    private final float[] dashedVertices = new float[20];
    private boolean scaleByZoom;

    public LineRenderer(boolean scaleByZoom) {
        super(8191);
        this.scaleByZoom = scaleByZoom;
        super.setBlendFunction(-1, -1);
        this.lineRegion = EditorGlobals.skin.getRegion(scaleByZoom ? "editor/line" : "line");
        this.dashedLineRegion = EditorGlobals.skin.getRegion("line/line-dashed");
        TextureRegion region = this.lineRegion;
        float u = region.getU();
        region = this.lineRegion;
        float v2 = region.getV2();
        region = this.lineRegion;
        float u2 = region.getU2();
        region = this.lineRegion;
        float v = region.getV();
        this.lineVertices[3] = u;
        this.lineVertices[4] = v2;
        this.lineVertices[8] = u;
        this.lineVertices[9] = v;
        this.lineVertices[13] = u2;
        this.lineVertices[14] = v;
        this.lineVertices[18] = u2;
        this.lineVertices[19] = v2;
        this.dashedVertices[4] = 1.0f;
        this.dashedVertices[19] = 1.0f;
    }

    @Override
    public void setBlendFunction(int srcFunc, int dstFunc) {
    }

    public void drawLine(Vector2 start, Vector2 end, boolean dashed) {
        if (dashed) {
            this.drawDashedLine(start.x, start.y, end.x, end.y, 2.0f);
        } else {
            this.drawSolidLine(start.x, start.y, end.x, end.y, 2.0f);
        }
    }

    public void drawLine(float x1, float y1, float x2, float y2, boolean dashed) {
        if (dashed) {
            this.drawDashedLine(x1, y1, x2, y2, 2.0f);
        } else {
            this.drawSolidLine(x1, y1, x2, y2, 2.0f);
        }
    }

    public void drawLine(Vector2 start, Vector2 end, float width, boolean dashed) {
        if (dashed) {
            this.drawDashedLine(start.x, start.y, end.x, end.y, width);
        } else {
            this.drawSolidLine(start.x, start.y, end.x, end.y, width);
        }
    }

    public void drawLine(float x1, float y1, float x2, float y2, float width, boolean dashed) {
        if (dashed) {
            this.drawDashedLine(x1, y1, x2, y2, width);
        } else {
            this.drawSolidLine(x1, y1, x2, y2, width);
        }
    }

    private void drawSolidLine(float x1, float y1, float x2, float y2, float width) {
        float perpX = y2 - y1;
        float perpY = x1 - x2;
        width = width * 0.5f / (float)Math.sqrt(perpX * perpX + perpY * perpY);
        if (this.scaleByZoom) {
            width *= EditorGlobals.viewport.camera.zoom;
        }
        perpX *= width;
        perpY *= width;
        float color = this.getPackedColor();
        float[] vertices = this.lineVertices;
        this.lineVertices[0] = x1 - perpX;
        vertices[1] = y1 - perpY;
        vertices[2] = color;
        vertices[5] = x1 + perpX;
        vertices[6] = y1 + perpY;
        vertices[7] = color;
        vertices[10] = x2 + perpX;
        vertices[11] = y2 + perpY;
        vertices[12] = color;
        vertices[15] = x2 - perpX;
        vertices[16] = y2 - perpY;
        vertices[17] = color;
        TextureRegion region = this.lineRegion;
        this.draw(region.getTexture(), vertices, 0, 20);
    }

    private void drawDashedLine(float x1, float y1, float x2, float y2, float width) {
        float perpX = y2 - y1;
        float perpY = x1 - x2;
        float length = (float)Math.sqrt(perpX * perpX + perpY * perpY);
        width = width * 0.5f / length;
        length /= 63.0f;
        if (this.scaleByZoom) {
            length /= EditorGlobals.viewport.camera.zoom;
            width *= EditorGlobals.viewport.camera.zoom;
        }
        perpX *= width;
        perpY *= width;
        float color = this.getPackedColor();
        float[] vertices = this.dashedVertices;
        this.dashedVertices[13] = length;
        vertices[18] = length;
        vertices[0] = x1 - perpX;
        vertices[1] = y1 - perpY;
        vertices[2] = color;
        vertices[5] = x1 + perpX;
        vertices[6] = y1 + perpY;
        vertices[7] = color;
        vertices[10] = x2 + perpX;
        vertices[11] = y2 + perpY;
        vertices[12] = color;
        vertices[15] = x2 - perpX;
        vertices[16] = y2 - perpY;
        vertices[17] = color;
        TextureRegion region = this.dashedLineRegion;
        this.draw(region.getTexture(), vertices, 0, 20);
    }

    public void drawStraightLine(float x1, float y1, float x2, float y2, float thickness) {
        float height = y2 - y1;
        if (height == 0.0f) {
            this.draw(EditorGlobals.whiteRegion, x1, y1, x2 - x1, thickness);
        } else {
            this.draw(EditorGlobals.whiteRegion, x1, y1, thickness, height);
        }
    }

    public void drawCurve(float x1, float y1, float cx1, float cy1, float cx2, float cy2, float x2, float y2, int segments, float width) {
        float subdivStep = 1.0f / segments;
        float subdivStep2 = subdivStep * subdivStep;
        float subdivStep3 = subdivStep * subdivStep * subdivStep;
        float pre1 = 3.0f * subdivStep;
        float pre2 = 3.0f * subdivStep2;
        float pre4 = 6.0f * subdivStep2;
        float pre5 = 6.0f * subdivStep3;
        float tmp1x = x1 - cx1 * 2.0f + cx2;
        float tmp1y = y1 - cy1 * 2.0f + cy2;
        float tmp2x = (cx1 - cx2) * 3.0f - x1 + x2;
        float tmp2y = (cy1 - cy2) * 3.0f - y1 + y2;
        float fx = x1;
        float fy = y1;
        float dfx = (cx1 - x1) * pre1 + tmp1x * pre2 + tmp2x * subdivStep3;
        float dfy = (cy1 - y1) * pre1 + tmp1y * pre2 + tmp2y * subdivStep3;
        float ddfx = tmp1x * pre4 + tmp2x * pre5;
        float ddfy = tmp1y * pre4 + tmp2y * pre5;
        float dddfx = tmp2x * pre5;
        float dddfy = tmp2y * pre5;
        while (segments-- > 0) {
            float prevX = fx;
            float prevY = fy;
            fx += dfx;
            fy += dfy;
            dfx += ddfx;
            dfy += ddfy;
            ddfx += dddfx;
            ddfy += dddfy;
            this.drawSolidLine(prevX, prevY, fx, fy, width);
        }
        this.drawSolidLine(fx, fy, x2, y2, width);
    }

    public void drawCircle(float x, float y, float radius, int segments, float width) {
        if (segments <= 0) {
            throw new IllegalArgumentException("segments must be > 0.");
        }
        float angle = (float)Math.PI * 2 / segments;
        float cos = (float)Math.cos(angle);
        float sin = (float)Math.sin(angle);
        float offsetX = radius;
        float offsetY = 0.0f;
        float pointX = x + offsetX;
        float pointY = y + offsetY;
        --segments;
        for (int j = 0; j < segments; ++j) {
            float prevX = offsetX;
            offsetX = cos * offsetX - sin * offsetY;
            offsetY = sin * prevX + cos * offsetY;
            prevX = pointX;
            float prevY = pointY;
            pointX = x + offsetX;
            pointY = y + offsetY;
            this.drawSolidLine(prevX, prevY, pointX, pointY, width);
        }
        this.drawSolidLine(pointX, pointY, x + radius, y, width);
    }
}

