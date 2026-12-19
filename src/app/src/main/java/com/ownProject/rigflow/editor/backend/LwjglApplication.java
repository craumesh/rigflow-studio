package com.ownProject.rigflow.editor.backend;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Application.ApplicationType;
import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.ApplicationLogger;
import com.badlogic.gdx.Audio;
import com.badlogic.gdx.Files;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Graphics;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.LifecycleListener;
import com.badlogic.gdx.Net;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationLogger;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Files;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.GLVersion;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Clipboard;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.ownProject.rigflow.editor.app.Preferences;
import java.awt.EventQueue;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;
import org.lwjgl.glfw.Callbacks;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.opengl.GL11;

public class LwjglApplication implements Application {
    static boolean isWindows = System.getProperty("os.name").contains("Windows");
    LwjglGraphics lwjglGraphics;
    private Lwjgl3Files lwjglFiles;
    LwjglInput input;
    private LwjglNet net;
    ApplicationListener applicationListener;
    /** Pairs of a runnable and the trace of where it was posted (null unless traces are captured). */
    private Array<Object> runnables = new Array<>();
    private Array<Object> executedRunnables = new Array<>();
    final Array<LifecycleListener> lifecycleListeners = new Array<>();
    boolean isRunning = true;
    private int logLevel = Application.LOG_INFO;
    private ApplicationLogger applicationLogger;
    /** GLFW cursor to show over the window, or 0 for the default arrow. */
    public long cursor;
    public boolean shouldCapturePostTraces;
    final LwjglSync sync = new LwjglSync();
    private static boolean glfwInitialized;

    public LwjglApplication(ApplicationListener listener, LwjglApplicationConfiguration config) {
        LwjglNativesLoader.load();
        LwjglApplication.initGlfw();
        this.applicationLogger = new Lwjgl3ApplicationLogger();
        this.lwjglGraphics = new LwjglGraphics(config);
        this.lwjglGraphics.vsync = config.vSyncEnabled;
        this.lwjglFiles = new Lwjgl3Files();
        this.input = new LwjglInput();
        this.net = new LwjglNet();
        this.applicationListener = listener;
        Gdx.app = (Application)this;
        Gdx.graphics = this.lwjglGraphics;
        Gdx.audio = null;
        Gdx.files = this.lwjglFiles;
        Gdx.input = this.input;
        Gdx.net = this.net;
    }

    /** Initializes GLFW once. Throws when no display or OpenGL driver is available. */
    public static synchronized void initGlfw() {
        if (glfwInitialized) {
            return;
        }
        UpcallExceptions.install();
        GLFWErrorCallback.createPrint(System.err).set();
        if (!GLFW.glfwInit()) {
            throw new GdxRuntimeException("Unable to initialize GLFW.");
        }
        glfwInitialized = true;
    }

    @Override
    public final Application.ApplicationType getType() {
        return ApplicationType.Desktop;
    }

    public final long getWindow() {
        return this.lwjglGraphics.window;
    }

    /**
     * Creates the hidden window and its OpenGL context and connects input. The window is shown by the
     * caller once it has been positioned; {@link #create()} then initializes OpenGL and the listener.
     */
    public final long createWindow() {
        try {
            LwjglGraphics graphics = this.lwjglGraphics;
            graphics.createWindow();
            long window = graphics.window;
            Color background = graphics.config.initialBackgroundColor;
            GL11.glClearColor(background.r, background.g, background.b, 1.0f);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
            GLFW.glfwSwapBuffers(window);
            this.input.attach(window);
            return window;
        }
        catch (RuntimeException | Error e) {
            // No render loop will poll: print a callback exception recorded while the window was being created.
            UpcallExceptions.drainToStderr();
            throw e;
        }
    }

