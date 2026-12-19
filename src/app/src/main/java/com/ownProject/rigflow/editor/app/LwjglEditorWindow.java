package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.utils.Os;
import com.badlogic.gdx.utils.SharedLibraryLoader;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.Prefs;
import com.ownProject.rigflow.editor.PrefsPanes;
import com.ownProject.rigflow.editor.PrefsRecent;
import com.ownProject.rigflow.editor.backend.LwjglApplication;
import com.ownProject.rigflow.editor.backend.LwjglApplicationConfiguration;
import com.ownProject.rigflow.editor.backend.LwjglInput;
import com.ownProject.rigflow.editor.format.RfbFormat;
import com.ownProject.rigflow.editor.importer.ImportDataDialog;
import com.ownProject.rigflow.editor.project.UnsavedExitDialog;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.viewport.ViewportRenderer;
import java.awt.Dimension;
import java.awt.EventQueue;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.Insets;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.PointerInfo;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.Locale;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.JPopupMenu;
import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWDropCallback;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.opengl.GL11;

/**
 * The editor's main window on GLFW. The window has no OS decorations: the editor draws its own title
 * bar and implements moving, resizing, maximize and fullscreen itself (the window callbacks in the
 * constructor). Maximize and fullscreen use the same screen rectangles
 * as the former Swing frame, so window behavior and the saved window preferences are unchanged.
 */
public class LwjglEditorWindow extends EditorFrameBase implements EditorWindow {
    static final int STATE_NORMAL = 0;
    /** Bits of the former JFrame extended state: maximized both ways. */
    static final int STATE_MAXIMIZED_BOTH = 6;
    static final int STATE_ICONIFIED = 1;

    private InputProcessor inputProcessor;
    /** Resize/move drag mode of the custom border handling; 0 when not over a border. */
    public int intState;
    long currentCursor;
    volatile boolean visibleFlag;
    // Note: onWindowCreated() runs from the superclass constructor, before field initializers of this
    // class would run, so the fields it sets must not have initializers.
    /** Position (and size) to go back to when leaving maximized or fullscreen. */
    private Point normalLocation;
    private Dimension normalSize;
    /** STATE_NORMAL or STATE_MAXIMIZED_BOTH (maximized and fullscreen both use the latter). */
    private int windowState;
    /** The rectangle used for the current maximized/fullscreen state (the former maximized bounds). */
    private Rectangle maximizedBounds;
    private boolean alwaysOnTop;
    private GLFWDropCallback dropCallback;

    public static void run() {
        EditorBootstrap.initPreferences(EditorGlobals.editor);
        if (!EditorGlobals.editor.headlessFlag) {
            InstanceLockManager.acquire(EditorGlobals.commandLine.projectFile);
            if (!EditorGlobals.advancedPrefs.reuseInstance) {
                InstanceLockManager.release();
            }
        }
        try {
            LwjglApplication.initGlfw();
        }
        catch (Throwable e) {
            if (EditorGlobals.isLinux) {
                throw new RuntimeException("Error initializing the OpenGL display. Please note libxrandr is required, eg:\nsudo apt-get install x11-xserver-utils", e);
            }
            throw new RuntimeException("Error initializing the OpenGL display. Please check your video drivers.", e);
        }
        LwjglApplicationConfiguration config = new LwjglApplicationConfiguration();
        config.title = "Rigflow";
        config.width = Math.max(640, EditorGlobals.prefs.windowWidth);
        config.height = Math.max(480, EditorGlobals.prefs.windowHeight);
        config.initialBackgroundColor = ViewportRenderer.DEFAULT_BG_COLOR;
        config.stencil = 8;
        config.samples = EditorGlobals.advancedPrefs.msaa;
        config.allowSoftwareMode = true;
        config.vSyncEnabled = false;
        config.undecorated = true;
        GraphicsDevice[] screenDevices = GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices();
        GraphicsConfiguration graphicsConfiguration = EditorGlobals.prefs.monitor >= 0 && EditorGlobals.prefs.monitor < screenDevices.length ? screenDevices[EditorGlobals.prefs.monitor].getDefaultConfiguration() : null;
        new LwjglEditorWindow(EditorGlobals.editor, config);
    }

