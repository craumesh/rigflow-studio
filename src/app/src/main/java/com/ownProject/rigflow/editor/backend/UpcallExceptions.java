package com.ownProject.rigflow.editor.backend;

import java.util.function.Consumer;
import org.lwjgl.system.Configuration;

/**
 * Brings exceptions thrown in GLFW callbacks back to the render loop, as with LWJGL's JNI calls.
 * <p>
 * On Java 25 LWJGL calls native code through FFM (the jar's multi-release classes). An exception cannot leave an FFM
 * upcall, so LWJGL catches it and hands it to {@code Configuration.FFM_UPCALL_EXCEPTION_HANDLER}; its default only
 * prints it, and the editor would go on. With JNI the exception came out of the native call that ran the callback
 * (mostly {@code glfwPollEvents}) into {@link LwjglRenderLoop}'s {@code catch} and {@code handleException}. This handler
 * records it and the render loop throws it right after {@code glfwPollEvents}: one frame late for a callback run by
 * another GLFW call. With the JNI classes (a class directory) the handler is never called.
 */
public final class UpcallExceptions {
    private static final Object lock = new Object();
    private static Throwable pending;
    private static boolean installed;

    private UpcallExceptions() {
    }

    /** Sets the handler. Called before GLFW is initialized (the error callback is the first upcall). */
    static void install() {
        synchronized (lock) {
            if (installed) {
                return;
            }
            installed = true;
        }
        Configuration.FFM_UPCALL_EXCEPTION_HANDLER.set((Consumer<Throwable>)UpcallExceptions::record);
    }

    /**
     * Called by LWJGL on the thread of the upcall, inside the callback's native frame: it must not throw. The first
     * exception is kept, later ones are added to it as suppressed.
     */
    static void record(Throwable error) {
        try {
            synchronized (lock) {
                if (pending == null) {
                    pending = error;
                } else if (pending != error) {
                    pending.addSuppressed(error);
                }
            }
        }
        catch (Throwable recordError) {
            // Last resort: a throw from here would end the JVM (the upcall has no Java caller to receive it).
            error.printStackTrace();
            recordError.printStackTrace();
        }
    }

    /** Throws the recorded callback exception, if any, and clears it. RuntimeException and Error are thrown as they are. */
    static void rethrowPending() {
        Throwable error;
        synchronized (lock) {
            error = pending;
            pending = null;
        }
        if (error == null) {
            return;
        }
        if (error instanceof RuntimeException) {
            throw (RuntimeException)error;
        }
        if (error instanceof Error) {
            throw (Error)error;
        }
        throw new RuntimeException(error);
    }

    /** Prints a recorded exception no later poll will throw (the loop ended or never started), and clears it. */
    static void drainToStderr() {
        Throwable error;
        synchronized (lock) {
            error = pending;
            pending = null;
        }
        if (error != null) {
            System.err.println("Unhandled exception in a GLFW callback:");
            error.printStackTrace();
        }
    }
}
