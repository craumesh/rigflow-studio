package com.ownProject.rigflow.editor.playback;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.assets.AssetManager;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.ui.AudioFileItem;
import com.ownProject.rigflow.editor.export.ExportPng;
import com.ownProject.rigflow.editor.export.ExportScopeType;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import com.ownProject.rigflow.editor.graphics.MultisampleFrameBuffer;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.test.Cleanup;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import javax.imageio.ImageIO;
import java.awt.EventQueue;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies AnimationPlaybackController.draw, which renders an export frame on the
 * main (render) thread, waits for the asset manager with {@code while (!isFinished) sleep(16)}. Loading is advanced
 * only by the render thread, so when a load is pending the render thread waits for itself and the editor hangs for good.
 * <p>
 * On the render thread, a controller (animate mode entered, a 16x16 output, a frame buffer) draws while the asset
 * manager has a PNG queued that no one has loaded yet. The call runs through the render thread's task queue and the
 * test waits for it up to 20 s. Expected: draw returns. When it does not, the test gets the render thread going again
 * by removing the queued load from the asset manager (so the editor stays usable for the other tests) and fails with
 * the render thread's stack. (A hung render thread breaks the other GUI tests, so run this class alone when the result is
 * red.) The controller is created directly here: the export's own entry point (ImageExportOperation.runExport) waits for
 * the asset manager to finish before it renders, so the loop is only reached by a load queued in between. After draw has
 * returned, the queued PNG is expected to be loaded (assetManager.isLoaded).
 * <p>
 * waitUntilReadyLoadsQueuedAssetsFromABackgroundThread: AnimationPlaybackController.waitUntilReady(encoder, false) called
 * on the test thread (not the render thread) while a PNG is queued. Expected: it returns within 20 s, the PNG is loaded,
 * and the render thread kept drawing frames meanwhile.
 * <p>
 * waitUntilReadyStopsWaitingForAudioWhenTheExportIsCancelled: waitUntilReady(encoder, true) with an audio file in the
 * skeleton's loadedAudio that has neither decoded nor failed. Expected: it keeps waiting, and returns within 2 s of
 * ImageExportOperation.cancel() (called by the test after 2 s).
 * <p>
 * waitUntilReadyWakesWhenAnAudioDecodeFinishes: the same wait, ended by the decoding thread's signal. The audio file
 * is marked failed with no signal: waitUntilReady is expected to still be waiting 1 s later; after
 * AudioManager.notifyDecodeFinished() it is expected to return within 2 s.
 * <p>
 * In both, waitUntilReady runs on a thread of its own and the test joins it with a limit (RETURN_LIMIT_MILLIS), so that a wait that
 * the event does not end (the defect fixed in AnimationPlaybackController.waitUntilReady) fails the test after that limit, not at the test's
 * time limit; the waiter is then stopped (cancel, a failed audio file with a signal, interrupt) before the fixture is put back.
 */
