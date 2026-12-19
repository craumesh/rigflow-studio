package com.ownProject.rigflow.editor.backend;
import com.badlogic.gdx.Graphics.DisplayMode;

final class LwjglDisplayMode extends DisplayMode {
    /** GLFW monitor this mode belongs to. */
    final long monitor;

    public LwjglDisplayMode(int width, int height, int refreshRate, int bitsPerPixel, long monitor) {
        super(width, height, refreshRate, bitsPerPixel);
        this.monitor = monitor;
    }
}
