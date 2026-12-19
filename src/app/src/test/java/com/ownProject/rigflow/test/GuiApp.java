package com.ownProject.rigflow.test;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import org.lwjgl.glfw.GLFW;

import java.awt.EventQueue;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * The real editor, started once per JVM for the GUI tests (window hidden, GL context and render loop running).
 * <p>
 * Input goes through the same backend methods GLFW's callbacks call (LwjglInput.onKey/onChar/onCursorMoved/
 * onMouseButton/onScroll), so it is queued and processed by the render loop exactly like real input: the input
 * multiplexer, the diagnostic filter, the stage and the backend's key/button state all see it.
 * <p>
 * The render loop runs on the AWT event thread; {@link #ui(Callable)} runs code there between frames.
 * Runs on 64-bit Java 25, see ./build.sh gui-test.
 */
public final class GuiApp {
    /** The test runner's own output: the editor replaces System.out while it packs textures (TexturePackingService), and the launcher does in a real run. */
    static final java.io.PrintStream OUT = System.out;
    private static boolean started;
    private static Throwable startFailure;
    /** The render thread as of the last task it ran (AWT starts a new one after an uncaught error). The editor renames it. */
    private static volatile Thread renderThread;
    private static final List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());

    private GuiApp() {
    }

    /** Starts the editor (first call) and waits until its UI is up. Fails if the editor reported an error. */
    public static synchronized void start() {
        if (startFailure != null) {
            throw new AssertionError("the editor failed to start earlier: " + startFailure, startFailure);
        }
        if (!started) {
            try {
                Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
                    errors.add(error);
                    try {
                        OUT.println("UNCAUGHT on " + thread.getName() + ":");
                        error.printStackTrace(OUT);
                    } catch (Throwable ignored) {
                    }
                });
                // A class pooled through Pools but missing from EditorPools fails the test instead of only logging a warning.
                com.badlogic.gdx.utils.Pools.THROW_ON_REFLECTION_POOL_CREATION = true;
                EventQueue.invokeLater(() -> {
                    try {
                        // Audio only with OpenAL Soft's silent null output (./build.sh gui-test sets ALSOFT_DRIVERS=null).
                        Editor.main(audioEnabled() ? new String[0] : new String[]{"--disable-audio"});
                    } catch (Throwable e) {
                        errors.add(e);
                    }
                });
                waitFor("the editor UI", 120000, () -> EditorGlobals.ui != null && EditorGlobals.stage != null
                        && Gdx.input != null && Gdx.graphics != null && Gdx.graphics.getFrameId() > 5);
                ui(() -> {
                    setField(Gdx.input, "cursorInside", true);
                    return null;
                });
                settle();
                checkErrors();
                started = true;
            } catch (Throwable t) {
                startFailure = t;
                started = false;
                if (t instanceof RuntimeException) throw (RuntimeException)t;
                if (t instanceof Error) throw (Error)t;
                throw new RuntimeException(t);
            }
        } else {
            checkErrors();
        }
    }

    /** True when the editor runs with audio, which the GUI tests allow only with the silent null output. */
    public static boolean audioEnabled() {
        return "null".equals(System.getenv("ALSOFT_DRIVERS"));
    }

    /** Starts the editor if needed and closes the welcome screen, for tests that work in the editor itself. */
    public static void startEditing() {
        start();
        ui(() -> {
            if (EditorGlobals.ui.welcomeScreen != null && EditorGlobals.ui.welcomeScreen.showing) EditorGlobals.ui.welcomeScreen.hideWelcome(false, null);
            Gdx.graphics.requestRendering(); // as the click that closes it in the editor (its animation runs in frames)
            return null;
        });
        waitFor("the welcome screen to close", 10000, () -> EditorGlobals.ui.welcomeScreen == null || !EditorGlobals.ui.welcomeScreen.showing);
        settle();
    }

    /** Fails the current test if the editor threw since the last check. */
    public static void checkErrors() {
        synchronized (errors) {
            if (!errors.isEmpty()) {
                Throwable first = errors.get(0);
                errors.clear();
                AssertionError e = new AssertionError("the editor threw " + first);
                e.initCause(first);
                throw e;
            }
        }
    }

    private static Thread resolveRenderThread() {
        Thread render = renderThread;
        if (render != null) return render;
        if (EditorGlobals.editor != null && EditorGlobals.editor.mainThread != null) return EditorGlobals.editor.mainThread;
        for (Thread t : Thread.getAllStackTraces().keySet()) {
            String name = t.getName();
            if ("Rigflow".equals(name) || name.startsWith("AWT-EventQueue")) return t;
        }
        return null;
    }

    /** The render thread's name, state and stack, for a test that times out waiting for something the editor does. */
    public static String renderThreadReport() {
        Thread render = resolveRenderThread();
        if (render == null) return "render thread: not seen yet";
        StringBuilder out = new StringBuilder("render thread " + render.getName() + " (" + render.getState() + "):");
        for (StackTraceElement e : render.getStackTrace()) out.append("\n    at ").append(e);
        return out.toString();
    }

    /** Runs code on the render (AWT event) thread between frames and returns its result. */
    public static <T> T ui(Callable<T> task) {
        if (EventQueue.isDispatchThread()) { // already on the render thread (nested call)
            try {
                return task.call();
            } catch (RuntimeException | Error e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        java.util.concurrent.atomic.AtomicBoolean abandoned = new java.util.concurrent.atomic.AtomicBoolean();
        EventQueue.invokeLater(() -> {
            renderThread = Thread.currentThread();
            try {
                // A task the test stopped waiting for does not run later, in the middle of another test.
                if (!abandoned.get()) result.set(task.call());
            } catch (Throwable t) {
                error.set(t);
            } finally {
                done.countDown();
            }
        });
        try {
            if (!done.await(30, TimeUnit.SECONDS)) {
                abandoned.set(true);
                Thread render = resolveRenderThread();
                AssertionError hung = new AssertionError("the render thread (" + (render == null ? "not seen yet" : render.getName())
                        + ") did not respond within 30 s; its stack is attached");
                if (render != null) hung.setStackTrace(render.getStackTrace());
                throw hung;
            }
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
        if (error.get() != null) {
            if (error.get() instanceof AssertionError) throw (AssertionError)error.get();
            throw new RuntimeException(error.get());
        }
        return result.get();
    }

    public interface Condition {
        boolean test() throws Exception;
    }

    /** The editor's last diagnostic breadcrumbs (see breadcrumbs), for a test that reports why it timed out. */
    public static String breadcrumbsForTests() {
        return breadcrumbs();
    }

    /** The editor's last diagnostic breadcrumbs (hotkeys, modes, clicks), to explain a timeout. */
    static String breadcrumbs() {
        try {
            java.lang.reflect.Field f = com.ownProject.rigflow.editor.app.DiagnosticContext.class.getDeclaredField("breadcrumbs");
            f.setAccessible(true);
            Object queue = f.get(null);
            java.util.List<String> all = new ArrayList<>();
            synchronized (queue) {
                for (Object o : (Iterable<?>)queue) all.add(String.valueOf(o));
            }
            return "\n  last breadcrumbs: " + all.subList(Math.max(0, all.size() - 25), all.size());
        } catch (Throwable t) {
            return "";
        }
    }

    /** Waits (rendering frames) until the condition, evaluated on the render thread, holds. */
    public static void waitFor(String what, long timeoutMillis, Condition condition) {
        long end = System.currentTimeMillis() + timeoutMillis;
        while (true) {
            checkErrors();
            boolean ok;
            try {
                ok = started && EditorGlobals.ui != null ? ui(condition::test) : condition.test();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
            if (ok) return;
            if (System.currentTimeMillis() > end) throw new AssertionError("timed out waiting for " + what + breadcrumbs());
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }
    }

    /** Lets the render loop process queued input and draw a few frames. */
    public static void settle() {
        for (int i = 0; i < 4; i++) {
            ui(() -> {
                Gdx.graphics.requestRendering();
                return null;
            });
            try {
                Thread.sleep(20);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        }
        checkErrors();
    }

    // ------------------------------------------------------------------ input (same entry points as GLFW callbacks)

    /** Calls a LwjglInput callback during the next event poll (where GLFW calls it) and waits until it ran. */
    private static void input(String method, Class<?>[] types, Object... args) {
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        java.util.concurrent.atomic.AtomicBoolean abandoned = new java.util.concurrent.atomic.AtomicBoolean();
        com.ownProject.rigflow.editor.backend.LwjglInput.injectDuringPoll(() -> {
            if (abandoned.get()) {
                done.countDown();
                return;
            }
            try {
                Method m = Gdx.input.getClass().getDeclaredMethod(method, types);
                m.setAccessible(true);
                m.invoke(Gdx.input, args);
            } catch (Throwable t) {
                error.set(t);
            } finally {
                done.countDown();
            }
        });
        try {
            if (!done.await(30, TimeUnit.SECONDS)) {
                abandoned.set(true);
                Thread render = resolveRenderThread();
                AssertionError hung = new AssertionError("the render loop (" + (render == null ? "not seen yet" : render.getName())
                        + ") did not poll input within 30 s; its stack is attached");
                if (render != null) hung.setStackTrace(render.getStackTrace());
                throw hung;
            }
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
        if (error.get() != null) throw new RuntimeException(error.get());
    }

    public static void moveTo(float x, float y) {
        // Round to nearest pixel so LwjglInput's (int) truncation never drops a full pixel when worldToScreen lands 1 ULP below an integer.
        input("onCursorMoved", new Class<?>[]{double.class, double.class}, (double)Math.round(x), (double)Math.round(y));
    }

    public static void mouse(int button, boolean pressed) {
        input("onMouseButton", new Class<?>[]{int.class, boolean.class}, button, pressed);
    }

    public static void scroll(double amount) {
        input("onScroll", new Class<?>[]{double.class}, amount);
    }

    /** Presses and releases a GLFW key with the given GLFW modifier bits (the modifier keys are held around it). */
    public static void key(int glfwKey, int mods) {
        int[][] modifierKeys = {{GLFW.GLFW_MOD_CONTROL, GLFW.GLFW_KEY_LEFT_CONTROL}, {GLFW.GLFW_MOD_SHIFT, GLFW.GLFW_KEY_LEFT_SHIFT},
                {GLFW.GLFW_MOD_ALT, GLFW.GLFW_KEY_LEFT_ALT}};
        int held = 0;
        for (int[] mk : modifierKeys) {
            if ((mods & mk[0]) == 0) continue;
            held |= mk[0];
            rawKey(mk[1], GLFW.GLFW_PRESS, held);
        }
        rawKey(glfwKey, GLFW.GLFW_PRESS, mods);
        settle();
        rawKey(glfwKey, GLFW.GLFW_RELEASE, mods);
        for (int i = modifierKeys.length - 1; i >= 0; i--) {
            if ((mods & modifierKeys[i][0]) == 0) continue;
            held &= ~modifierKeys[i][0];
            rawKey(modifierKeys[i][1], GLFW.GLFW_RELEASE, held);
        }
        settle();
    }

    public static void rawKey(int glfwKey, int action, int mods) {
        input("onKey", new Class<?>[]{int.class, int.class, int.class, int.class}, glfwKey, 0, action, mods);
    }

    /** Types text as GLFW would: a key press for letters/digits followed by the character, then the release. */
    public static void type(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            int key = Character.isLetter(c) ? GLFW.GLFW_KEY_A + (Character.toUpperCase(c) - 'A')
                    : Character.isDigit(c) ? GLFW.GLFW_KEY_0 + (c - '0') : GLFW.GLFW_KEY_UNKNOWN;
            if (key != GLFW.GLFW_KEY_UNKNOWN && c < 128) rawKey(key, GLFW.GLFW_PRESS, 0);
            input("onChar", new Class<?>[]{int.class}, (int)c);
            if (key != GLFW.GLFW_KEY_UNKNOWN && c < 128) rawKey(key, GLFW.GLFW_RELEASE, 0);
            settle();
        }
    }

    /** Types text in one poll (fast; for paths). Each character: key press for letters/digits, the character, release. */
    public static void typeFast(String text) {
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        java.util.concurrent.atomic.AtomicBoolean abandoned = new java.util.concurrent.atomic.AtomicBoolean();
        com.ownProject.rigflow.editor.backend.LwjglInput.injectDuringPoll(() -> {
            if (abandoned.get()) {
                done.countDown();
                return;
            }
            try {
                Object in = Gdx.input;
                Method onKey = in.getClass().getDeclaredMethod("onKey", int.class, int.class, int.class, int.class);
                Method onChar = in.getClass().getDeclaredMethod("onChar", int.class);
                onKey.setAccessible(true);
                onChar.setAccessible(true);
                for (int i = 0; i < text.length(); i++) {
                    char c = text.charAt(i);
                    int key = c < 128 && Character.isLetter(c) ? GLFW.GLFW_KEY_A + (Character.toUpperCase(c) - 'A')
                            : c < 128 && Character.isDigit(c) ? GLFW.GLFW_KEY_0 + (c - '0') : GLFW.GLFW_KEY_UNKNOWN;
                    if (key != GLFW.GLFW_KEY_UNKNOWN) onKey.invoke(in, key, 0, GLFW.GLFW_PRESS, 0);
                    onChar.invoke(in, (int)c);
                    if (key != GLFW.GLFW_KEY_UNKNOWN) onKey.invoke(in, key, 0, GLFW.GLFW_RELEASE, 0);
                }
            } catch (Throwable t) {
                error.set(t);
            } finally {
                done.countDown();
            }
        });
        try {
            if (!done.await(30, TimeUnit.SECONDS)) {
                abandoned.set(true);
                Thread render = resolveRenderThread();
                AssertionError hung = new AssertionError("the render loop (" + (render == null ? "not seen yet" : render.getName())
                        + ") did not poll input within 30 s; its stack is attached");
                if (render != null) hung.setStackTrace(render.getStackTrace());
                throw hung;
            }
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
        if (error.get() != null) throw new RuntimeException(error.get());
        settle();
    }

    /** Clicks a text field, selects its text (Ctrl+A) and types the replacement. */
    public static void replaceText(Actor field, String text) {
        click(field);
        key(GLFW.GLFW_KEY_A, GLFW.GLFW_MOD_CONTROL);
        typeFast(text);
    }

    // ------------------------------------------------------------------ editor workflows shared by the GUI tests

    /** Discards the current project (marked saved first so nothing asks) and starts a new one with Ctrl+Shift+N. */
    public static void newProject() {
        ui(() -> {
            com.ownProject.rigflow.editor.undo.UndoManager.markClean();
            EditorGlobals.editor.project.backedUpStateHash = com.ownProject.rigflow.editor.undo.UndoManager.getStateHash();
            EditorGlobals.editor.project.lastCheckedStateHash = com.ownProject.rigflow.editor.undo.UndoManager.getStateHash();
            return null;
        });
        if (ui(() -> EditorGlobals.editor.animateMode)) click(ui(() -> EditorGlobals.ui.topBar.setupButton));
        key(GLFW.GLFW_KEY_N, GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SHIFT);
        waitFor("a new project", 10000, () -> !EditorGlobals.editor.animateMode && EditorGlobals.editor.project.skeletons.size == 1
                && skeleton().bones.size == 1 && skeleton().attachments.size == 0);
        settle();
    }

    public static com.ownProject.rigflow.editor.model.SkeletonModel skeleton() {
        return ui(() -> (com.ownProject.rigflow.editor.model.SkeletonModel)EditorGlobals.editor.project.skeletons.first());
    }

    /** Opens the main menu with the logo and clicks the item with this (English) text. */
    public static void menuItem(String text) {
        com.ownProject.rigflow.editor.ui.menu.MainMenu menu = ui(() -> EditorGlobals.ui.mainMenu);
        click(center(ui(() -> EditorGlobals.ui.titleBarPanel.logoImage)));
        waitFor("the main menu", 5000, () -> !menu.isHidden && !menu.hasActions());
        clickButton(text);
    }

    /** Opens an IconSelectBox ("New..." menus) and clicks the item with this (English) text in its list. */
    public static void choose(com.ownProject.rigflow.editor.ui.widget.IconSelectBox box, String item) {
        click(box);
        Actor pane = ui(() -> box.iconSelectBoxScrollPane);
        waitFor("the drop-down list", 5000, () -> pane.getStage() != null && !pane.hasActions());
        settle();
        Actor list = ui(() -> getField(pane, "listWidget"));
        Vector2 at = ui(() -> {
            com.badlogic.gdx.utils.Array<?> items = getField(list, "items");
            String localized = EditorGlobals.localize(item);
            int index = -1;
            for (int i = 0; i < items.size; i++) if (item.equals(items.get(i)) || localized.equals(items.get(i))) index = i;
            Assert.assertTrue("\"" + item + "\" in " + items, index >= 0);
            // The middle of the rows the list's own hit test maps to this item (separators shift the rows).
            com.ownProject.rigflow.editor.ui.widget.IconSelectBoxList l = (com.ownProject.rigflow.editor.ui.widget.IconSelectBoxList)list;
            float top = -1, bottom = -1;
            for (float y = l.getHeight() - 0.5f; y > 0; y -= 0.5f) {
                if (l.getItemIndexAt(y) != index) continue;
                if (top < 0) top = y;
                bottom = y;
            }
            Assert.assertTrue("rows of \"" + item + "\"", top >= 0);
            float y = (top + bottom) / 2;
            return EditorGlobals.stage.stageToScreenCoordinates(list.localToStageCoordinates(new Vector2(list.getWidth() / 2, y)));
        });
        click(at);
        waitFor("the drop-down to close", 5000, () -> pane.getStage() == null);
        settle();
    }

    /** A frame (skeleton viewport and UI stage) drawn into an off-screen framebuffer: RGBA bytes, rows bottom-up (OpenGL order). */
    public static final class Pixels {
        public final int width, height;
        final java.nio.ByteBuffer rgba;

        Pixels(int width, int height, java.nio.ByteBuffer rgba) {
            this.width = width;
            this.height = height;
            this.rgba = rgba;
        }

        /** Pixel at (x, y), y up from the bottom, as 0xRRGGBB. */
        public int rgb(int x, int y) {
            int i = (y * width + x) * 4;
            return (rgba.get(i) & 0xff) << 16 | (rgba.get(i + 1) & 0xff) << 8 | rgba.get(i + 2) & 0xff;
        }
    }

    public static Pixels renderStage() {
        return ui(() -> {
            int w = Gdx.graphics.getBackBufferWidth(), h = Gdx.graphics.getBackBufferHeight();
            com.badlogic.gdx.graphics.glutils.FrameBuffer fb = new com.badlogic.gdx.graphics.glutils.FrameBuffer(com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888, w, h, false);
            try {
                fb.begin();
                Gdx.gl.glClearColor(0, 0, 0, 1);
                Gdx.gl.glClear(com.badlogic.gdx.graphics.GL20.GL_COLOR_BUFFER_BIT);
                // What a frame draws (Editor.render): the skeleton viewport, then the UI stage over it.
                EditorGlobals.viewport.render(EditorGlobals.viewport.mainCamera, false);
                EditorGlobals.stage.getViewport().apply();
                EditorGlobals.stage.draw();
                java.nio.ByteBuffer buf = com.badlogic.gdx.utils.BufferUtils.newByteBuffer(w * h * 4);
                Gdx.gl.glPixelStorei(com.badlogic.gdx.graphics.GL20.GL_PACK_ALIGNMENT, 1);
                Gdx.gl.glReadPixels(0, 0, w, h, com.badlogic.gdx.graphics.GL20.GL_RGBA, com.badlogic.gdx.graphics.GL20.GL_UNSIGNED_BYTE, buf);
                fb.end();
                return new Pixels(w, h, buf);
            } finally {
                fb.dispose();
            }
        });
    }

    /**
     * Saves {@link #renderStage()} as build/screenshots/&lt;name&gt;.png (top row first) so a layout can be looked at
     * after the run. Returns the file.
     */
    public static java.io.File screenshot(String name) {
        Pixels p = renderStage();
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(p.width, p.height, java.awt.image.BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < p.height; y++)
            for (int x = 0; x < p.width; x++)
                image.setRGB(x, p.height - 1 - y, p.rgb(x, y));
        java.io.File dir = new java.io.File(System.getProperty("rigflow.screenshots", "build/screenshots"));
        dir.mkdirs();
        java.io.File file = new java.io.File(dir, name + ".png");
        try {
            javax.imageio.ImageIO.write(image, "png", file);
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        return file;
    }

    /** Where a point in an actor lands in {@link #renderStage()} pixels (y up). */
    public static Vector2 pixelOf(Actor actor, float x, float y) {
        return ui(() -> EditorGlobals.stage.getViewport().project(actor.localToStageCoordinates(new Vector2(x, y))));
    }

    /**
     * Makes the pane holding this actor wider by dragging the seam of the nearest side-by-side split it is the right
     * part of (hover the seam, then drag it left), as a user resizes a view. Returns what drags it back.
     */
    public static Runnable widenPane(Actor content, float pixels) {
        Object[] found = ui(() -> {
            for (Actor child = content, a = content.getParent(); a != null; child = a, a = a.getParent())
                if (a instanceof com.ownProject.rigflow.editor.ui.pane.EditorSplitPane) {
                    com.ownProject.rigflow.editor.ui.pane.EditorSplitPane split = (com.ownProject.rigflow.editor.ui.pane.EditorSplitPane)a;
                    if (split.vertical && split.secondWidget == child) return new Object[]{split, split.firstWidget.getRight() - 1};
                }
            return null;
        });
        Assert.assertNotNull("a split with this pane on the right", found);
        Actor split = (Actor)found[0];
        float seam = (Float)found[1];
        float midY = ui(split::getHeight) / 2;
        Vector2 from = screen(split, seam, midY), to = screen(split, seam - pixels, midY);
        moveTo(from.x - 3, from.y);
        settle();
        moveTo(from.x, from.y);
        settle();
        drag(from, to);
        // Undo: drag the seam from where it ended up back to where it was (a wide pane can cover other UI).
        return () -> {
            float now = ui(() -> ((com.ownProject.rigflow.editor.ui.pane.EditorSplitPane)split).firstWidget.getRight() - 1);
            Vector2 at = screen(split, now, midY);
            moveTo(at.x - 3, at.y);
            settle();
            moveTo(at.x, at.y);
            settle();
            drag(at, from);
        };
    }

    /** The images folders imageInViewport made; deleteImageFolders removes them once the project that uses them is closed. */
    private static final List<java.io.File> imageFolders = Collections.synchronizedList(new ArrayList<>());

    /** Deletes the images folders of imageInViewport. Call it after the project that has them as its Images path was replaced (newProject). */
    public static void deleteImageFolders() {
        synchronized (imageFolders) {
            for (java.io.File folder : imageFolders) TestFixtures.deleteRecursively(folder);
            imageFolders.clear();
        }
    }

    /**
     * A solid-color PNG of this size in a new images folder, set as the project's Images path and dragged from the
     * tree into the viewport at this world point (the selected bone gets the slot). Returns the new attachment.
     */
    public static com.ownProject.rigflow.editor.model.AttachmentModel imageInViewport(String name, int width, int height, java.awt.Color color,
            float worldX, float worldY) throws Exception {
        java.io.File images = java.nio.file.Files.createTempDirectory("rigflow-images").toFile();
        imageFolders.add(images);
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(width, height, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        java.awt.Graphics2D g = img.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, width, height);
        g.dispose();
        javax.imageio.ImageIO.write(img, "png", new java.io.File(images, name + ".png"));
        com.ownProject.rigflow.editor.model.SkeletonModel skeleton = skeleton();
        int before = ui(() -> skeleton.attachments.size);
        click(label("Images"));
        replaceText(ui(() -> getField(EditorGlobals.tree.propertyPanels.imagesPropertyContainer, "textField")), images.getAbsolutePath());
        key(GLFW.GLFW_KEY_ENTER, 0);
        expand("Images");
        waitFor("the " + name + " image in the tree", 10000, () -> label(name) != null);
        drag(center(label(name)), ui(() -> world(worldX, worldY)));
        waitFor("the attachment from " + name, 10000, () -> skeleton.attachments.size == before + 1);
        return ui(() -> (com.ownProject.rigflow.editor.model.AttachmentModel)skeleton.attachments.peek());
    }

    /** Shows a view (Tree, Audio, Graph, ...) from the title bar's view menu, as a user brings a view to the front. */
    public static void showView(String name) {
        choose(ui(() -> EditorGlobals.ui.titleBarPanel.hoverSelectBox), name);
        settle();
    }

    /** Closes the view showing this actor: its pane's menu button, then Close (as a user closes a view). */
    public static void closeView(Actor content) {
        com.ownProject.rigflow.editor.ui.pane.EditorPane pane = ui(() -> {
            for (Actor a = content; a != null; a = a.getParent())
                if (a instanceof com.ownProject.rigflow.editor.ui.pane.EditorPane) return (com.ownProject.rigflow.editor.ui.pane.EditorPane)a;
            return null;
        });
        if (pane == null) return; // not docked in a pane (already closed)
        click(ui(() -> GuiApp.<Actor>getField(pane, "paneMenuButton")));
        Actor titleBar = ui(() -> GuiApp.<Actor>getField(pane, "paneTitleBar"));
        waitFor("the pane menu", 5000, () -> titleBar.hasParent() && !titleBar.hasActions());
        Actor close = ui(() -> {
            String text = EditorGlobals.localize("Close");
            for (Actor a : visibleActors(a -> a instanceof com.badlogic.gdx.scenes.scene2d.ui.Label && a.isDescendantOf(titleBar)))
                if (((com.badlogic.gdx.scenes.scene2d.ui.Label)a).textEquals(text)) return a;
            return null;
        });
        Assert.assertNotNull("Close in the pane menu", close);
        click(close);
        waitFor("the view closed", 5000, () -> content.getStage() == null || !content.isVisible() || pane.isCollapsed());
        settle();
    }

    /** Picks an item of the bone panel's New... menu (the selected bone's properties). */
    public static void boneMenu(String item) {
        choose(ui(() -> getField(EditorGlobals.tree.propertyPanels.boneEditPanel, "iconSelectBox")), item);
    }

    /** Waits for a dialog of this type to finish opening and presses its OK button. */
    public static void confirmDialog(Class<?> type) {
        waitFor("the " + type.getSimpleName(), 5000, () -> type.isInstance(EditorGlobals.ui.getTopDialog())
                && !EditorGlobals.ui.getTopDialog().hasActions());
        clickButton("OK");
        waitFor(type.getSimpleName() + " to close", 5000, () -> !type.isInstance(EditorGlobals.ui.getTopDialog()));
    }

    /** Waits until the editor's active mode (tool or interactive mode) is of this class. */
    public static void waitForMode(String simpleClassName) {
        waitFor("the " + simpleClassName + " mode", 5000, () -> EditorGlobals.editor.selectionMgr.getClass().getSimpleName().equals(simpleClassName));
    }

    /** Expands the tree node whose row shows this label (what a click on its arrow does). */
    public static void expand(String rowLabel) {
        com.badlogic.gdx.scenes.scene2d.ui.Label row = label(rowLabel);
        Assert.assertNotNull("tree row " + rowLabel, row);
        ui(() -> {
            com.badlogic.gdx.scenes.scene2d.ui.Tree.Node node = nodeOf(EditorGlobals.tree.selectionHistory.getRootNodes(), row);
            Assert.assertNotNull("tree node " + rowLabel, node);
            node.setExpanded(true);
            return null;
        });
        settle();
    }

    private static com.badlogic.gdx.scenes.scene2d.ui.Tree.Node nodeOf(com.badlogic.gdx.utils.Array<?> nodes, Actor actor) {
        for (Object o : nodes) {
            com.badlogic.gdx.scenes.scene2d.ui.Tree.Node n = (com.badlogic.gdx.scenes.scene2d.ui.Tree.Node)o;
            if (n.getActor() == actor) return n;
            com.badlogic.gdx.scenes.scene2d.ui.Tree.Node c = nodeOf(n.getChildren(), actor);
            if (c != null) return c;
        }
        return null;
    }

    /** Window coordinates (y down) of a point in skeleton world coordinates. */
    public static Vector2 world(float x, float y) {
        return ui(() -> new Vector2(EditorGlobals.editor.worldToScreen(x, y)));
    }

    /** Selects a model (bone, slot, attachment, ...) by clicking its tree row. */
    public static void selectInTree(com.ownProject.rigflow.editor.model.UndoableModel model) {
        click(ui(() -> model.getItemTreeNode(false).getActor()));
    }

    /**
     * Draws a new child of the given bone with the Create tool: a drag from the parent's origin to the world point.
     * Returns the new bone.
     */
    public static com.ownProject.rigflow.editor.model.BoneModel createBone(com.ownProject.rigflow.editor.model.BoneModel parent, float toX, float toY) {
        if (!ui(() -> EditorGlobals.editor.selectionMgr.selected.size == 1 && EditorGlobals.editor.selectionMgr.selected.contains(parent))) selectInTree(parent);
        click(ui(() -> EditorGlobals.ui.mainToolbar.createButton));
        int before = ui(() -> parent.skeleton.bones.size);
        drag(ui(() -> world(parent.getWorldX(), parent.getWorldY())), world(toX, toY));
        waitFor("the new bone", 5000, () -> parent.skeleton.bones.size == before + 1);
        click(ui(() -> EditorGlobals.ui.mainToolbar.rotateButton));
        return ui(() -> (com.ownProject.rigflow.editor.model.BoneModel)parent.skeleton.bones.peek());
    }

    // ------------------------------------------------------------------ finding actors

    /** Visible actors on the stage (in draw order) that match; must be called on the render thread. */
    public static java.util.List<Actor> visibleActors(java.util.function.Predicate<Actor> filter) {
        java.util.List<Actor> out = new ArrayList<>();
        collect(EditorGlobals.stage.getRoot(), filter, out);
        return out;
    }

    private static void collect(Actor actor, java.util.function.Predicate<Actor> filter, java.util.List<Actor> out) {
        if (!actor.isVisible()) return;
        if (filter.test(actor)) out.add(actor);
        if (actor instanceof com.badlogic.gdx.scenes.scene2d.Group)
            for (Actor child : ((com.badlogic.gdx.scenes.scene2d.Group)actor).getChildren()) collect(child, filter, out);
    }

    /** The label text of a button (TextButton, ImageTextButton, CheckBox), or null. */
    public static String buttonText(Actor a) {
        if (a instanceof com.badlogic.gdx.scenes.scene2d.ui.TextButton) return ((com.badlogic.gdx.scenes.scene2d.ui.TextButton)a).getText().toString();
        if (a instanceof com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton) return ((com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton)a).getText().toString();
        return null;
    }

    /** The topmost visible button with this text (waits up to 10 s for it to appear). */
    public static com.badlogic.gdx.scenes.scene2d.ui.Button button(String text) {
        AtomicReference<com.badlogic.gdx.scenes.scene2d.ui.Button> found = new AtomicReference<>();
        waitFor("a visible \"" + text + "\" button", 10000, () -> {
            String localized = EditorGlobals.localize(text);
            java.util.List<Actor> all = visibleActors(a -> text.equals(buttonText(a)) || localized.equals(buttonText(a)));
            if (all.isEmpty()) return false;
            found.set((com.badlogic.gdx.scenes.scene2d.ui.Button)all.get(all.size() - 1));
            return true;
        });
        return found.get();
    }

    public static void clickButton(String text) {
        click(button(text));
    }

    /** The topmost visible label with this text (for tree rows), or null. */
    public static com.badlogic.gdx.scenes.scene2d.ui.Label label(String text) {
        return ui(() -> {
            String localized = EditorGlobals.localize(text);
            java.util.List<Actor> all = visibleActors(a -> a instanceof com.badlogic.gdx.scenes.scene2d.ui.Label
                    && (text.contentEquals(((com.badlogic.gdx.scenes.scene2d.ui.Label)a).getText())
                    || localized.contentEquals(((com.badlogic.gdx.scenes.scene2d.ui.Label)a).getText())));
            return all.isEmpty() ? null : (com.badlogic.gdx.scenes.scene2d.ui.Label)all.get(all.size() - 1);
        });
    }

    // ------------------------------------------------------------------ actors

    /** Window coordinates (y down) of a point given in the actor's local coordinates. */
    public static Vector2 screen(Actor actor, float localX, float localY) {
        return ui(() -> {
            Vector2 v = actor.localToStageCoordinates(new Vector2(localX, localY));
            return EditorGlobals.stage.stageToScreenCoordinates(v);
        });
    }

    public static Vector2 center(Actor actor) {
        return ui(() -> {
            Vector2 v = actor.localToStageCoordinates(new Vector2(actor.getWidth() / 2, actor.getHeight() / 2));
            return EditorGlobals.stage.stageToScreenCoordinates(v);
        });
    }

    public static void click(Vector2 at) {
        moveTo(at.x, at.y);
        settle();
        mouse(GLFW.GLFW_MOUSE_BUTTON_LEFT, true);
        settle();
        mouse(GLFW.GLFW_MOUSE_BUTTON_LEFT, false);
        settle();
    }

    public static void click(Actor actor) {
        Assert.assertTrue("actor " + actor + " is on the stage", ui(() -> actor.getStage() != null && actor.isVisible()));
        // Wait (up to 3 s) for the actor and its parents to stop moving, so the click lands where it is drawn.
        long end = System.currentTimeMillis() + 3000;
        while (System.currentTimeMillis() < end && ui(() -> {
            for (Actor a = actor; a != null; a = a.getParent()) if (a.hasActions()) return true;
            return false;
        })) settle();
        click(center(actor));
    }

    public static void drag(Vector2 from, Vector2 to) {
        moveTo(from.x, from.y);
        settle();
        mouse(GLFW.GLFW_MOUSE_BUTTON_LEFT, true);
        settle();
        int steps = 8;
        for (int i = 1; i <= steps; i++) {
            moveTo(from.x + (to.x - from.x) * i / steps, from.y + (to.y - from.y) * i / steps);
            settle();
        }
        mouse(GLFW.GLFW_MOUSE_BUTTON_LEFT, false);
        settle();
    }

    // ------------------------------------------------------------------ reflection helpers

    public static void setField(Object target, String name, Object value) throws ReflectiveOperationException {
        Field f = findField(target.getClass(), name);
        f.setAccessible(true);
        f.set(target, value);
    }

    @SuppressWarnings("unchecked")
    public static <T> T getField(Object target, String name) throws ReflectiveOperationException {
        Field f = findField(target.getClass(), name);
        f.setAccessible(true);
        return (T)f.get(target);
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> c = type; c != null; c = c.getSuperclass()) {
            try {
                return c.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
            }
        }
        throw new NoSuchFieldException(type.getName() + "." + name);
    }
}
