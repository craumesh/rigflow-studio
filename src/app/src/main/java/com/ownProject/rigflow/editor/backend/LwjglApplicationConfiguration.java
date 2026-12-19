package com.ownProject.rigflow.editor.backend;

import com.badlogic.gdx.graphics.Color;

public final class LwjglApplicationConfiguration {
    public int redBits = 8;
    public int greenBits = 8;
    public int blueBits = 8;
    public int alphaBits = 8;
    public int depth = 16;
    public int stencil = 0;
    public int samples = 0;
    public int width = 640;
    public int height = 480;
    public int x = -1;
    public int y = -1;
    public boolean fullscreen = false;
    public boolean vSyncEnabled = true;
    public String title;
    public boolean resizable = true;
    /** Creates the window without OS decorations (the editor draws its own title bar). */
    public boolean undecorated = false;
    public Color initialBackgroundColor = Color.BLACK;
    public int foregroundFPS = 60;
    public int backgroundFPS = 60;
    public boolean allowSoftwareMode = false;
}
