package com.ownProject.rigflow.editor.backend;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.Gdx;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Wraps the application listener of the running editor to time what the render loop calls once per rendered frame:
 * {@code render()} followed by {@code glFinish()}, so the time includes the GPU's work, not only the commands queued.
 * <p>
 * It sits in the backend package because {@link LwjglApplication#applicationListener} is package-private. Install and
 * uninstall on the render thread between frames (GuiApp.ui), start measuring on the render thread too; read the results
 * on another thread after the latch the wait methods use has been released.
 * <p>
 * Used by editor/integration/PerfBaselineGuiTest (performance baseline).
 */
public final class PerfRenderProbe implements ApplicationListener {
    private final ApplicationListener delegate;

    // written on the render thread, read after the latch release (which orders the writes before the read)
    private long[] samples;
    private volatile int filled;
    private CountDownLatch samplesDone;
    private CountDownLatch firstFrameDone;
    private long firstFrameStart;
    private long firstFrameNanos;

    private PerfRenderProbe(ApplicationListener delegate) {
        this.delegate = delegate;
    }

    /** Puts a probe in front of the editor's listener. Render thread only. */
    public static PerfRenderProbe install() {
        LwjglApplication application = (LwjglApplication)Gdx.app;
        if (application.applicationListener instanceof PerfRenderProbe) throw new IllegalStateException("a probe is already installed");
        PerfRenderProbe probe = new PerfRenderProbe(application.applicationListener);
        application.applicationListener = probe;
        return probe;
    }

    /** Puts the original listener back. Render thread only. */
    public void uninstall() {
        LwjglApplication application = (LwjglApplication)Gdx.app;
        if (application.applicationListener == this) application.applicationListener = delegate;
    }

    /** Render thread: measure the time from this nanoTime to the end of the next frame (render + glFinish). */
    public void measureNextFrame(long startNanoTime) {
        firstFrameStart = startNanoTime;
        firstFrameDone = new CountDownLatch(1);
    }

    /** The nanoseconds from the start given to {@link #measureNextFrame} to the end of the next frame, or -1 if it did not come in time. */
    public long awaitNextFrame(long timeoutMillis) throws InterruptedException {
        CountDownLatch latch = firstFrameDone;
        if (!latch.await(timeoutMillis, TimeUnit.MILLISECONDS)) return -1;
        return firstFrameNanos;
    }

    /** Render thread: time the next {@code count} frames (each render + glFinish). */
    public void measureFrames(int count) {
        samples = new long[count];
        filled = 0;
        samplesDone = new CountDownLatch(1);
    }

    /** The per-frame nanoseconds measured by {@link #measureFrames}, or null if the frames did not all come in time. */
    public long[] awaitFrames(long timeoutMillis) throws InterruptedException {
        CountDownLatch latch = samplesDone;
        if (!latch.await(timeoutMillis, TimeUnit.MILLISECONDS)) return null;
        return samples;
    }

    /** Frames measured so far by {@link #measureFrames} (a progress figure for a message when a wait times out). */
    public int framesMeasured() {
        return filled;
    }

    @Override
    public void create() {
        delegate.create();
    }

    @Override
    public void resize(int width, int height) {
        delegate.resize(width, height);
    }

    @Override
    public void render() {
        long start = System.nanoTime();
        delegate.render();
        Gdx.gl.glFinish();
        long end = System.nanoTime();
        CountDownLatch first = firstFrameDone;
        if (first != null && first.getCount() > 0) {
            firstFrameNanos = end - firstFrameStart;
            first.countDown();
        }
        long[] target = samples;
        if (target != null && filled < target.length) {
            target[filled++] = end - start;
            if (filled == target.length) samplesDone.countDown();
        }
    }

    @Override
    public void pause() {
        delegate.pause();
    }

    @Override
    public void resume() {
        delegate.resume();
    }

    @Override
    public void dispose() {
        delegate.dispose();
    }
}
