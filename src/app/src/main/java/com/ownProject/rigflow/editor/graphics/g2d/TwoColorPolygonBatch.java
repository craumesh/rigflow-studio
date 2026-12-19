package com.ownProject.rigflow.editor.graphics.g2d;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Mesh;
import com.badlogic.gdx.graphics.Mesh.VertexDataType;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttribute;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Affine2;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.ownProject.rigflow.editor.runtime.RigMath;

public final class TwoColorPolygonBatch implements PolygonBatchContract {
    private final Mesh mesh;
    private final float[] vertices;
    private final short[] triangles;
    public final Matrix4 transformMatrix;
    public final Matrix4 projectionMatrix;
    private final Matrix4 combinedMatrix;
    private boolean blendingDisabled;
    private final ShaderProgram defaultShader;
    private ShaderProgram shader;
    private int vertexIndex;
    private int triangleIndex;
    private Texture lastTexture;
    private float invTexWidth;
    private float invTexHeight;
    private boolean drawing;
    private int blendSrcFunc;
    private int blendDstFunc;
    private int blendSrcFuncAlpha;
    private int blendDstFuncAlpha;
    private boolean premultipliedAlpha;
    private final Color light;
    private final Color dark;
    private float lightPacked;
    private float darkPacked;
    private int renderCalls;

    /** For {@link #drawSplit}: the batch index of each vertex of the polygon being split, -1 when not copied yet. */
    private int[] splitVertexMap = new int[0];

    public TwoColorPolygonBatch(int size) {
        this(size, size << 1);
    }

