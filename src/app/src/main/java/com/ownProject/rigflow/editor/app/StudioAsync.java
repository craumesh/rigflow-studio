package com.ownProject.rigflow.editor.app;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

/**
 * JDK 25 virtual-thread async helper for non-blocking I/O, analysis, packing,
 * and background studio tasks.
 */
public final class StudioAsync {
    private static final ExecutorService VIRTUAL_EXECUTOR = Executors.newThreadPerTaskExecutor(
            Thread.ofVirtual().name("rigflow-vt-", 0).factory());

    private StudioAsync() {
    }

    public static CompletableFuture<Void> runAsync(Runnable task) {
        if (task == null) {
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.runAsync(task, VIRTUAL_EXECUTOR);
    }

    public static <T> CompletableFuture<T> supplyAsync(Supplier<T> supplier) {
        if (supplier == null) {
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.supplyAsync(supplier, VIRTUAL_EXECUTOR);
    }

    public static boolean isVirtualThread() {
        return Thread.currentThread().isVirtual();
    }

    public static ExecutorService executor() {
        return VIRTUAL_EXECUTOR;
    }

    public static void shutdown() {
        VIRTUAL_EXECUTOR.shutdown();
    }
}
