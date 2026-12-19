package com.ownProject.rigflow.editor.backend;

import com.badlogic.gdx.Gdx;
import java.awt.EventQueue;
import org.lwjgl.glfw.GLFW;

/**
 * One frame of the main loop. Like the LWJGL 2 version it runs on the AWT event thread and re-posts
 * itself, so the editor's threading (rendering and Swing dialogs on the same thread) is unchanged.
 */
final class LwjglRenderLoop implements Runnable {
    private int lastWidth;
    private int lastHeight;
    private LwjglApplication lwjglApplication;

    LwjglRenderLoop(LwjglApplication application) {
        this.lwjglApplication = application;
        this.lastWidth = Math.max(1, this.lwjglApplication.lwjglGraphics.getWidth());
        this.lastHeight = Math.max(1, this.lwjglApplication.lwjglGraphics.getHeight());
    }

    @Override
    public void run() {
        LwjglGraphics graphics = this.lwjglApplication.lwjglGraphics;
        if (!this.lwjglApplication.isRunning || graphics.window == 0L) {
            this.lwjglApplication.isRunning = false;
            this.lwjglApplication.stopped();
            UpcallExceptions.drainToStderr();
            return;
        }
        try {
            LwjglInput input = this.lwjglApplication.input;
            long now = System.nanoTime();
            input.deltaTime = (now - input.lastTime) / 1.0E9f;
            input.lastTime = now;
            // The editor's own character repeat (queued before this frame's events, as with LWJGL 2).
            if (input.lastKeyCharPressed != '\u0000') {
                input.keyRepeatTimer -= input.deltaTime;
                if (input.keyRepeatTimer < 0.0f) {
                    input.keyRepeatTimer = LwjglInput.keyRepeatTime;
                    LwjglKeyEvent repeatEvent = input.keyEventPool.obtain();
                    repeatEvent.keyCode = 0;
                    repeatEvent.keyChar = input.lastKeyCharPressed;
                    repeatEvent.type = LwjglKeyEvent.KEY_TYPED;
                    repeatEvent.timeStamp = System.nanoTime();
                    input.keyEvents.add(repeatEvent);
                    Gdx.graphics.requestRendering();
                }
            }
            input.beginPoll();
            GLFW.glfwPollEvents();
            // A callback exception comes out here, as it did from glfwPollEvents with JNI (catch below, handleException).
            UpcallExceptions.rethrowPending();
            input.endPoll();
            if (!this.lwjglApplication.isRunning || graphics.window == 0L) {
                return;
            }
            long cursor = this.lwjglApplication.cursor;
            if (cursor != this.appliedCursor) {
                this.appliedCursor = cursor;
                GLFW.glfwSetCursor(graphics.window, cursor);
            }
            boolean shouldRender = false;
            graphics.updateSize();
            int width = Math.max(1, graphics.getWidth());
            int height = Math.max(1, graphics.getHeight());
            if (this.lastWidth != width || this.lastHeight != height) {
                this.lastWidth = width;
                this.lastHeight = height;
                Gdx.gl.glViewport(0, 0, width, height);
                this.lwjglApplication.applicationListener.resize(width, height);
                shouldRender = true;
            }
            if (this.lwjglApplication.executeRunnables()) {
                shouldRender = true;
            }
            if (!this.lwjglApplication.isRunning) {
                return;
            }
            shouldRender |= graphics.shouldRender();
            input.processEvents();
            if (shouldRender) {
                long frameTime = System.nanoTime();
                graphics.deltaTime = (frameTime - graphics.lastTime) / 1.0E9f;
                graphics.lastTime = frameTime;
                if (frameTime - graphics.frameStart >= 1000000000L) {
                    graphics.fps = graphics.frames;
                    graphics.frames = 0;
                    graphics.frameStart = frameTime;
                }
                ++graphics.frames;
                ++graphics.frameId;
                this.lwjglApplication.applicationListener.render();
                if (graphics.window != 0L) {
                    GLFW.glfwSwapBuffers(graphics.window);
                }
            }
            this.lwjglApplication.sync.sync(this.lwjglApplication.getFrameRate());
        }
        catch (Throwable e) {
            this.lwjglApplication.handleException(e);
        }
        EventQueue.invokeLater(this);
    }

    private long appliedCursor;
}
