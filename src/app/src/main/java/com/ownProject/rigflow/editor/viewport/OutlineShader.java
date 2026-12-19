package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class OutlineShader {
    public boolean isCompiled;
    public final ShaderProgram solidShader;
    public final ShaderProgram thresholdShader;
    public final ShaderProgram outlineEdgeShader;
    public final DesaturateShaderProgram desaturateShader;

    public OutlineShader() {
        String solidVertexSource = "attribute vec4 a_position;attribute vec2 a_texCoord0;uniform mat4 u_projTrans;varying vec2 v_texCoords;void main() {v_texCoords = a_texCoord0;gl_Position = u_projTrans * a_position;}";
        String solidFragmentSource = "varying vec2 v_texCoords;uniform float u_pma;uniform sampler2D u_texture;uniform vec4 u_color;void main() {float a = texture2D(u_texture, v_texCoords).a;if (a <= 0.01) discard;else gl_FragColor = u_color * a * u_pma;}";
        ShaderProgram solidProgram = new ShaderProgram(solidVertexSource, solidFragmentSource);
        if (!solidProgram.isCompiled()) {
            EditorGlobals.logError("Unable to compile shader: " + solidProgram.getLog(), new RuntimeException());
            solidProgram = null;
        }
        this.solidShader = solidProgram;
        String thresholdVertexSource = "attribute vec4 a_position;attribute vec2 a_texCoord0;uniform mat4 u_projTrans;varying vec2 v_texCoords;void main() {v_texCoords = a_texCoord0;gl_Position = u_projTrans * a_position;}";
        String thresholdFragmentSource = "varying vec2 v_texCoords;uniform float u_pma;uniform sampler2D u_texture;uniform vec2 u_textureSize;uniform float u_threshold;void main() {float a = texture2D(u_texture, v_texCoords).a * u_pma;float x = 1.0 / u_textureSize.x;float y = 1.0 / u_textureSize.y;a += texture2D(u_texture, v_texCoords + vec2(-x, y)).a;a += texture2D(u_texture, v_texCoords + vec2(x, -y)).a;a += texture2D(u_texture, v_texCoords + vec2(x, y)).a;a += texture2D(u_texture, v_texCoords + vec2(-x, -y)).a;x *= 2.0;y *= 2.0;a += texture2D(u_texture, v_texCoords + vec2(-x, 0)).a;a += texture2D(u_texture, v_texCoords + vec2(x, 0)).a;a += texture2D(u_texture, v_texCoords + vec2(0, y)).a;a += texture2D(u_texture, v_texCoords + vec2(0, -y)).a;a /= 9.0;if (a <= u_threshold) discard;else gl_FragColor = vec4(1, 1, 1, 1);}";
        ShaderProgram thresholdProgram = new ShaderProgram(thresholdVertexSource, thresholdFragmentSource);
        if (!thresholdProgram.isCompiled()) {
            EditorGlobals.logError("Unable to compile shader: " + thresholdProgram.getLog(), new RuntimeException());
            thresholdProgram = null;
        }
        this.thresholdShader = thresholdProgram;
        String outlineVertexSource = "attribute vec4 a_position;attribute vec2 a_texCoord0;uniform mat4 u_projTrans;varying vec2 v_texCoords;void main() {v_texCoords = a_texCoord0;gl_Position = u_projTrans * a_position;}";
        String outlineFragmentSource = "varying vec2 v_texCoords;uniform float u_pma;uniform sampler2D u_texture;uniform vec2 u_textureSize;uniform vec4 u_color;uniform float u_thickness;void main() {float d = u_thickness;float a = texture2D(u_texture, v_texCoords).a * u_pma;float x = d / u_textureSize.x;float y = d / u_textureSize.y;a += texture2D(u_texture, v_texCoords + vec2(-x, y)).a;a += texture2D(u_texture, v_texCoords + vec2(x, -y)).a;a += texture2D(u_texture, v_texCoords + vec2(x, y)).a;a += texture2D(u_texture, v_texCoords + vec2(-x, -y)).a;if (d > 0.2) {;\tx *= 2.0;\ty *= 2.0;   a += texture2D(u_texture, v_texCoords + vec2(-x, 0)).a;   a += texture2D(u_texture, v_texCoords + vec2(x, 0)).a;   a += texture2D(u_texture, v_texCoords + vec2(0, y)).a;   a += texture2D(u_texture, v_texCoords + vec2(0, -y)).a;   a /= 9.0;} else   a /= 5.0;if (a > 0.1 && a <= 0.7)  gl_FragColor = u_color * vec4(1, 1, 1, 1.0 - abs(a - 0.1 - 0.3) / 0.3);else  discard;}";
        ShaderProgram outlineProgram = new ShaderProgram(outlineVertexSource, outlineFragmentSource);
        if (!outlineProgram.isCompiled()) {
            EditorGlobals.logError("Unable to compile shader: " + outlineProgram.getLog(), new RuntimeException());
            outlineProgram = null;
        }
        this.outlineEdgeShader = outlineProgram;
        String desaturateVertexSource = "attribute vec4 a_position;\nattribute vec4 a_color;\nattribute vec2 a_texCoord0;\nuniform mat4 u_projTrans;\nvarying vec4 v_color;\nvarying vec2 v_texCoords;\n\nvoid main()\n{\n   v_color = a_color;\n   v_color.a = v_color.a * (255.0/254.0);\n   v_texCoords = a_texCoord0;\n   gl_Position =  u_projTrans * a_position;\n}\n";
        String desaturateFragmentSource = "#ifdef GL_ES\n#define LOWP lowp\nprecision mediump float;\n#else\n#define LOWP \n#endif\nconst vec3 coef = vec3(0.3, 0.59, 0.11);\nvarying LOWP vec4 v_color;\nvarying vec2 v_texCoords;\nuniform sampler2D u_texture;\nuniform float u_desat;\nvoid main()\n{\n  vec4 color = v_color * texture2D(u_texture, v_texCoords);\n  vec3 gray = vec3(dot(vec3(color), coef));\n  gl_FragColor = vec4(mix(color.rgb, gray, u_desat), color.a);\n}";
        DesaturateShaderProgram desaturateProgram = new DesaturateShaderProgram(desaturateVertexSource, desaturateFragmentSource);
        if (!desaturateProgram.isCompiled()) {
            EditorGlobals.logError("Unable to compile shader: " + desaturateProgram.getLog(), new RuntimeException());
            desaturateProgram = null;
        }
        this.desaturateShader = desaturateProgram;
        this.isCompiled = this.solidShader != null && this.outlineEdgeShader != null && this.thresholdShader != null && this.desaturateShader != null;
    }
}

