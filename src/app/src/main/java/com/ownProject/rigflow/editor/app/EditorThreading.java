package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.Gdx;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Thread assertions, main-thread dispatch, executor pools, and sleep/GC utilities extracted from EditorGlobals. */
public final class EditorThreading {
    private EditorThreading() {
    }

    public static void assertMainThread() {
        if (!EditorGlobals.editor.headlessFlag && EditorGlobals.editor.mainThread != Thread.currentThread()) {
            throw new RuntimeException();
        }
    }

    public static void assertBackgroundThread() {
        if (!EditorGlobals.editor.headlessFlag && EditorGlobals.editor.mainThread == Thread.currentThread()) {
            throw new RuntimeException();
        }
    }

    public static void postToMainThread(Runnable runnable) {
        assertBackgroundThread();
        Gdx.app.postRunnable(new Runnable() {
            @Override
            public void run() {
                try {
                    runnable.run();
                }
                catch (Throwable e) {
                    EditorLogging.logError("Error executing posted main-thread task.", e);
                }
            }
        });
    }

    public static void runOnMainThreadAndWait(Runnable runnable) {
        assertBackgroundThread();
        if (EditorGlobals.commandLine.headless) {
            runnable.run();
            return;
        }
        CountDownLatch countDownLatch = new CountDownLatch(1);
        AtomicReference<Throwable> atomicReference = new AtomicReference<>();
        Gdx.app.postRunnable(new Runnable() {
            @Override
            public void run() {
                try {
                    runnable.run();
                }
                catch (Throwable e) {
                    atomicReference.set(e);
                }
                finally {
                    countDownLatch.countDown();
                }
            }
        });
        try {
            countDownLatch.await();
        }
        catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        Throwable error = atomicReference.get();
        if (error != null) {
            throw new RuntimeException(error);
        }
    }

    public static ThreadPoolExecutor createThreadPool(int threadCount, int keepAliveSeconds, String name, boolean daemon, boolean discardOldest) {
        ThreadPoolExecutor executor = new ThreadPoolExecutor(threadCount, threadCount, keepAliveSeconds, TimeUnit.SECONDS, discardOldest ? new ArrayBlockingQueue<Runnable>(1) : new LinkedBlockingQueue<Runnable>(), new ThreadFactory() {
            @Override
            public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, name);
                thread.setDaemon(daemon);
                return thread;
            }
        }, discardOldest ? new ThreadPoolExecutor.DiscardOldestPolicy() : new ThreadPoolExecutor.AbortPolicy());
        executor.allowCoreThreadTimeOut(true);
        return executor;
    }

    public static void postCountdownTask(int frames) {
        PostRunnableCountdownTask task = new PostRunnableCountdownTask(frames);
        Gdx.app.postRunnable(task);
    }

    public static void sleep(int millis) {
        try {
            Thread.sleep(millis);
        }
        catch (InterruptedException ignored) {
            // waking early only shortens the pause
        }
    }

    public static void forceGarbageCollection() {
        Runtime.getRuntime().gc();
        Thread.yield();
        Runtime.getRuntime().gc();
        Runtime.getRuntime().gc();
        sleep(50);
    }

    static final class PostRunnableCountdownTask implements Runnable {
        private int remaining;
        private int frameCount;

        PostRunnableCountdownTask(int frameCount) {
            this.frameCount = frameCount;
            this.remaining = this.frameCount;
        }

        @Override
        public void run() {
            --this.remaining;
            if (this.remaining > 0) {
                Gdx.app.postRunnable(this);
            }
        }
    }
}