    public final void create() {
        try {
            LwjglGraphics graphics = this.lwjglGraphics;
            if (graphics.window == 0L) {
                this.createWindow();
            }
            String glVersionString = GL11.glGetString(GL11.GL_VERSION);
            String glVendor = GL11.glGetString(GL11.GL_VENDOR);
            String glRenderer = GL11.glGetString(GL11.GL_RENDERER);
            LwjglGraphics.glVersion = new GLVersion(ApplicationType.Desktop, glVersionString, glVendor, glRenderer);
            LwjglGraphics.extractExtensions();
            graphics.gdxGL20 = new LwjglGL20();
            if (!LwjglGraphics.glVersion.isVersionEqualToOrHigher(2, 0)) {
                throw new GdxRuntimeException("OpenGL 2.0 or higher with the FBO extension is required. OpenGL version: " + GL11.glGetString(GL11.GL_VERSION) + "\n" + LwjglGraphics.glVersion.getDebugVersionString());
            }
            if (!(LwjglGraphics.glVersion.isVersionEqualToOrHigher(3, 0) || LwjglGraphics.extensions.contains("GL_EXT_framebuffer_object", false) || LwjglGraphics.extensions.contains("GL_ARB_framebuffer_object", false))) {
                throw new GdxRuntimeException("OpenGL 2.0 or higher with the FBO extension is required. OpenGL version: " + GL11.glGetString(GL11.GL_VERSION) + ", FBO extension: false\n" + LwjglGraphics.glVersion.getDebugVersionString());
            }
            Gdx.gl = graphics.gdxGL20;
            Gdx.gl20 = graphics.gdxGL20;
            Gdx.gl30 = null;
            this.applicationListener.create();
            this.applicationListener.resize(Math.max(1, this.lwjglGraphics.getWidth()), Math.max(1, this.lwjglGraphics.getHeight()));
            this.start();
        }
        catch (Exception e) {
            this.stopped();
            UpcallExceptions.drainToStderr();
            this.handleException(e);
            return;
        }
        EventQueue.invokeLater(new LwjglRenderLoop(this));
    }

    public final boolean executeRunnables() {
        synchronized (this.runnables) {
            for (int j = this.runnables.size - 1; j >= 0; --j) {
                this.executedRunnables.add(this.runnables.get(j));
            }
            this.runnables.clear();
        }
        if (this.executedRunnables.size == 0) {
            return false;
        }
        do {
            Runnable runnable = (Runnable)this.executedRunnables.pop();
            Throwable postTrace = (Throwable)this.executedRunnables.pop();
            try {
                runnable.run();
            }
            catch (Throwable runError) {
                if (postTrace == null) {
                    throw new RuntimeException(runError);
                }
                StringWriter stringWriter = new StringWriter(1024);
                postTrace.printStackTrace(new PrintWriter(stringWriter));
                throw new RuntimeException("Posted: " + stringWriter, runError);
            }
        } while (this.executedRunnables.size > 0);
        return true;
    }

