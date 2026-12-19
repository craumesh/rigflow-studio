package com.ownProject.rigflow.editor.backend;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Graphics;
import com.badlogic.gdx.Graphics.DisplayMode;
import com.badlogic.gdx.Graphics.GraphicsType;
import com.badlogic.gdx.graphics.Cursor;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.GL31;
import com.badlogic.gdx.graphics.GL32;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.glutils.GLVersion;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.GdxRuntimeException;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/** Graphics on a GLFW window. Sizes are in framebuffer pixels, as the editor expects. */
public class LwjglGraphics implements Graphics {
    static Array<String> extensions;
    static GLVersion glVersion;
    GL20 gdxGL20;
    long frameId = -1L;
    float deltaTime = 0.0f;
    long frameStart = 0L;
    int frames = 0;
    int fps;
    long lastTime = System.nanoTime();
    boolean vsync = false;
    LwjglApplicationConfiguration config;
    private BufferFormat bufferFormat = new BufferFormat(8, 8, 8, 8, 16, 8, 0, false);
    private volatile boolean isContinuous = true;
    private volatile boolean isRenderingRequested = false;
    private volatile boolean isDirty = false;

    long window;
    private int framebufferWidth = 1;
    private int framebufferHeight = 1;
    private int windowWidth = 1;
    private int windowHeight = 1;

    LwjglGraphics(LwjglApplicationConfiguration configuration) {
        this.config = configuration;
    }

    @Override
    public final int getHeight() {
        return Math.max(1, this.framebufferHeight);
    }

    @Override
    public final int getWidth() {
        return Math.max(1, this.framebufferWidth);
    }

    /** Framebuffer pixels per window coordinate (1 on Windows; 2 on Retina displays). */
    public final float getPixelScale() {
        return this.windowWidth > 0 ? (float)this.framebufferWidth / (float)this.windowWidth : 1.0f;
    }

    public final long getWindowHandle() {
        return this.window;
    }

    @Override
    public final int getBackBufferWidth() {
        return this.getWidth();
    }

    @Override
    public final int getBackBufferHeight() {
        return this.getHeight();
    }

    @Override
    public final long getFrameId() {
        return this.frameId;
    }

    @Override
    public final float getDeltaTime() {
        return this.deltaTime;
    }

    @Override
    public final GraphicsType getType() {
        return GraphicsType.LWJGL;
    }

    @Override
    public final GL20 getGL20() {
        return this.gdxGL20;
    }

    @Override
    public final boolean isGL30Available() {
        return false;
    }

    @Override
    public final int getFramesPerSecond() {
        return this.fps;
    }

    /** Re-reads the window and framebuffer size. Returns true when the framebuffer size changed. */
    final boolean updateSize() {
        int[] w = new int[1], h = new int[1];
        GLFW.glfwGetFramebufferSize(this.window, w, h);
        boolean changed = w[0] != this.framebufferWidth || h[0] != this.framebufferHeight;
        this.framebufferWidth = w[0];
        this.framebufferHeight = h[0];
        GLFW.glfwGetWindowSize(this.window, w, h);
        this.windowWidth = w[0];
        this.windowHeight = h[0];
        return changed;
    }

    static void extractExtensions() {
        extensions = new Array<>();
        if (glVersion.isVersionEqualToOrHigher(3, 2)) {
            int extensionCount = GL11.glGetInteger(GL30.GL_NUM_EXTENSIONS);
            for (int j = 0; j < extensionCount; ++j) {
                extensions.add(GL30.glGetStringi(GL11.GL_EXTENSIONS, j));
            }
        } else {
            extensions.addAll(GL11.glGetString(GL11.GL_EXTENSIONS).split(" "));
        }
    }

    /**
     * Creates the (hidden) window and its OpenGL context and makes the context current. Tries the
     * configured pixel format first, then the same fallbacks LWJGL 2 used: no alpha with a 16-bit depth
     * and 8-bit stencil buffer, and finally the driver defaults.
     */
    final void createWindow() {
        LwjglApplicationConfiguration c = this.config;
        this.window = this.tryCreateWindow(c.redBits, c.greenBits, c.blueBits, c.alphaBits, c.depth, c.stencil, c.samples);
        this.bufferFormat = new BufferFormat(c.redBits, c.greenBits, c.blueBits, c.alphaBits, c.depth, c.stencil, c.samples, false);
        if (this.window == 0) {
            this.window = this.tryCreateWindow(8, 8, 8, 0, 16, 8, 0);
            this.bufferFormat = new BufferFormat(8, 8, 8, 0, 16, 8, 0, false);
        }
        if (this.window == 0) {
            this.window = this.tryCreateWindow(GLFW.GLFW_DONT_CARE, GLFW.GLFW_DONT_CARE, GLFW.GLFW_DONT_CARE, 0, 8, 0, 0);
            this.bufferFormat = new BufferFormat(8, 8, 8, 0, 8, 0, 0, false);
        }
        if (this.window == 0) {
            throw new GdxRuntimeException("OpenGL is not supported by the video driver.");
        }
        GLFW.glfwMakeContextCurrent(this.window);
        GL.createCapabilities();
        GLFW.glfwSwapInterval(this.vsync ? 1 : 0);
        GLFW.glfwSetWindowRefreshCallback(this.window, handle -> this.isDirty = true);
        this.updateSize();
    }

