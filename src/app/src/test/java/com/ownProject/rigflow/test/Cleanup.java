package com.ownProject.rigflow.test;

/**
 * Runs a test body and then its cleanup steps so that a failing cleanup never replaces the failure of the body: the body's
 * failure is kept, every cleanup step still runs, and a step that fails is attached to the first failure with addSuppressed.
 * When the body passes, the first failing step is thrown (the others are attached to it).
 */
public final class Cleanup {
    private Cleanup() {
    }

    public interface Step {
        void run() throws Exception;
    }

    /** Runs the body, then every cleanup step in the given order (also after a failure), then throws the first failure, if any. */
    public static void run(Step body, Step... cleanups) throws Exception {
        Throwable failure = null;
        try {
            body.run();
        } catch (Throwable t) {
            failure = t;
        }
        for (Step cleanup : cleanups) {
            try {
                cleanup.run();
            } catch (Throwable t) {
                if (failure == null) failure = t;
                else if (failure != t) failure.addSuppressed(t);
            }
        }
        rethrow(failure);
    }

    private static void rethrow(Throwable failure) throws Exception {
        if (failure == null) return;
        if (failure instanceof Exception) throw (Exception)failure;
        if (failure instanceof Error) throw (Error)failure;
        throw new RuntimeException(failure);
    }
}