    private LwjglEditorWindow(ApplicationListener listener, LwjglApplicationConfiguration config) {
        super(listener, config);
        this.lwjglApplication.shouldCapturePostTraces = true;
        this.setHaltOnShutdown(false);
    }

    @Override
    public void show() {
        // GUI tests (./build.sh gui-test) run the real editor with its window hidden; rendering still happens.
        if (!EditorGlobals.editor.headlessFlag && !Boolean.getBoolean("rigflow.test.hiddenWindow")) {
            super.show();
        }
    }

    @Override
    public void hide() {
        int monitor = this.findDeviceIndexAt(this.getCenter());
        if (monitor != -1) {
            EditorGlobals.prefs.monitor = monitor;
            EditorGlobals.prefs.save();
        }
        if (!EditorGlobals.editor.headlessFlag) {
            GLFW.glfwHideWindow(this.window);
        }
    }

    @Override
    public final void onWindowCreated() {
        JPopupMenu.setDefaultLightWeightPopupEnabled(false);
        this.inputProcessor = new InputAdapter() {
            private int resizeBorderSize = 8;
            private int lastMouseX;
            private int lastMouseY;
            private boolean isDragging;
            private long lastClickTime;
            private int clickCount;

            @Override
            public boolean touchDown(int screenX, int screenY, int pointer, int button) {
                if (intState == 0) {
                    return false;
                }
                PointerInfo pointerInfo = MouseInfo.getPointerInfo();
                if (pointerInfo == null) {
                    return false;
                }
                Point location = pointerInfo.getLocation();
                this.lastMouseX = location.x;
                this.lastMouseY = location.y;
                this.isDragging = true;
                EditorGlobals.ui.resetStageInput();
                return true;
            }

            @Override
            public boolean touchUp(int screenX, int screenY, int pointer, int button) {
                Vector2 hitTarget = EditorGlobals.stage.screenToStageCoordinates(EditorGlobals.tempVec2(screenX, screenY));
                Actor actor = EditorGlobals.stage.hit(hitTarget.x, hitTarget.y, true);
                if (actor == EditorGlobals.ui.titleBarPanel && screenY < EditorGlobals.ui.titleBarPanel.getHeight() * EditorGlobals.editor.uiScale && (intState == 32 || (getExtendedState() & LwjglEditorWindow.STATE_MAXIMIZED_BOTH) == LwjglEditorWindow.STATE_MAXIMIZED_BOTH)) {
                    long now = System.nanoTime();
                    if (now - this.lastClickTime > 400000005L) {
                        this.clickCount = 0;
                    }
                    ++this.clickCount;
                    this.lastClickTime = now;
                    if (this.clickCount == 2) {
                        if ((getExtendedState() & LwjglEditorWindow.STATE_MAXIMIZED_BOTH) == LwjglEditorWindow.STATE_MAXIMIZED_BOTH) {
                            restore();
                        } else {
                            toggleMaximizeAt(screenX, screenY);
                        }
                        this.isDragging = false;
                        return false;
                    }
                } else {
                    this.clickCount = 0;
                }
                if (!this.isDragging) {
                    return false;
                }
                this.isDragging = false;
                Dimension dimension = getSize();
                EditorGlobals.prefs.windowWidth = dimension.width;
                EditorGlobals.prefs.windowHeight = dimension.height;
                EditorGlobals.prefs.windowMaximized = false;
                EditorGlobals.prefs.windowFullscreen = false;
                EditorGlobals.prefs.dialogX = -1;
                EditorGlobals.prefs.dialogY = -1;
                EditorGlobals.prefs.save();
                return true;
            }

            @Override
            public boolean touchDragged(int screenX, int screenY, int pointer) {
                if (!this.isDragging) {
                    return false;
                }
                PointerInfo pointerInfo = MouseInfo.getPointerInfo();
                if (pointerInfo == null) {
                    return false;
                }
                Point location = pointerInfo.getLocation();
                int deltaX = location.x - this.lastMouseX;
                int deltaY = location.y - this.lastMouseY;
                Dimension dimension = getSize();
                Point point = getLocation();
                if ((intState & 0x20) != 0) {
                    point.x += deltaX;
                    point.y += deltaY;
                }
                if ((intState & 8) != 0) {
                    if (dimension.width - deltaX < 640) {
                        deltaX = -(640 - dimension.width);
                    }
                    dimension.width -= deltaX;
                    point.x += deltaX;
                }
                if ((intState & 2) != 0) {
                    if (dimension.height - deltaY < 480) {
                        deltaY = -(480 - dimension.height);
                    }
                    dimension.height -= deltaY;
                    point.y += deltaY;
                }
                if ((intState & 0x10) != 0) {
                    if (dimension.width + deltaX < 640) {
                        deltaX = 640 - dimension.width;
                    }
                    dimension.width += deltaX;
                }
                if ((intState & 4) != 0) {
                    if (dimension.height + deltaY < 480) {
                        deltaY = 480 - dimension.height;
                    }
                    dimension.height += deltaY;
                }
                this.lastMouseX += deltaX;
                this.lastMouseY += deltaY;
                setBounds(point.x, point.y, dimension.width, dimension.height);
                return true;
            }

            @Override
            public boolean mouseMoved(int screenX, int screenY) {
                if (getExtendedState() != LwjglEditorWindow.STATE_NORMAL) {
                    return false;
                }
                intState = 0;
                int borderSize = getWidth();
                if (screenY >= 21 || screenX <= borderSize - 143 || screenX >= borderSize - 6) {
                    borderSize = this.resizeBorderSize;
                    if (screenX < borderSize) {
                        intState |= 8;
                    }
                    if (screenX > Gdx.graphics.getWidth() - borderSize) {
                        intState |= 0x10;
                    }
                    if (screenY < borderSize) {
                        intState |= 2;
                    }
                    if (screenY > Gdx.graphics.getHeight() - borderSize) {
                        intState |= 4;
                    }
                    if (intState != 0) {
                        borderSize += 25;
                    }
                    if (screenX < borderSize) {
                        intState |= 8;
                    }
                    if (screenX > Gdx.graphics.getWidth() - borderSize) {
                        intState |= 0x10;
                    }
                    if (screenY < borderSize) {
                        intState |= 2;
                    }
                    if (screenY > Gdx.graphics.getHeight() - borderSize) {
                        intState |= 4;
                    }
                }
                if (intState == 0 && screenY < EditorGlobals.ui.titleBarPanel.getHeight() * EditorGlobals.editor.uiScale) {
                    Vector2 stagePos = EditorGlobals.stage.screenToStageCoordinates(EditorGlobals.tempVec2(screenX, screenY));
                    Actor actor = EditorGlobals.stage.hit(stagePos.x, stagePos.y, true);
                    if (actor == EditorGlobals.ui.titleBarPanel) {
                        intState = 32;
                    }
                }
                EditorCursor editorCursor = EditorGlobals.editor.currentCursor;
                if ((intState & 8) != 0) {
                    editorCursor = (intState & 2) != 0 ? EditorCursor.nw : ((intState & 4) != 0 ? EditorCursor.sw : EditorCursor.ew);
                } else if ((intState & 0x10) != 0) {
                    editorCursor = (intState & 2) != 0 ? EditorCursor.ne : ((intState & 4) != 0 ? EditorCursor.se : EditorCursor.ew);
                } else if ((intState & 2) != 0) {
                    editorCursor = EditorCursor.ns;
                } else if ((intState & 4) != 0) {
                    editorCursor = EditorCursor.ns;
                }
                if (editorCursor.glfwCursor != currentCursor) {
                    currentCursor = editorCursor.glfwCursor;
                    LwjglApplication lwjglApplication = LwjglEditorWindow.this.lwjglApplication;
                    lwjglApplication.cursor = editorCursor == EditorCursor.none ? 0L : editorCursor.glfwCursor;
                }
                return false;
            }
        };
        Editor.window = this;
        this.setIcons("/icon128.png", "/icon32.png", "/icon16.png");
        // Center on the monitor saved in the preferences (or the default monitor), as before.
        GraphicsConfiguration target = this.savedMonitorConfiguration();
        Rectangle screen = target.getBounds();
        Dimension size = this.getSize();
        int windowX = screen.x + (screen.width - size.width) / 2;
        int windowY = screen.y + (screen.height - size.height) / 2;
        windowY = Math.max(screen.y, Math.min(windowY, screen.y + screen.height - size.height));
        windowX = Math.max(screen.x, Math.min(windowX, screen.x + screen.width - size.width));
        GLFW.glfwSetWindowPos(this.window, windowX, windowY);
        this.normalLocation = new Point(windowX, windowY);
        this.normalSize = new Dimension(size);
        this.windowState = STATE_NORMAL;
        if (EditorGlobals.prefs.windowMaximized) {
            this.toggleMaximize();
        } else if (EditorGlobals.prefs.windowFullscreen) {
            if ((SharedLibraryLoader.os == Os.Windows)) {
                EditorGlobals.prefs.windowFullscreen = false;
            } else {
                this.toggleFullscreen();
            }
        }
        GLFW.glfwSetWindowCloseCallback(this.window, handle -> {
            GLFW.glfwSetWindowShouldClose(handle, false);
            this.requestExit();
        });
        GLFW.glfwSetWindowIconifyCallback(this.window, (handle, iconified) -> {
            if (!iconified) {
                this.restore();
            }
        });
        GLFW.glfwSetWindowFocusCallback(this.window, (handle, focused) -> {
            if (!focused) {
                // A fullscreen window steps back to its normal bounds while another window is active.
                if (this.isFullscreen()) {
                    this.applyBounds(this.normalLocation.x, this.normalLocation.y, this.normalSize.width, this.normalSize.height);
                    this.windowState = STATE_NORMAL;
                }
            } else if (EditorGlobals.prefs.windowFullscreen && this.windowState == STATE_NORMAL) {
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        toggleFullscreen();
                    }
                });
            }
        });
        this.dropCallback = GLFWDropCallback.create((handle, count, names) -> {
            if (count == 1) {
                EditorFileDropHandler.drop(this, new File(GLFWDropCallback.getName(names, 0)));
            }
        });
        GLFW.glfwSetDropCallback(this.window, this.dropCallback);
        EditorCursor.createCursors();
    }

    private void setIcons(String... paths) {
        GLFWImage.Buffer images = GLFWImage.malloc(paths.length);
        int count = 0;
        for (String path : paths) {
            try {
                BufferedImage image = ImageIO.read(FileHandle.class.getResourceAsStream(path));
                int width = image.getWidth(), height = image.getHeight();
                ByteBuffer pixels = BufferUtils.createByteBuffer(width * height * 4);
                for (int y = 0; y < height; ++y) {
                    for (int x = 0; x < width; ++x) {
                        int argb = image.getRGB(x, y);
                        pixels.put((byte)(argb >> 16)).put((byte)(argb >> 8)).put((byte)argb).put((byte)(argb >> 24));
                    }
                }
                pixels.flip();
                images.position(count++).width(width).height(height).pixels(pixels);
            }
            catch (Throwable e) {
                EditorGlobals.logWarning("Error loading icon: " + path, e);
            }
        }
        if (count > 0) {
            images.position(0).limit(count);
            GLFW.glfwSetWindowIcon(this.window, images);
        }
        images.free();
    }

    @Override
    public final int getTargetFramerate() {
        if (this.isMinimized()) {
            return EditorGlobals.prefs.advanced.framerate / 2;
        }
        boolean focused = GLFW.glfwGetWindowAttrib(this.window, GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE;
        return focused || EditorGlobals.editor.isPlayingAnimation() ? EditorGlobals.prefs.advanced.framerate : EditorGlobals.prefs.advanced.framerate / 2;
    }

    /**
     * Test switch: when set, {@link #onApplicationException} hands the error here and returns, and the editor keeps
     * running (a GUI test checks what reaches it). Nothing in the editor sets it.
     */
    public static volatile Consumer<Throwable> applicationExceptionSinkForTest;

    @Override
    public final void onApplicationException(Throwable error) {
        Consumer<Throwable> sink = applicationExceptionSinkForTest;
        if (sink != null) {
            sink.accept(error);
            return;
        }
        this.lwjglApplication.stop();
        if (error instanceof RuntimeException) {
            throw (RuntimeException)error;
        }
        throw new RuntimeException(error);
    }

    @Override
    public final boolean executeRunnables() {
        return this.lwjglApplication.executeRunnables();
    }

    @Override
    public final void render() {
        Editor.startupBanner = GL11.glGetString(GL11.GL_VENDOR) + ", " + GL11.glGetString(GL11.GL_RENDERER) + ", " + GL11.glGetString(GL11.GL_VERSION);
    }

    @Override
    public final void update() {
        EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                toFront();
            }
        });
    }

    final void toFront() {
        GLFW.glfwFocusWindow(this.window);
    }

    @Override
    public final void minimize() {
        this.intState = 0;
        this.leaveMaximizedState();
        GLFW.glfwIconifyWindow(this.window);
    }

    // ---------------------------------------------------------------- geometry

    final Dimension getSize() {
        int[] w = new int[1], h = new int[1];
        GLFW.glfwGetWindowSize(this.window, w, h);
        return new Dimension(w[0], h[0]);
    }

    final Point getLocation() {
        int[] x = new int[1], y = new int[1];
        GLFW.glfwGetWindowPos(this.window, x, y);
        return new Point(x[0], y[0]);
    }

    final int getWidth() {
        return this.getSize().width;
    }

    /** The former JFrame extended state: 0 normal, 6 maximized/fullscreen, plus 1 when minimized. */
    final int getExtendedState() {
        return this.windowState | (this.isMinimized() ? STATE_ICONIFIED : 0);
    }

    final void setBounds(int x, int y, int width, int height) {
        this.applyBounds(x, y, width, height);
    }

    private void applyBounds(int x, int y, int width, int height) {
        GLFW.glfwSetWindowPos(this.window, x, y);
        GLFW.glfwSetWindowSize(this.window, width, height);
    }

    private Point getCenter() {
        Point location = this.getLocation();
        Dimension size = this.getSize();
        return new Point(location.x + size.width / 2, location.y + size.height / 2);
    }

    private GraphicsConfiguration savedMonitorConfiguration() {
        GraphicsDevice[] devices = GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices();
        int monitor = EditorGlobals.prefs.monitor;
        if (monitor >= 0 && monitor < devices.length) {
            return devices[monitor].getDefaultConfiguration();
        }
        return GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
    }

    private GraphicsConfiguration currentConfiguration() {
        return this.findGraphicsConfigAt(this.getCenter().x, this.getCenter().y);
    }

    private int findDeviceIndexAt(Point point) {
        GraphicsDevice[] devices = GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices();
        for (int j = 0; j < devices.length; ++j) {
            if (devices[j].getDefaultConfiguration().getBounds().contains(point)) {
                return j;
            }
        }
        return -1;
    }

    /** Work area of the monitor, relative to the monitor's top-left (as the former maximized bounds). */
    private Rectangle getUsableScreenBounds(GraphicsConfiguration graphicsConfig) {
        Rectangle rectangle = graphicsConfig.getBounds();
        Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(graphicsConfig);
        return insets.left == 0 && insets.right == 0 && insets.top == 0 && insets.bottom == 0 ? new Rectangle(0, 0, rectangle.width, rectangle.height - 1) : new Rectangle(insets.left, insets.top, rectangle.width - insets.right - insets.left, rectangle.height - insets.bottom - insets.top);
    }

    private Rectangle getFullScreenBounds(GraphicsConfiguration graphicsConfig) {
        Rectangle bounds = new Rectangle(graphicsConfig.getBounds());
        bounds.x = 0;
        bounds.y = 0;
        return bounds;
    }

    private GraphicsConfiguration findGraphicsConfigAt(int x, int y) {
        GraphicsDevice[] screenDevices = GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices();
        for (GraphicsDevice device : screenDevices) {
            GraphicsConfiguration candidate = device.getDefaultConfiguration();
            if (candidate.getBounds().contains(x, y)) {
                return candidate;
            }
        }
        return GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
    }

    /** Fills the given monitor-relative rectangle of the monitor, remembering the normal bounds first. */
    private void enterMaximizedState(GraphicsConfiguration graphicsConfiguration, Rectangle relativeBounds) {
        if (this.windowState == STATE_NORMAL) {
            this.normalLocation = this.getLocation();
            this.normalSize = this.getSize();
        }
        Rectangle screen = graphicsConfiguration.getBounds();
        this.maximizedBounds = relativeBounds;
        this.windowState = STATE_MAXIMIZED_BOTH;
        this.applyBounds(screen.x + relativeBounds.x, screen.y + relativeBounds.y, relativeBounds.width, relativeBounds.height);
    }

    private void leaveMaximizedState() {
        if (this.windowState != STATE_NORMAL) {
            this.windowState = STATE_NORMAL;
            this.applyBounds(this.normalLocation.x, this.normalLocation.y, this.normalSize.width, this.normalSize.height);
        }
    }

    // ---------------------------------------------------------------- maximize / fullscreen

    @Override
    public final void toggleMaximizeAt(int offsetX, int offsetY) {
        Point point = this.getLocation();
        point.x += offsetX;
        point.y += offsetY;
        this.applyMaximize(this.findGraphicsConfigAt(point.x, point.y));
    }

    @Override
    public final void toggleMaximize() {
        this.applyMaximize(this.currentConfiguration());
    }

    private void applyMaximize(GraphicsConfiguration graphicsConfiguration) {
        if (EditorGlobals.editor.headlessFlag) {
            return;
        }
        EditorGlobals.prefs.windowMaximized = EditorGlobals.prefs.windowFullscreen || this.windowState != STATE_MAXIMIZED_BOTH;
        EditorGlobals.prefs.windowFullscreen = false;
        EditorGlobals.prefs.dialogX = -1;
        EditorGlobals.prefs.dialogY = -1;
        EditorGlobals.prefs.save();
        this.intState = 0;
        if (!EditorGlobals.prefs.windowMaximized) {
            this.leaveMaximizedState();
            if (EditorGlobals.ui != null) {
                EditorGlobals.ui.titleBarPanel.maximizeTooltip.setText(EditorGlobals.localizeTooltip("Maximize"));
                EditorGlobals.ui.titleBarPanel.fullscreenTooltip.setText(EditorGlobals.localizeTooltip("Fullscreen"));
            }
        } else {
            this.enterMaximizedState(graphicsConfiguration, this.getUsableScreenBounds(graphicsConfiguration));
            if (EditorGlobals.ui != null) {
                EditorGlobals.ui.titleBarPanel.maximizeTooltip.setText(EditorGlobals.localizeTooltip("Restore"));
                EditorGlobals.ui.titleBarPanel.fullscreenTooltip.setText(EditorGlobals.localizeTooltip("Fullscreen"));
            }
        }
        Gdx.graphics.requestRendering();
        Gdx.app.postRunnable(EditorGlobals.editor.requestRenderTask);
    }

    @Override
    public final void toggleFullscreenAt(int x, int y) {
        Point point = this.getLocation();
        point.x += x;
        point.y += y;
        this.applyFullscreen(this.findGraphicsConfigAt(point.x, point.y));
    }

    @Override
    public final void toggleFullscreen() {
        this.applyFullscreen(this.currentConfiguration());
    }

    private void applyFullscreen(GraphicsConfiguration graphicsConfiguration) {
        if (EditorGlobals.editor.headlessFlag) {
            return;
        }
        EditorGlobals.prefs.windowFullscreen = EditorGlobals.prefs.windowMaximized || this.windowState != STATE_MAXIMIZED_BOTH;
        EditorGlobals.prefs.windowMaximized = false;
        EditorGlobals.prefs.dialogX = -1;
        EditorGlobals.prefs.dialogY = -1;
        EditorGlobals.prefs.save();
        this.intState = 0;
        if (!EditorGlobals.prefs.windowFullscreen) {
            this.leaveMaximizedState();
            if (EditorGlobals.ui != null) {
                EditorGlobals.ui.titleBarPanel.fullscreenTooltip.setText(EditorGlobals.localizeTooltip("Fullscreen"));
                EditorGlobals.ui.titleBarPanel.maximizeTooltip.setText(EditorGlobals.localizeTooltip("Maximize"));
            }
        } else {
            this.enterMaximizedState(graphicsConfiguration, this.getFullScreenBounds(graphicsConfiguration));
            if (EditorGlobals.ui != null) {
                EditorGlobals.ui.titleBarPanel.fullscreenTooltip.setText(EditorGlobals.localizeTooltip("Restore"));
                EditorGlobals.ui.titleBarPanel.maximizeTooltip.setText(EditorGlobals.localizeTooltip("Maximize"));
            }
        }
        Gdx.graphics.requestRendering();
        Gdx.app.postRunnable(EditorGlobals.editor.requestRenderTask);
    }

    @Override
    public final void restore() {
        if (EditorGlobals.prefs.windowMaximized) {
            this.toggleMaximize();
            return;
        }
        this.intState = 0;
        EditorGlobals.prefs.windowFullscreen = false;
        EditorGlobals.prefs.dialogX = -1;
        EditorGlobals.prefs.dialogY = -1;
        EditorGlobals.prefs.save();
        this.leaveMaximizedState();
        Gdx.graphics.requestRendering();
        Gdx.app.postRunnable(EditorGlobals.editor.requestRenderTask);
    }

    @Override
    public final boolean isMinimized() {
        return GLFW.glfwGetWindowAttrib(this.window, GLFW.GLFW_ICONIFIED) == GLFW.GLFW_TRUE;
    }

    @Override
    public final boolean isMaximized() {
        return this.windowState == STATE_MAXIMIZED_BOTH && this.maximizedBounds != null && this.maximizedBounds.equals(this.getUsableScreenBounds(this.currentConfiguration()));
    }

    /** True when the window is fullscreen (maximized over the whole screen, not just the usable area). */
    @Override
    public final boolean isFullscreen() {
        return this.windowState == STATE_MAXIMIZED_BOTH && this.maximizedBounds != null && this.maximizedBounds.equals(this.getFullScreenBounds(this.currentConfiguration()));
    }

    @Override
    public final void restoreFromMinimized() {
        EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                bringBackFromMinimized();
            }
        });
    }

    final void bringBackFromMinimized() {
        GLFW.glfwIconifyWindow(this.window);
        GLFW.glfwRestoreWindow(this.window);
        this.toFront();
    }

    @Override
    public final void flashWindow() {
        if (EditorGlobals.editor.headlessFlag) {
            return;
        }
        if (GLFW.glfwGetWindowAttrib(this.window, GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE) {
            return;
        }
        GLFW.glfwRequestWindowAttention(this.window);
    }

    @Override
    public final void requestExit() {
        EditorUi editorUi = EditorGlobals.ui;
        if (!UndoManager.isClean()) {
            if (!editorUi.isExitDialogShowing) {
                if (Editor.window.isMinimized()) {
                    Editor.window.restore();
                }
                editorUi.isExitDialogShowing = true;
                new UnsavedExitDialog(editorUi, EditorGlobals.localize("Confirm Exit")).text(EditorGlobals.localize("Your project has unsaved changes.")).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Discard Changes"), "discard"), "exit").button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Save Changes"), "save"), "save").button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), "cancel").key(Keys.D, "exit").key(Keys.N, "exit").key(Keys.S, "save").key(Keys.C, "cancel").key(Keys.ENTER, "cancel").key(Keys.SPACE, "cancel").key(Keys.ESCAPE, "cancel").show(EditorGlobals.stage);
            }
        } else {
            EditorUi.exit(0);
        }
    }

    @Override
    public final InputProcessor getInputProcessor() {
        return this.inputProcessor;
    }

    @Override
    public final void setCursor(EditorCursor editorCursor) {
        long cursor = editorCursor.glfwCursor;
        if (this.intState == 0 && cursor != this.currentCursor) {
            this.currentCursor = cursor;
            this.lwjglApplication.cursor = editorCursor == EditorCursor.none ? 0L : cursor;
        }
    }

    @Override
    public final boolean isInsideWindow() {
        return ((LwjglInput)Gdx.input).isCursorInside();
    }

    @Override
    public final boolean isResizing() {
        return this.intState != 0;
    }

    @Override
    public final void setAlwaysOnTop(boolean alwaysOnTop) {
        this.alwaysOnTop = alwaysOnTop;
        GLFW.glfwSetWindowAttrib(this.window, GLFW.GLFW_FLOATING, alwaysOnTop ? GLFW.GLFW_TRUE : GLFW.GLFW_FALSE);
    }

    @Override
    public final boolean isAlwaysOnTop() {
        return this.alwaysOnTop;
    }

    /** Handles a file dropped onto the editor window from the OS (one file at a time, as before). */
    static final class EditorFileDropHandler {
        private EditorFileDropHandler() {
        }

        static void drop(LwjglEditorWindow window, File file) {
            FileHandle droppedFile = EditorFileDropHandler.acceptedFile(file);
            if (droppedFile == null) {
                return;
            }
            boolean containsSkeletonFiles = false;
            for (FileHandle child : droppedFile.list()) {
                if (!child.isDirectory() && (child.name().endsWith(".json") || child.name().endsWith(RfbFormat.EXTENSION) || child.name().endsWith(".skel"))) {
                    containsSkeletonFiles = true;
                    break;
                }
            }
            boolean isDirectory = droppedFile.isDirectory();
            String extension = droppedFile.extension().toLowerCase(Locale.ROOT);
            if (containsSkeletonFiles) {
                window.toFront();
                EditorGlobals.ui.importDataDialog.folderRadio.setChecked(true);
                EditorGlobals.ui.importDataDialog.folderPathField.setText(droppedFile.path());
                EditorGlobals.ui.importDataDialog.show(EditorGlobals.stage);
            } else if (!isDirectory) {
                if (extension.equals("json") || extension.equals("rfb") || extension.equals("skel")) {
                    window.toFront();
                    EditorGlobals.ui.importDataDialog = new ImportDataDialog();
                    EditorGlobals.ui.importDataDialog.filePathField.setText(droppedFile.path());
                    EditorGlobals.ui.importDataDialog.skeletonNameField.setText(droppedFile.nameWithoutExtension());
                    EditorGlobals.ui.importDataDialog.show(EditorGlobals.stage);
                } else if (extension.equals("rigflow")) {
                    window.toFront();
                    EditorGlobals.ui.runIfSaved(new Runnable() {
                        @Override
                        public void run() {
                            if (EditorGlobals.ui.mainMenu.openProject(droppedFile)) {
                                EditorGlobals.ui.mainMenu.finishProjectLoad(droppedFile, false, false);
                            }
                        }
                    });
                } else if (extension.equals("atlas")) {
                    window.toFront();
                    EditorGlobals.ui.mainMenu.textureUnpackerDialog.atlasFileField.setText(droppedFile.path());
                }
            }
        }

        /** The file types the window accepts (the same filter the drag-enter check used). */
        private static FileHandle acceptedFile(File file) {
            FileHandle handle = new FileHandle(file);
            String extension = handle.extension().toLowerCase(Locale.ROOT);
            if (extension.equals("json") || extension.equals("rfb") || extension.equals("skel") || extension.equals("rigflow") || extension.equals("atlas")) {
                return handle;
            }
            return null;
        }
    }
}