    private long tryCreateWindow(int r, int g, int b, int a, int depth, int stencil, int samples) {
        GLFW.glfwDefaultWindowHints();
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_RESIZABLE, this.config.resizable ? GLFW.GLFW_TRUE : GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_DECORATED, this.config.undecorated ? GLFW.GLFW_FALSE : GLFW.GLFW_TRUE);
        GLFW.glfwWindowHint(GLFW.GLFW_RED_BITS, r);
        GLFW.glfwWindowHint(GLFW.GLFW_GREEN_BITS, g);
        GLFW.glfwWindowHint(GLFW.GLFW_BLUE_BITS, b);
        GLFW.glfwWindowHint(GLFW.GLFW_ALPHA_BITS, a);
        GLFW.glfwWindowHint(GLFW.GLFW_DEPTH_BITS, depth);
        GLFW.glfwWindowHint(GLFW.GLFW_STENCIL_BITS, stencil);
        GLFW.glfwWindowHint(GLFW.GLFW_SAMPLES, samples);
        String title = this.config.title == null ? "" : this.config.title;
        return GLFW.glfwCreateWindow(Math.max(1, this.config.width), Math.max(1, this.config.height), title, 0L, 0L);
    }

    public boolean setFullscreenMode(DisplayMode displayMode) {
        LwjglDisplayMode mode = (LwjglDisplayMode)displayMode;
        GLFW.glfwSetWindowMonitor(this.window, mode.monitor, 0, 0, mode.width, mode.height, mode.refreshRate);
        this.config.width = mode.width;
        this.config.height = mode.height;
        this.afterModeChange();
        return true;
    }

    public final boolean setWindowedMode(int width, int height) {
        if (this.getWidth() == width && this.getHeight() == height && GLFW.glfwGetWindowMonitor(this.window) == 0L) {
            return true;
        }
        int[] x = new int[1], y = new int[1];
        GLFW.glfwGetWindowPos(this.window, x, y);
        GLFW.glfwSetWindowMonitor(this.window, 0L, x[0], y[0], width, height, GLFW.GLFW_DONT_CARE);
        this.config.width = width;
        this.config.height = height;
        this.afterModeChange();
        return true;
    }

    private void afterModeChange() {
        this.updateSize();
        if (Gdx.gl != null) {
            Gdx.gl.glViewport(0, 0, this.getWidth(), this.getHeight());
        }
    }

    public final DisplayMode[] getDisplayModes() {
        long monitor = GLFW.glfwGetPrimaryMonitor();
        GLFWVidMode.Buffer modes = GLFW.glfwGetVideoModes(monitor);
        if (modes == null) {
            throw new GdxRuntimeException("Couldn't fetch available display modes");
        }
        DisplayMode[] result = new DisplayMode[modes.limit()];
        for (int i = 0; i < result.length; ++i) {
            GLFWVidMode mode = modes.get(i);
            result[i] = new LwjglDisplayMode(mode.width(), mode.height(), mode.refreshRate(), mode.redBits() + mode.greenBits() + mode.blueBits(), monitor);
        }
        return result;
    }

    @Override
    public void setTitle(String title) {
        if (this.window != 0) {
            GLFW.glfwSetWindowTitle(this.window, title);
        }
    }

    @Override
    public final boolean supportsExtension(String extension) {
        return extensions.contains(extension, false);
    }

    @Override
    public final void setContinuousRendering(boolean continuous) {
        this.isContinuous = continuous;
    }

    @Override
    public final void requestRendering() {
        synchronized (this) {
            this.isRenderingRequested = true;
        }
    }

    public final boolean shouldRender() {
        synchronized (this) {
            boolean renderingRequested = this.isRenderingRequested || this.isDirty;
            this.isRenderingRequested = false;
            this.isDirty = false;
            return renderingRequested || this.isContinuous;
        }
    }

    @Override
    public float getBackBufferScale() {
        throw new UnsupportedOperationException("Graphics.getBackBufferScale is not supported by the RigFlow backend");
    }

    @Override
    public Graphics.BufferFormat getBufferFormat() {
        return this.bufferFormat;
    }

    @Override
    public float getDensity() {
        throw new UnsupportedOperationException("Graphics.getDensity is not supported by the RigFlow backend");
    }

    @Override
    public Graphics.DisplayMode getDisplayMode() {
        throw new UnsupportedOperationException("Graphics.getDisplayMode is not supported by the RigFlow backend");
    }

    @Override
    public Graphics.DisplayMode getDisplayMode(Graphics.Monitor monitor) {
        throw new UnsupportedOperationException("Graphics.getDisplayMode is not supported by the RigFlow backend");
    }

    @Override
    public Graphics.DisplayMode[] getDisplayModes(Graphics.Monitor monitor) {
        throw new UnsupportedOperationException("Graphics.getDisplayModes is not supported by the RigFlow backend");
    }

    @Override
    public com.badlogic.gdx.graphics.GL30 getGL30() {
        return null;
    }

    @Override
    public GL31 getGL31() {
        return null;
    }

    @Override
    public GL32 getGL32() {
        return null;
    }

    @Override
    public GLVersion getGLVersion() {
        return glVersion;
    }

    @Override
    public Graphics.Monitor getMonitor() {
        throw new UnsupportedOperationException("Graphics.getMonitor is not supported by the RigFlow backend");
    }

    @Override
    public Graphics.Monitor[] getMonitors() {
        throw new UnsupportedOperationException("Graphics.getMonitors is not supported by the RigFlow backend");
    }

    @Override
    public float getPpcX() {
        throw new UnsupportedOperationException("Graphics.getPpcX is not supported by the RigFlow backend");
    }

    @Override
    public float getPpcY() {
        throw new UnsupportedOperationException("Graphics.getPpcY is not supported by the RigFlow backend");
    }

    @Override
    public float getPpiX() {
        throw new UnsupportedOperationException("Graphics.getPpiX is not supported by the RigFlow backend");
    }

    @Override
    public float getPpiY() {
        throw new UnsupportedOperationException("Graphics.getPpiY is not supported by the RigFlow backend");
    }

    @Override
    public Graphics.Monitor getPrimaryMonitor() {
        throw new UnsupportedOperationException("Graphics.getPrimaryMonitor is not supported by the RigFlow backend");
    }

    @Override
    public float getRawDeltaTime() {
        return this.deltaTime;
    }

    @Override
    public int getSafeInsetBottom() {
        throw new UnsupportedOperationException("Graphics.getSafeInsetBottom is not supported by the RigFlow backend");
    }

    @Override
    public int getSafeInsetLeft() {
        throw new UnsupportedOperationException("Graphics.getSafeInsetLeft is not supported by the RigFlow backend");
    }

    @Override
    public int getSafeInsetRight() {
        throw new UnsupportedOperationException("Graphics.getSafeInsetRight is not supported by the RigFlow backend");
    }

    @Override
    public int getSafeInsetTop() {
        throw new UnsupportedOperationException("Graphics.getSafeInsetTop is not supported by the RigFlow backend");
    }

    @Override
    public boolean isContinuousRendering() {
        throw new UnsupportedOperationException("Graphics.isContinuousRendering is not supported by the RigFlow backend");
    }

    @Override
    public boolean isFullscreen() {
        throw new UnsupportedOperationException("Graphics.isFullscreen is not supported by the RigFlow backend");
    }

    @Override
    public boolean isGL31Available() {
        return false;
    }

    @Override
    public boolean isGL32Available() {
        return false;
    }

    @Override
    public Cursor newCursor(Pixmap pixmap, int xHotspot, int yHotspot) {
        throw new UnsupportedOperationException("Graphics.newCursor is not supported by the RigFlow backend");
    }

    @Override
    public void setCursor(Cursor cursor) {
        throw new UnsupportedOperationException("Graphics.setCursor is not supported by the RigFlow backend");
    }

    @Override
    public void setForegroundFPS(int fps) {
        throw new UnsupportedOperationException("Graphics.setForegroundFPS is not supported by the RigFlow backend");
    }

    @Override
    public void setGL20(GL20 gl20) {
        throw new UnsupportedOperationException("Graphics.setGL20 is not supported by the RigFlow backend");
    }

    @Override
    public void setGL30(com.badlogic.gdx.graphics.GL30 gl30) {
        throw new UnsupportedOperationException("Graphics.setGL30 is not supported by the RigFlow backend");
    }

    @Override
    public void setGL31(GL31 gl31) {
        throw new UnsupportedOperationException("Graphics.setGL31 is not supported by the RigFlow backend");
    }

    @Override
    public void setGL32(GL32 gl32) {
        throw new UnsupportedOperationException("Graphics.setGL32 is not supported by the RigFlow backend");
    }

    @Override
    public void setResizable(boolean resizable) {
        throw new UnsupportedOperationException("Graphics.setResizable is not supported by the RigFlow backend");
    }

    @Override
    public void setSystemCursor(Cursor.SystemCursor systemCursor) {
        throw new UnsupportedOperationException("Graphics.setSystemCursor is not supported by the RigFlow backend");
    }

    @Override
    public void setUndecorated(boolean undecorated) {
        throw new UnsupportedOperationException("Graphics.setUndecorated is not supported by the RigFlow backend");
    }

    @Override
    public void setVSync(boolean vsync) {
        throw new UnsupportedOperationException("Graphics.setVSync is not supported by the RigFlow backend");
    }

    @Override
    public boolean supportsDisplayModeChange() {
        throw new UnsupportedOperationException("Graphics.supportsDisplayModeChange is not supported by the RigFlow backend");
    }
}
