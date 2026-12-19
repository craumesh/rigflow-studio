package com.ownProject.rigflow.editor.viewport;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;

public final class DesaturateShaderProgram extends ShaderProgram {
    public DesaturateShaderProgram(String vertexShader, String fragmentShader) {
        super(vertexShader, fragmentShader);
    }
}