    private TwoColorPolygonBatch(int maxVertices, int maxTriangles) {
        this.transformMatrix = new Matrix4();
        this.projectionMatrix = new Matrix4();
        this.combinedMatrix = new Matrix4();
        this.invTexWidth = 0.0f;
        this.invTexHeight = 0.0f;
        this.blendSrcFunc = GL20.GL_SRC_ALPHA;
        this.blendDstFunc = GL20.GL_ONE_MINUS_SRC_ALPHA;
        this.blendSrcFuncAlpha = GL20.GL_SRC_ALPHA;
        this.blendDstFuncAlpha = GL20.GL_ONE_MINUS_SRC_ALPHA;
        this.light = new Color(1.0f, 1.0f, 1.0f, 1.0f);
        this.dark = new Color(0.0f, 0.0f, 0.0f, 1.0f);
        this.lightPacked = Color.WHITE.toFloatBits();
        this.darkPacked = Color.BLACK.toFloatBits();
        this.renderCalls = 0;
        if (maxVertices > Short.MAX_VALUE) {
            throw new IllegalArgumentException("Can't have more than 32767 vertices per batch: " + maxVertices);
        }
        VertexDataType vertexDataType = VertexDataType.VertexArray;
        if (Gdx.gl30 != null) {
            vertexDataType = VertexDataType.VertexBufferObjectWithVAO;
        }
        this.mesh = new Mesh(vertexDataType, false, maxVertices, maxTriangles * 3, new VertexAttribute(VertexAttributes.Usage.Position, 2, ShaderProgram.POSITION_ATTRIBUTE), new VertexAttribute(VertexAttributes.Usage.ColorPacked, 4, "a_light"), new VertexAttribute(VertexAttributes.Usage.ColorPacked, 4, "a_dark"), new VertexAttribute(VertexAttributes.Usage.TextureCoordinates, 2, ShaderProgram.TEXCOORD_ATTRIBUTE + "0"));
        this.vertices = new float[maxVertices * 6];
        this.triangles = new short[maxTriangles * 3];
        String vertexShader = "attribute vec4 a_position;\nattribute vec4 a_light;\nattribute vec4 a_dark;\nattribute vec2 a_texCoord0;\nuniform mat4 u_projTrans;\nvarying vec4 v_light;\nvarying vec4 v_dark;\nvarying vec2 v_texCoords;\n\nvoid main()\n{\n  v_light = a_light;\n  v_light.a = v_light.a * (255.0/254.0);\n  v_dark = a_dark;\n  v_texCoords = a_texCoord0;\n  gl_Position = u_projTrans * a_position;\n}\n";
        String fragmentShader = "#ifdef GL_ES\n#define LOWP lowp\nprecision mediump float;\n#else\n#define LOWP \n#endif\nvarying LOWP vec4 v_light;\nvarying LOWP vec4 v_dark;\nuniform float u_pma;\nvarying vec2 v_texCoords;\nuniform sampler2D u_texture;\nvoid main()\n{\n  vec4 texColor = texture2D(u_texture, v_texCoords);\n  gl_FragColor.a = texColor.a * v_light.a;\n  gl_FragColor.rgb = ((texColor.a - 1.0) * u_pma + 1.0 - texColor.rgb) * v_dark.rgb + texColor.rgb * v_light.rgb;\n}";
        ShaderProgram shaderProgram = new ShaderProgram(vertexShader, fragmentShader);
        if (!shaderProgram.isCompiled()) {
            throw new IllegalArgumentException("Error compiling shader: " + shaderProgram.getLog());
        }
        this.defaultShader = shaderProgram;
        this.shader = this.defaultShader;
        this.projectionMatrix.setToOrtho2D(0.0f, 0.0f, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    @Override
    public void begin() {
        if (this.drawing) {
            throw new IllegalStateException("end must be called before begin.");
        }
        Gdx.gl.glDepthMask(false);
        this.shader.bind();
        this.setupMatrices();
        this.drawing = true;
    }

    @Override
    public void end() {
        if (!this.drawing) {
            throw new IllegalStateException("begin must be called before end.");
        }
        if (this.vertexIndex > 0) {
            this.flush();
        }
        Gdx.gl.glDepthMask(true);
        if (this.isBlendingEnabled()) {
            Gdx.gl.glDisable(GL20.GL_BLEND);
        }
        this.lastTexture = null;
        this.drawing = false;
    }

    @Override
    public void setColor(Color color) {
        this.light.set(color);
        this.lightPacked = color.toFloatBits();
    }

    @Override
    public void setColor(float r, float g, float b, float a) {
        this.light.set(r, g, b, a);
        this.lightPacked = this.light.toFloatBits();
    }

    @Override
    public Color getColor() {
        return this.light;
    }

    @Override
    public float getPackedColor() {
        return this.lightPacked;
    }

    @Override
    public void draw(Texture texture, float x, float y, float width, float height, float u, float v, float u2, float v2) {
        if (!this.drawing) {
            throw new IllegalStateException("begin must be called before draw.");
        }
        short[] batchTriangles = this.triangles;
        float[] batchVertices = this.vertices;
        if (texture != this.lastTexture) {
            this.switchTexture(texture);
        } else if (this.triangleIndex + 6 > batchTriangles.length || this.vertexIndex + 24 > batchVertices.length) {
            this.flush();
        }
        int triIdx = this.triangleIndex;
        int vertIdx = this.vertexIndex / 6;
        batchTriangles[triIdx++] = (short)vertIdx;
        batchTriangles[triIdx++] = (short)(vertIdx + 1);
        batchTriangles[triIdx++] = (short)(vertIdx + 2);
        batchTriangles[triIdx++] = (short)(vertIdx + 2);
        batchTriangles[triIdx++] = (short)(vertIdx + 3);
        batchTriangles[triIdx++] = (short)vertIdx;
        this.triangleIndex = triIdx;
        float fx2 = x + width;
        float fy2 = y + height;
        float lightColor = this.lightPacked;
        float darkColor = this.darkPacked;
        vertIdx = this.vertexIndex;
        batchVertices[vertIdx++] = x;
        batchVertices[vertIdx++] = y;
        batchVertices[vertIdx++] = lightColor;
        batchVertices[vertIdx++] = darkColor;
        batchVertices[vertIdx++] = u;
        batchVertices[vertIdx++] = v;
        batchVertices[vertIdx++] = x;
        batchVertices[vertIdx++] = fy2;
        batchVertices[vertIdx++] = lightColor;
        batchVertices[vertIdx++] = darkColor;
        batchVertices[vertIdx++] = u;
        batchVertices[vertIdx++] = v2;
        batchVertices[vertIdx++] = fx2;
        batchVertices[vertIdx++] = fy2;
        batchVertices[vertIdx++] = lightColor;
        batchVertices[vertIdx++] = darkColor;
        batchVertices[vertIdx++] = u2;
        batchVertices[vertIdx++] = v2;
        batchVertices[vertIdx++] = fx2;
        batchVertices[vertIdx++] = y;
        batchVertices[vertIdx++] = lightColor;
        batchVertices[vertIdx++] = darkColor;
        batchVertices[vertIdx++] = u2;
        batchVertices[vertIdx++] = v;
        this.vertexIndex = vertIdx;
    }

    @Override
    public void draw(Texture texture, float x, float y, float width, float height) {
        if (!this.drawing) {
            throw new IllegalStateException("begin must be called before draw.");
        }
        short[] batchTriangles = this.triangles;
        float[] batchVertices = this.vertices;
        if (texture != this.lastTexture) {
            this.switchTexture(texture);
        } else if (this.triangleIndex + 6 > batchTriangles.length || this.vertexIndex + 24 > batchVertices.length) {
            this.flush();
        }
        int triIdx = this.triangleIndex;
        int vertIdx = this.vertexIndex / 6;
        batchTriangles[triIdx++] = (short)vertIdx;
        batchTriangles[triIdx++] = (short)(vertIdx + 1);
        batchTriangles[triIdx++] = (short)(vertIdx + 2);
        batchTriangles[triIdx++] = (short)(vertIdx + 2);
        batchTriangles[triIdx++] = (short)(vertIdx + 3);
        batchTriangles[triIdx++] = (short)vertIdx;
        this.triangleIndex = triIdx;
        float fx2 = x + width;
        float fy2 = y + height;
        float lightColor = this.lightPacked;
        float darkColor = this.darkPacked;
        vertIdx = this.vertexIndex;
        batchVertices[vertIdx++] = x;
        batchVertices[vertIdx++] = y;
        batchVertices[vertIdx++] = lightColor;
        batchVertices[vertIdx++] = darkColor;
        batchVertices[vertIdx++] = 0.0f;
        batchVertices[vertIdx++] = 1.0f;
        batchVertices[vertIdx++] = x;
        batchVertices[vertIdx++] = fy2;
        batchVertices[vertIdx++] = lightColor;
        batchVertices[vertIdx++] = darkColor;
        batchVertices[vertIdx++] = 0.0f;
        batchVertices[vertIdx++] = 0.0f;
        batchVertices[vertIdx++] = fx2;
        batchVertices[vertIdx++] = fy2;
        batchVertices[vertIdx++] = lightColor;
        batchVertices[vertIdx++] = darkColor;
        batchVertices[vertIdx++] = 1.0f;
        batchVertices[vertIdx++] = 0.0f;
        batchVertices[vertIdx++] = fx2;
        batchVertices[vertIdx++] = y;
        batchVertices[vertIdx++] = lightColor;
        batchVertices[vertIdx++] = darkColor;
        batchVertices[vertIdx++] = 1.0f;
        batchVertices[vertIdx++] = 1.0f;
        this.vertexIndex = vertIdx;
    }

    public void draw(Texture texture, float[] polygonVertices, int verticesOffset, int verticesCount, short[] polygonTriangles, int trianglesOffset, int trianglesCount) {
        if (!this.drawing) {
            throw new IllegalStateException("begin must be called before draw.");
        }
        short[] batchTriangles = this.triangles;
        float[] batchVertices = this.vertices;
        if (texture != this.lastTexture) {
            this.switchTexture(texture);
        } else if (this.triangleIndex + trianglesCount > batchTriangles.length || this.vertexIndex + verticesCount > batchVertices.length) {
            this.flush();
        }
        if (trianglesCount > batchTriangles.length || verticesCount > batchVertices.length) {
            this.drawSplit(polygonVertices, verticesOffset, verticesCount, polygonTriangles, trianglesOffset, trianglesCount);
            return;
        }
        int triIdx = this.triangleIndex;
        int vertIdx = this.vertexIndex;
        int vertexStart = vertIdx / 6;
        for (int i = trianglesOffset, end = trianglesOffset + trianglesCount; i < end; ++i) {
            batchTriangles[triIdx++] = (short)(polygonTriangles[i] + vertexStart);
        }
        this.triangleIndex = triIdx;
        RigMath.copyArray(polygonVertices, verticesOffset, batchVertices, vertIdx, verticesCount);
        this.vertexIndex += verticesCount;
    }

    /**
     * Draws a polygon that does not fit in an empty batch: its triangles are written in order, each with the
     * vertices it uses copied once per part, and the batch is flushed whenever the next triangle would not fit.
     */
    private void drawSplit(float[] polygonVertices, int verticesOffset, int verticesCount, short[] polygonTriangles, int trianglesOffset, int trianglesCount) {
        int polygonVertexCount = verticesCount / 6;
        if (this.splitVertexMap.length < polygonVertexCount) {
            this.splitVertexMap = new int[polygonVertexCount];
        }
        int[] batchIndexOf = this.splitVertexMap;
        java.util.Arrays.fill(batchIndexOf, 0, polygonVertexCount, -1);
        short[] batchTriangles = this.triangles;
        float[] batchVertices = this.vertices;
        for (int i = trianglesOffset, end = trianglesOffset + trianglesCount; i < end; i += 3) {
            if (this.triangleIndex + 3 > batchTriangles.length || this.vertexIndex + 18 > batchVertices.length) {
                this.flush();
                java.util.Arrays.fill(batchIndexOf, 0, polygonVertexCount, -1);
            }
            for (int corner = 0; corner < 3; ++corner) {
                int vertex = polygonTriangles[i + corner];
                int batchIndex = batchIndexOf[vertex];
                if (batchIndex == -1) {
                    batchIndex = this.vertexIndex / 6;
                    RigMath.copyArray(polygonVertices, verticesOffset + vertex * 6, batchVertices, this.vertexIndex, 6);
                    this.vertexIndex += 6;
                    batchIndexOf[vertex] = batchIndex;
                }
                batchTriangles[this.triangleIndex++] = (short)batchIndex;
            }
        }
    }

    @Override
    public void draw(Texture texture, float[] spriteVertices, int offset, int count) {
        if (!this.drawing) {
            throw new IllegalStateException("begin must be called before draw.");
        }
        short[] batchTriangles = this.triangles;
        float[] batchVertices = this.vertices;
        int triCount = count / 20 * 6;
        if (texture != this.lastTexture) {
            this.switchTexture(texture);
        } else if (this.triangleIndex + triCount > batchTriangles.length || this.vertexIndex + count / 5 * 6 > batchVertices.length) {
            this.flush();
        }
        int triIdx = this.triangleIndex;
        short vertex = (short)(this.vertexIndex / 6);
        for (int triEnd = triIdx + triCount; triIdx < triEnd; triIdx += 6, vertex += 4) {
            batchTriangles[triIdx] = vertex;
            batchTriangles[triIdx + 1] = (short)(vertex + 1);
            batchTriangles[triIdx + 2] = (short)(vertex + 2);
            batchTriangles[triIdx + 3] = (short)(vertex + 2);
            batchTriangles[triIdx + 4] = (short)(vertex + 3);
            batchTriangles[triIdx + 5] = vertex;
        }
        this.triangleIndex = triIdx;
        int vertIdx = this.vertexIndex;
        for (int i = offset, end = offset + count; i < end; i += 5) {
            batchVertices[vertIdx++] = spriteVertices[i];
            batchVertices[vertIdx++] = spriteVertices[i + 1];
            batchVertices[vertIdx++] = spriteVertices[i + 2];
            batchVertices[vertIdx++] = 0.0f;
            batchVertices[vertIdx++] = spriteVertices[i + 3];
            batchVertices[vertIdx++] = spriteVertices[i + 4];
        }
        this.vertexIndex = vertIdx;
    }

    @Override
    public void draw(TextureRegion textureRegion, float x, float y) {
        this.draw(textureRegion, x, y, textureRegion.getRegionWidth(), textureRegion.getRegionHeight());
    }

    @Override
    public void draw(TextureRegion textureRegion, float x, float y, float width, float height) {
        if (!this.drawing) {
            throw new IllegalStateException("begin must be called before draw.");
        }
        short[] batchTriangles = this.triangles;
        float[] batchVertices = this.vertices;
        Texture texture = textureRegion.getTexture();
        if (texture != this.lastTexture) {
            this.switchTexture(texture);
        } else if (this.triangleIndex + 6 > batchTriangles.length || this.vertexIndex + 24 > batchVertices.length) {
            this.flush();
        }
        int triIdx = this.triangleIndex;
        int firstVertex = this.vertexIndex / 6;
        batchTriangles[triIdx++] = (short)firstVertex;
        batchTriangles[triIdx++] = (short)(firstVertex + 1);
        batchTriangles[triIdx++] = (short)(firstVertex + 2);
        batchTriangles[triIdx++] = (short)(firstVertex + 2);
        batchTriangles[triIdx++] = (short)(firstVertex + 3);
        batchTriangles[triIdx++] = (short)firstVertex;
        this.triangleIndex = triIdx;
        float fx2 = x + width;
        float fy2 = y + height;
        float u = textureRegion.getU();
        float v = textureRegion.getV2();
        float u2 = textureRegion.getU2();
        float v2 = textureRegion.getV();
        float lightColor = this.lightPacked;
        float darkColor = this.darkPacked;
        int vertIdx = this.vertexIndex;
        batchVertices[vertIdx++] = x;
        batchVertices[vertIdx++] = y;
        batchVertices[vertIdx++] = lightColor;
        batchVertices[vertIdx++] = darkColor;
        batchVertices[vertIdx++] = u;
        batchVertices[vertIdx++] = v;
        batchVertices[vertIdx++] = x;
        batchVertices[vertIdx++] = fy2;
        batchVertices[vertIdx++] = lightColor;
        batchVertices[vertIdx++] = darkColor;
        batchVertices[vertIdx++] = u;
        batchVertices[vertIdx++] = v2;
        batchVertices[vertIdx++] = fx2;
        batchVertices[vertIdx++] = fy2;
        batchVertices[vertIdx++] = lightColor;
        batchVertices[vertIdx++] = darkColor;
        batchVertices[vertIdx++] = u2;
        batchVertices[vertIdx++] = v2;
        batchVertices[vertIdx++] = fx2;
        batchVertices[vertIdx++] = y;
        batchVertices[vertIdx++] = lightColor;
        batchVertices[vertIdx++] = darkColor;
        batchVertices[vertIdx++] = u2;
        batchVertices[vertIdx++] = v;
        this.vertexIndex = vertIdx;
    }

    @Override
    public void draw(TextureRegion textureRegion, float x, float y, float origX, float origY, float regWidth, float regHeight, float scaleX, float scaleY, float rotation) {
        if (!this.drawing) {
            throw new IllegalStateException("begin must be called before draw.");
        }
        short[] batchTriangles = this.triangles;
        float[] batchVertices = this.vertices;
        Texture texture = textureRegion.getTexture();
        if (texture != this.lastTexture) {
            this.switchTexture(texture);
        } else if (this.triangleIndex + 6 > batchTriangles.length || this.vertexIndex + 24 > batchVertices.length) {
            this.flush();
        }
        int triIdx = this.triangleIndex;
        int firstVertex = this.vertexIndex / 6;
        batchTriangles[triIdx++] = (short)firstVertex;
        batchTriangles[triIdx++] = (short)(firstVertex + 1);
        batchTriangles[triIdx++] = (short)(firstVertex + 2);
        batchTriangles[triIdx++] = (short)(firstVertex + 2);
        batchTriangles[triIdx++] = (short)(firstVertex + 3);
        batchTriangles[triIdx++] = (short)firstVertex;
        this.triangleIndex = triIdx;
        float worldOriginX = x + origX;
        float worldOriginY = y + origY;
        float fx = -origX;
        float fy = -origY;
        float fx2 = regWidth - origX;
        float fy2 = regHeight - origY;
        if (scaleX != 1.0f || scaleY != 1.0f) {
            fx *= scaleX;
            fy *= scaleY;
            fx2 *= scaleX;
            fy2 *= scaleY;
        }
        float x1;
        float y1;
        float x2;
        float y2;
        float x3;
        float y3;
        float x4;
        float y4;
        if (rotation != 0.0f) {
            float cos = (float)Math.cos(rotation * MathUtils.degreesToRadians);
            float sin = (float)Math.sin(rotation * MathUtils.degreesToRadians);
            x1 = cos * fx - sin * fy;
            y1 = sin * fx + cos * fy;
            x2 = cos * fx - sin * fy2;
            y2 = sin * fx + cos * fy2;
            x3 = cos * fx2 - sin * fy2;
            y3 = sin * fx2 + cos * fy2;
            x4 = x1 + (x3 - x2);
            y4 = y3 - (y2 - y1);
        } else {
            x1 = fx;
            y1 = fy;
            x2 = fx;
            y2 = fy2;
            x3 = fx2;
            y3 = fy2;
            x4 = fx2;
            y4 = fy;
        }
        x1 += worldOriginX;
        y1 += worldOriginY;
        x2 += worldOriginX;
        y2 += worldOriginY;
        x3 += worldOriginX;
        y3 += worldOriginY;
        x4 += worldOriginX;
        y4 += worldOriginY;
        float u = textureRegion.getU();
        float v = textureRegion.getV2();
        float u2 = textureRegion.getU2();
        float v2 = textureRegion.getV();
        float lightColor = this.lightPacked;
        float darkColor = this.darkPacked;
        int vertIdx = this.vertexIndex;
        batchVertices[vertIdx++] = x1;
        batchVertices[vertIdx++] = y1;
        batchVertices[vertIdx++] = lightColor;
        batchVertices[vertIdx++] = darkColor;
        batchVertices[vertIdx++] = u;
        batchVertices[vertIdx++] = v;
        batchVertices[vertIdx++] = x2;
        batchVertices[vertIdx++] = y2;
        batchVertices[vertIdx++] = lightColor;
        batchVertices[vertIdx++] = darkColor;
        batchVertices[vertIdx++] = u;
        batchVertices[vertIdx++] = v2;
        batchVertices[vertIdx++] = x3;
        batchVertices[vertIdx++] = y3;
        batchVertices[vertIdx++] = lightColor;
        batchVertices[vertIdx++] = darkColor;
        batchVertices[vertIdx++] = u2;
        batchVertices[vertIdx++] = v2;
        batchVertices[vertIdx++] = x4;
        batchVertices[vertIdx++] = y4;
        batchVertices[vertIdx++] = lightColor;
        batchVertices[vertIdx++] = darkColor;
        batchVertices[vertIdx++] = u2;
        batchVertices[vertIdx++] = v;
        this.vertexIndex = vertIdx;
    }

    @Override
    public void flush() {
        if (this.vertexIndex == 0) {
            return;
        }
        ++this.renderCalls;
        this.lastTexture.bind();
        Mesh batchMesh = this.mesh;
        batchMesh.setVertices(this.vertices, 0, this.vertexIndex);
        batchMesh.setIndices(this.triangles, 0, this.triangleIndex);
        Gdx.gl.glEnable(GL20.GL_BLEND);
        if (this.blendSrcFunc != -1) {
            Gdx.gl.glBlendFuncSeparate(this.blendSrcFunc, this.blendDstFunc, this.blendSrcFuncAlpha, this.blendDstFuncAlpha);
        }
        batchMesh.render(this.shader, GL20.GL_TRIANGLES, 0, this.triangleIndex);
        this.vertexIndex = 0;
        this.triangleIndex = 0;
    }

    @Override
    public void dispose() {
        this.mesh.dispose();
        this.shader.dispose();
    }

    @Override
    public Matrix4 getProjectionMatrix() {
        return this.projectionMatrix;
    }

    @Override
    public Matrix4 getTransformMatrix() {
        return this.transformMatrix;
    }

    @Override
    public void setProjectionMatrix(Matrix4 projection) {
        if (this.drawing) {
            this.flush();
        }
        this.projectionMatrix.set(projection);
        if (this.drawing) {
            this.setupMatrices();
        }
    }

    @Override
    public void setTransformMatrix(Matrix4 transform) {
        if (this.drawing) {
            this.flush();
        }
        this.transformMatrix.set(transform);
        if (this.drawing) {
            this.setupMatrices();
        }
    }

    public void setPremultipliedAlpha(boolean isPremultiplied) {
        if (this.premultipliedAlpha == isPremultiplied) {
            return;
        }
        if (this.drawing) {
            this.flush();
        }
        this.premultipliedAlpha = isPremultiplied;
        if (this.drawing) {
            this.setupMatrices();
        }
    }

    private void setupMatrices() {
        this.combinedMatrix.set(this.projectionMatrix).mul(this.transformMatrix);
        this.shader.setUniformf("u_pma", this.premultipliedAlpha ? 1.0f : 0.0f);
        this.shader.setUniformMatrix("u_projTrans", this.combinedMatrix, false);
        this.shader.setUniformi("u_texture", 0);
    }

    private void switchTexture(Texture texture) {
        this.flush();
        this.lastTexture = texture;
        this.invTexWidth = 1.0f / texture.getWidth();
        this.invTexHeight = 1.0f / texture.getHeight();
    }

    @Override
    public void setShader(ShaderProgram shaderProgram) {
        if (this.shader == shaderProgram) {
            return;
        }
        if (this.drawing) {
            this.flush();
        }
        this.shader = shaderProgram == null ? this.defaultShader : shaderProgram;
        if (this.drawing) {
            this.shader.bind();
            this.setupMatrices();
        }
    }

    public boolean isBlendingEnabled() {
        return !this.blendingDisabled;
    }

    @Override
    public void setBlendFunction(int srcFunc, int dstFunc) {
        this.setBlendFunctionSeparate(srcFunc, dstFunc, srcFunc, dstFunc);
    }

    @Override
    public void setBlendFunctionSeparate(int srcFuncColor, int dstFuncColor, int srcFuncAlpha, int dstFuncAlpha) {
        if (this.blendSrcFunc == srcFuncColor && this.blendDstFunc == dstFuncColor && this.blendSrcFuncAlpha == srcFuncAlpha && this.blendDstFuncAlpha == dstFuncAlpha) {
            return;
        }
        this.flush();
        this.blendSrcFunc = srcFuncColor;
        this.blendDstFunc = dstFuncColor;
        this.blendSrcFuncAlpha = srcFuncAlpha;
        this.blendDstFuncAlpha = dstFuncAlpha;
    }

    @Override
    public int getBlendSrcFunc() {
        return this.blendSrcFunc;
    }

    @Override
    public int getBlendDstFunc() {
        return this.blendDstFunc;
    }

    @Override
    public int getBlendSrcFuncAlpha() {
        return this.blendSrcFuncAlpha;
    }

    @Override
    public int getBlendDstFuncAlpha() {
        return this.blendDstFuncAlpha;
    }

    @Override
    public void disableBlending() {
        if (this.blendingDisabled) {
            return;
        }
        this.flush();
        this.blendingDisabled = true;
    }

    @Override
    public void draw(Texture texture, float x, float y) {
        throw new UnsupportedOperationException("Batch.draw is not supported by the RigFlow backend");
    }

    @Override
    public void draw(TextureRegion region, float width, float height, Affine2 transform) {
        throw new UnsupportedOperationException("Batch.draw is not supported by the RigFlow backend");
    }

    @Override
    public void draw(Texture texture, float x, float y, int srcX, int srcY, int srcWidth, int srcHeight) {
        throw new UnsupportedOperationException("Batch.draw is not supported by the RigFlow backend");
    }

    @Override
    public void draw(TextureRegion region, float x, float y, float originX, float originY, float width, float height, float scaleX, float scaleY, float rotation, boolean clockwise) {
        throw new UnsupportedOperationException("Batch.draw is not supported by the RigFlow backend");
    }

    @Override
    public void draw(Texture texture, float x, float y, float width, float height, int srcX, int srcY, int srcWidth, int srcHeight, boolean flipX, boolean flipY) {
        throw new UnsupportedOperationException("Batch.draw is not supported by the RigFlow backend");
    }

    @Override
    public void draw(Texture texture, float x, float y, float originX, float originY, float width, float height, float scaleX, float scaleY, float rotation, int srcX, int srcY, int srcWidth, int srcHeight, boolean flipX, boolean flipY) {
        throw new UnsupportedOperationException("Batch.draw is not supported by the RigFlow backend");
    }

    @Override
    public void enableBlending() {
        if (!this.blendingDisabled) {
            return;
        }
        this.flush();
        this.blendingDisabled = false;
    }

    @Override
    public ShaderProgram getShader() {
        return this.shader;
    }

    @Override
    public boolean isDrawing() {
        return this.drawing;
    }

    @Override
    public void setPackedColor(float packedColor) {
        Color.abgr8888ToColor(this.light, packedColor);
        this.lightPacked = packedColor;
    }
}
