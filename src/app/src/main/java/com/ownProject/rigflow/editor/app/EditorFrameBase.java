package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.ApplicationListener;
import com.ownProject.rigflow.editor.backend.LwjglApplication;
import com.ownProject.rigflow.editor.backend.LwjglApplicationConfiguration;
import java.awt.EventQueue;
import org.lwjgl.glfw.GLFW;

/**
 * Base of the editor's main window: a GLFW window owned by a {@link LwjglApplication}. Creating it
 * makes the (hidden) window, lets the subclass configure it in {@link #onWindowCreated()}, then on the
 * next event-thread turn initializes the application and shows the window, the same order the former
 * Swing frame used.
 */
public class EditorFrameBase {
    public LwjglApplication lwjglApplication;
    private Thread shutdownHook;
    /** GLFW window handle. */
    protected final long window;

    public EditorFrameBase(ApplicationListener applicationListener, LwjglApplicationConfiguration config) {
        this.lwjglApplication = new LwjglApplication(applicationListener, config) {
            @Override
            protected void start() {
                update();
            }

            @Override
            protected void handleException(Throwable throwable) {
                onApplicationException(throwable);
            }

            @Override
            protected int getFrameRate() {
                int customValue = getTargetFramerate();
                return customValue == 0 ? super.getFrameRate() : customValue;
            }
        };
        this.setHaltOnShutdown(true);
        this.window = this.lwjglApplication.createWindow();
        this.onWindowCreated();
        EventQueue.invokeLater(new Runnable() {
            @Override
            public void run() {
                lwjglApplication.create();
                if (lwjglApplication.getWindow() == 0L) {
                    return;
                }
                show();
                GLFW.glfwFocusWindow(window);
            }
        });
    }

    public final void setHaltOnShutdown(boolean halt) {
        try {
            if (halt) {
                if (this.shutdownHook != null) {
                    return;
                }
                this.shutdownHook = new Thread() {
                    @Override
                    public void run() {
                        Runtime.getRuntime().halt(0);
                    }
                };
                Runtime.getRuntime().addShutdownHook(this.shutdownHook);
            } else if (this.shutdownHook != null) {
                Runtime.getRuntime().removeShutdownHook(this.shutdownHook);
                this.shutdownHook = null;
            }
        }
        catch (IllegalStateException e) {
            this.shutdownHook = null;
        }
    }

    /** Shows the window (subclasses may skip this, for example in headless mode). */
    public void show() {
        GLFW.glfwShowWindow(this.window);
    }

    protected int getTargetFramerate() {
        return 0;
    }

    protected void onApplicationException(Throwable throwable) {
        throwable.printStackTrace();
        this.lwjglApplication.stop();
    }

    protected void onWindowCreated() {
    }

    protected void update() {
    }
}