    protected int getFrameRate() {
        boolean focused = GLFW.glfwGetWindowAttrib(this.lwjglGraphics.window, GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE;
        int frameRate = focused ? this.lwjglGraphics.config.foregroundFPS : this.lwjglGraphics.config.backgroundFPS;
        if (frameRate == -1) {
            frameRate = 10;
        }
        if (frameRate == 0) {
            frameRate = this.lwjglGraphics.config.backgroundFPS;
        }
        if (frameRate == 0) {
            frameRate = 30;
        }
        return frameRate;
    }

    protected void handleException(Throwable failure) {
        failure.printStackTrace();
        this.stop();
    }

    protected void start() {
    }

    protected void stopped() {
    }

    public final void stop() {
        EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                if (!isRunning) {
                    return;
                }
                isRunning = false;
                try {
                    Array<LifecycleListener> target = lifecycleListeners;
                    synchronized (target) {
                        for (LifecycleListener listener : target) {
                            listener.pause();
                            listener.dispose();
                        }
                        applicationListener.pause();
                        applicationListener.dispose();
                        try {
                            long window = lwjglGraphics.window;
                            if (window != 0L) {
                                lwjglGraphics.window = 0L;
                                Callbacks.glfwFreeCallbacks(window);
                                GLFW.glfwDestroyWindow(window);
                            }
                        }
                        catch (Throwable ignored) {
                            // window teardown is best effort while the application exits
                        }
                    }
                }
                finally {
                    // The render loop does not poll again: callback exceptions recorded since its last poll (also during the
                    // pause and dispose above, while the window's callbacks were still set) would otherwise be lost.
                    UpcallExceptions.drainToStderr();
                }
            }
        });
    }

    /** Editor-wide preferences (the RigFlow settings file), not libGDX's named {@link com.badlogic.gdx.Preferences}. */
    public final Preferences getEditorPreferences() {
        return new LwjglPreferences();
    }

    @Override
    public final void postRunnable(Runnable runnable) {
        synchronized (this.runnables) {
            this.runnables.add(runnable);
            this.runnables.add((this.shouldCapturePostTraces ? new Throwable() : null));
            this.lwjglGraphics.requestRendering();
        }
    }

    @Override
    public final void debug(String tag, String message) {
        if (this.logLevel >= Application.LOG_DEBUG) {
            this.applicationLogger.debug(tag, message);
        }
    }

    @Override
    public final void log(String tag, String message) {
        if (this.logLevel >= Application.LOG_INFO) {
            this.applicationLogger.log(tag, message);
        }
    }

    @Override
    public final void error(String tag, String message) {
        if (this.logLevel >= Application.LOG_ERROR) {
            this.applicationLogger.error(tag, message);
        }
    }

    @Override
    public final void error(String tag, String message, Throwable throwable) {
        if (this.logLevel >= Application.LOG_ERROR) {
            this.applicationLogger.error(tag, message, throwable);
        }
    }

    @Override
    public final void addLifecycleListener(LifecycleListener lifecycleListener) {
        synchronized (this.lifecycleListeners) {
            this.lifecycleListeners.add(lifecycleListener);
        }
    }

    @Override
    public final void removeLifecycleListener(LifecycleListener lifecycleListener) {
        synchronized (this.lifecycleListeners) {
            this.lifecycleListeners.removeValue(lifecycleListener, true);
        }
    }

    @Override
    public void debug(String tag, String message, Throwable exception) {
        if (this.logLevel >= Application.LOG_DEBUG) {
            System.out.println(tag + ": " + message);
            exception.printStackTrace(System.out);
        }
    }

    @Override
    public void exit() {
        this.stop();
    }

    @Override
    public ApplicationListener getApplicationListener() {
        return this.applicationListener;
    }

    @Override
    public ApplicationLogger getApplicationLogger() {
        throw new UnsupportedOperationException("Application.getApplicationLogger is not supported by the RigFlow backend");
    }

    @Override
    public Audio getAudio() {
        return null;
    }

    @Override
    public Clipboard getClipboard() {
        return new Clipboard() {
            @Override
            public boolean hasContents() {
                String contents = getContents();
                return contents != null && !contents.isEmpty();
            }

            @Override
            public String getContents() {
                // Same as LwjglPreferences.getContents (the old backend clipboard): text first, then a file list as
                // paths, and "" when nothing can be read.
                try {
                    Transferable t = Toolkit.getDefaultToolkit().getSystemClipboard().getContents(null);
                    if (t == null) return "";
                    if (t.isDataFlavorSupported(DataFlavor.stringFlavor)) {
                        try {
                            return (String)t.getTransferData(DataFlavor.stringFlavor);
                        } catch (Exception ignored) {
                            // fall back to the file list
                        }
                    }
                    if (t.isDataFlavorSupported(DataFlavor.javaFileListFlavor)) {
                        // Files copied in the OS file manager paste as their paths, one per line.
                        StringBuilder paths = new StringBuilder(128);
                        for (Object file : (List<?>)t.getTransferData(DataFlavor.javaFileListFlavor)) {
                            if (paths.length() > 0) paths.append('\n');
                            paths.append(file);
                        }
                        return paths.toString();
                    }
                } catch (Exception ignored) {
                    // clipboard busy or unavailable
                }
                return "";
            }

            @Override
            public void setContents(String content) {
                try {
                    StringSelection selection = new StringSelection(content == null ? "" : content);
                    Toolkit.getDefaultToolkit().getSystemClipboard().setContents(selection, selection);
                } catch (Exception ignored) {
                    // clipboard busy or unavailable
                }
            }
        };
    }

    @Override
    public Files getFiles() {
        return this.lwjglFiles;
    }

    @Override
    public Graphics getGraphics() {
        return this.lwjglGraphics;
    }

    @Override
    public Input getInput() {
        return this.input;
    }

    @Override
    public long getJavaHeap() {
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }

    @Override
    public int getLogLevel() {
        return this.logLevel;
    }

    @Override
    public long getNativeHeap() {
        return getJavaHeap();
    }

    @Override
    public Net getNet() {
        return this.net;
    }

    @Override
    public com.badlogic.gdx.Preferences getPreferences(String name) {
        throw new UnsupportedOperationException("Application.getPreferences is not supported by the RigFlow backend");
    }

    @Override
    public int getVersion() {
        return 0;
    }

    @Override
    public void log(String tag, String message, Throwable exception) {
        if (this.logLevel >= Application.LOG_INFO) {
            System.out.println(tag + ": " + message);
            exception.printStackTrace(System.out);
        }
    }

    @Override
    public void setApplicationLogger(ApplicationLogger applicationLogger) {
        throw new UnsupportedOperationException("Application.setApplicationLogger is not supported by the RigFlow backend");
    }

    @Override
    public void setLogLevel(int logLevel) {
        this.logLevel = logLevel;
    }
}