public class ExportAssetWaitGuiTest {
    /** draw returns within 20 s with a PNG still queued in the asset manager, and the PNG is loaded afterwards. */
    @Test(timeout = 180000)
    public void drawReturnsWhileAnAssetIsStillLoading() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        File dir = TestFixtures.tempDir("rigflow-export-wait");
        try {
            File png = new File(dir, "pending.png");
            assertTrue("pending.png written", ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB), "png", png));
            String path = png.getAbsolutePath();

            ExportPng settings = new ExportPng();
            settings.output = new File(dir, "frame.png").getAbsolutePath();
            settings.exportType = "current";
            settings.skeletonType = ExportScopeType.all;
            settings.animationType = ExportScopeType.current;
            settings.skinType = ExportScopeType.current;
            settings.renderImages = true;
            settings.renderBones = false;
            settings.renderOthers = false;
            settings.msaa = 0;
            settings.scale = 100.0f;
            settings.background = new Color(0.2f, 0.4f, 0.6f, 1.0f);
            settings.fps = 30.0f;
            settings.compression = 5;
            ImageExportOperation operation = GuiApp.ui(() -> new ImageExportOperation(settings, false, 0));

            AssetManager assets = GuiApp.ui(() -> EditorGlobals.ui.assetManager);
            CountDownLatch done = new CountDownLatch(1);
            AtomicReference<Throwable> failure = new AtomicReference<>();
            EventQueue.invokeLater(() -> {
                AnimationPlaybackController controller = new AnimationPlaybackController(operation);
                controller.outputWidth = controller.outputHeight = controller.boundsWidth = controller.boundsHeight = 16;
                operation.rowBuffer = new byte[16 * 4];
                MultisampleFrameBuffer frameBuffer = null;
                Pixmap pixmap = null;
                boolean entered = false;
                try {
                    controller.enterAnimateMode();
                    entered = true;
                    frameBuffer = new MultisampleFrameBuffer(Pixmap.Format.RGBA8888, 16, 16, 0, true);
                    pixmap = new Pixmap(16, 16, Pixmap.Format.RGBA8888);
                    assets.load(path, Texture.class); // queued; only update() would load it
                    controller.draw(frameBuffer, pixmap, new Color(0.2f, 0.4f, 0.6f, 1.0f));
                } catch (Throwable t) {
                    failure.set(t);
                } finally {
                    try {
                        if (entered) controller.exitAnimateMode();
                        if (frameBuffer != null) frameBuffer.dispose();
                        if (pixmap != null) pixmap.dispose();
                    } catch (Throwable ignored) {
                    }
                    done.countDown();
                }
            });
            boolean returned = done.await(20, TimeUnit.SECONDS);
            if (!returned) {
                StringBuilder stack = new StringBuilder();
                for (java.util.Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
                    if (!e.getKey().getName().startsWith("AWT-EventQueue") && !e.getKey().getName().equals("Rigflow")) continue; // the editor renames its render thread
                    for (int i = 0; i < Math.min(6, e.getValue().length); i++) stack.append("\n    at ").append(e.getValue()[i]);
                }
                assets.unload(path); // takes the queued load away, so the waiting render thread can go on
                boolean freed = done.await(10, TimeUnit.SECONDS);
                fail("draw did not return within 20 s while an asset was loading; the render thread is at:" + stack
                        + (freed ? "\n  (it went on once the queued load was removed)" : "\n  (it is still stuck)"));
            }
            if (failure.get() != null) throw new AssertionError("draw threw " + failure.get(), failure.get());
            assertTrue("the queued asset is loaded once draw has returned", GuiApp.ui(() -> assets.isLoaded(path)));
            GuiApp.checkErrors();
        } finally {
            AssetManager assets = GuiApp.ui(() -> EditorGlobals.ui.assetManager);
            GuiApp.ui(() -> {
                String path = new File(dir, "pending.png").getAbsolutePath();
                if (assets.contains(path)) assets.unload(path);
                return null;
            });
            TestFixtures.deleteRecursively(dir);
        }
    }

    private static ImageExportOperation newOperation(File dir) {
        ExportPng settings = new ExportPng();
        settings.output = new File(dir, "frame.png").getAbsolutePath();
        settings.exportType = "current";
        settings.skeletonType = ExportScopeType.all;
        settings.animationType = ExportScopeType.current;
        settings.skinType = ExportScopeType.current;
        settings.renderImages = true;
        settings.renderBones = false;
        settings.renderOthers = false;
        settings.msaa = 0;
        settings.scale = 100.0f;
        settings.background = new Color(0.2f, 0.4f, 0.6f, 1.0f);
        settings.fps = 30.0f;
        settings.compression = 5;
        return GuiApp.ui(() -> new ImageExportOperation(settings, false, 0));
    }

    /** Runs waitUntilReady on this (the test) thread. Returns the error it threw, or null. */
    private static Throwable waitUntilReady(AnimationPlaybackController controller, boolean waitForAudio) {
        try {
            controller.waitUntilReady(null, waitForAudio); // the encoder is not used by waitUntilReady
            return null;
        } catch (Throwable t) {
            return t;
        }
    }

    /** waitUntilReady on the test thread loads a queued PNG within 20 s while the render thread keeps drawing frames. */
    @Test(timeout = 180000)
    public void waitUntilReadyLoadsQueuedAssetsFromABackgroundThread() throws Exception {
        GuiApp.startEditing();
        GuiApp.newProject();
        File dir = TestFixtures.tempDir("rigflow-export-wait-wait");
        AssetManager assets = GuiApp.ui(() -> EditorGlobals.ui.assetManager);
        String path = new File(dir, "queued.png").getAbsolutePath();
        try {
            assertTrue("queued.png written", ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB), "png", new File(path)));
            ImageExportOperation operation = newOperation(dir);
            AnimationPlaybackController controller = GuiApp.ui(() -> new AnimationPlaybackController(operation));
            boolean pending = GuiApp.ui(() -> {
                assets.load(path, Texture.class); // queued; the render loop loads it a slice at a time
                return !assets.isLoaded(path);
            });
            assertTrue("the PNG is still unloaded right after it was queued", pending);
            long framesBefore = GuiApp.ui(() -> (long)Gdx.graphics.getFrameId());
            AtomicReference<Throwable> thrown = new AtomicReference<>();
            Thread caller = new Thread(() -> thrown.set(waitUntilReady(controller, false)), "ExportWait-waitUntilReady");
            caller.setDaemon(true);
            caller.start();
            caller.join(20000);
            if (caller.isAlive()) {
                GuiApp.ui(() -> {
                    if (assets.contains(path)) assets.unload(path); // takes the queued load away
                    return null;
                });
                operation.cancel(); // frees the caller if it waits for anything else
                caller.join(10000);
                fail("waitUntilReady did not return within 20 s with a PNG queued; its stack is\n"
                        + java.util.Arrays.toString(caller.getStackTrace()));
            }
            assertNull("waitUntilReady threw", thrown.get());
            assertTrue("the queued PNG is loaded when waitUntilReady returns", GuiApp.ui(() -> assets.isLoaded(path)));
            long framesAfter = GuiApp.ui(() -> (long)Gdx.graphics.getFrameId());
            assertTrue("the render thread drew frames while waitUntilReady ran (frame " + framesBefore + " -> " + framesAfter + ")",
                    framesAfter > framesBefore);
            GuiApp.checkErrors();
        } finally {
            GuiApp.ui(() -> {
                if (assets.contains(path)) assets.unload(path);
                return null;
            });
            TestFixtures.deleteRecursively(dir);
        }
    }

    /** What a test that waits for audio changes, to put back afterwards. */
    private static final class AudioWaitFixture {
        final File dir;
        final SkeletonModel skeleton;
        final ImageExportOperation operation;
        final AnimationPlaybackController controller;
        final AudioFileItem pending; // in loadedAudio with pcmBuffer == null and loadFailed == false: still decoding
        final boolean activeAnimationsDirty;
        final com.ownProject.rigflow.editor.model.SkinModel playbackSkin, previousSkin;

        AudioWaitFixture() throws Exception {
            GuiApp.startEditing();
            GuiApp.newProject();
            dir = TestFixtures.tempDir("rigflow-export-wait-audio");
            operation = newOperation(dir);
            skeleton = GuiApp.skeleton();
            AtomicReference<AnimationPlaybackController> created = new AtomicReference<>();
            AtomicReference<AudioFileItem> item = new AtomicReference<>();
            boolean dirty = GuiApp.ui(() -> {
                AnimationPlaybackController c = new AnimationPlaybackController(operation);
                c.addSkeleton(skeleton, null, null);
                created.set(c);
                AudioFileItem audio = new AudioFileItem(skeleton.audioNode);
                synchronized (skeleton.loadedAudio) {
                    skeleton.loadedAudio.add(audio);
                }
                item.set(audio);
                return EditorGlobals.editor.activeAnimationsDirty;
            });
            controller = created.get();
            pending = item.get();
            activeAnimationsDirty = dirty;
            playbackSkin = GuiApp.ui(() -> skeleton.playbackSkin);
            previousSkin = GuiApp.ui(() -> skeleton.previousSkin);
            assertTrue("the audio file has neither decoded nor failed", pending.pcmBuffer == null && !pending.loadFailed);
        }

        void restore() {
            GuiApp.ui(() -> {
                synchronized (skeleton.loadedAudio) {
                    skeleton.loadedAudio.removeValue(pending, true);
                }
                skeleton.playbackSkin = playbackSkin; // waitUntilReady sets these two
                skeleton.previousSkin = previousSkin;
                EditorGlobals.editor.activeAnimationsDirty = activeAnimationsDirty;
                return null;
            });
            TestFixtures.deleteRecursively(dir);
        }
    }

    /**
     * How long waitUntilReady may take to return after the event it waits for (cancel(), the decoding thread's signal). The tests assert
     * "less than 2000 ms" for it, so this is the longest the tests wait for the return before they fail.
     */
    private static final long RETURN_LIMIT_MILLIS = 2000;

    /**
     * How long a waiter that did not return in time is given to end after it was told to stop (cancel, a failed audio file with a signal,
     * interrupt). The earlier version of these tests cancelled a second time 8 s after the first event for the same reason: a wait that the
     * event did not end must not be left running, because it keeps asking the render thread for work and a restored fixture would then
     * be changed under it.
     */
    private static final long STOP_LIMIT_MILLIS = 8000;

    /** waitUntilReady of the fixture's controller on a thread of its own, so that a wait that never ends fails the test in time. */
    private static final class Waiter {
        final AudioWaitFixture fixture;
        final AtomicReference<Throwable> thrown = new AtomicReference<>();
        final AtomicLong returnedAt = new AtomicLong();
        final Thread thread;

        Waiter(AudioWaitFixture fixture) {
            this.fixture = fixture;
            thread = new Thread(() -> {
                thrown.set(waitUntilReady(fixture.controller, true));
                returnedAt.set(System.nanoTime());
            }, "ExportWait-waitUntilReady");
            thread.setDaemon(true);
        }

        /** Fails with the waiter's stack when it has not returned within the limit. */
        void joinOrFail(String after) throws InterruptedException {
            thread.join(RETURN_LIMIT_MILLIS);
            if (thread.isAlive()) {
                fail("waitUntilReady did not return within " + RETURN_LIMIT_MILLIS + " ms of " + after + "; its stack is\n" + java.util.Arrays.toString(thread.getStackTrace()));
            }
        }

        /** Ends the wait whatever state it is in: cancels the export, marks the audio file failed and signals, interrupts, and waits for the thread. */
        void stop() throws Exception {
            fixture.operation.cancel();
            fixture.pending.loadFailed = true;
            EditorGlobals.editor.audioManager.notifyDecodeFinished();
            thread.interrupt();
            thread.join(STOP_LIMIT_MILLIS);
            if (thread.isAlive()) {
                throw new AssertionError("the waiting thread could not be stopped within " + STOP_LIMIT_MILLIS + " ms; its stack is\n" + java.util.Arrays.toString(thread.getStackTrace()));
            }
        }
    }

    /** waitUntilReady(.., true) with an undecoded audio file keeps waiting for 2 s, then returns within 2 s of the export's cancel(). */
    @Test(timeout = 180000)
    public void waitUntilReadyStopsWaitingForAudioWhenTheExportIsCancelled() throws Exception {
        AudioWaitFixture fixture = new AudioWaitFixture();
        Waiter waiter = new Waiter(fixture);
        Cleanup.run(() -> {
            waiter.thread.start();
            Thread.sleep(2000);
            assertTrue("waitUntilReady kept waiting for the audio until the export was cancelled", waiter.thread.isAlive());
            long cancelledAt = System.nanoTime();
            fixture.operation.cancel();
            waiter.joinOrFail("cancel()");
            assertNull("waitUntilReady threw", waiter.thrown.get());
            long millisAfterCancel = (waiter.returnedAt.get() - cancelledAt) / 1000000;
            assertTrue("waitUntilReady returned " + millisAfterCancel + " ms after cancel(); expected less than 2000", millisAfterCancel < RETURN_LIMIT_MILLIS);
            GuiApp.checkErrors();
        }, waiter::stop, fixture::restore);
    }

    /** waitUntilReady(.., true) ignores a state change without a signal for 1 s, then returns within 2 s of AudioManager.notifyDecodeFinished(). */
    @Test(timeout = 180000)
    public void waitUntilReadyWakesWhenAnAudioDecodeFinishes() throws Exception {
        AudioWaitFixture fixture = new AudioWaitFixture();
        Waiter waiter = new Waiter(fixture);
        Cleanup.run(() -> {
            waiter.thread.start();
            Thread.sleep(1000); // waitUntilReady is waiting by now
            fixture.pending.loadFailed = true; // the state changes, but nobody is told
            Thread.sleep(1000);
            assertTrue("waitUntilReady was still waiting 1 s after the audio file's state changed without a signal", waiter.thread.isAlive());
            long signalledAt = System.nanoTime();
            EditorGlobals.editor.audioManager.notifyDecodeFinished();
            waiter.joinOrFail("notifyDecodeFinished()");
            assertNull("waitUntilReady threw", waiter.thrown.get());
            assertFalse("the export was not cancelled", fixture.operation.cancelled);
            long millisAfterSignal = (waiter.returnedAt.get() - signalledAt) / 1000000;
            assertTrue("waitUntilReady returned " + millisAfterSignal + " ms after notifyDecodeFinished(); expected less than 2000", millisAfterSignal < RETURN_LIMIT_MILLIS);
            GuiApp.checkErrors();
        }, waiter::stop, fixture::restore);
    }
}
