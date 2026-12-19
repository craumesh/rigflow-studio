package com.ownProject.rigflow.editor.packer;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.audio.AudioManager;
import com.ownProject.rigflow.editor.packer.polygon.PolygonBinPacker;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.File;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Regression tests for Commit 5B threading, error propagation, and packing safety fixes.
 */
public class PackerAndThreadingSafetyTest {
    @Test(timeout = 15000)
    public void polygonBinPackerRunLatchedUnblocksAndPropagatesWorkerFailure() {
        ArrayList<Runnable> tasks = new ArrayList<>();
        CountDownLatch normalRan = new CountDownLatch(1);
        tasks.add(normalRan::countDown);
        tasks.add(() -> {
            throw new IllegalStateException("worker NFP boom");
        });

        Throwable caught = null;
        try {
            PolygonBinPacker.runLatched(tasks);
        } catch (Throwable t) {
            caught = t;
        }
        assertNotNull("worker exception must propagate instead of hanging latch", caught);
        assertEquals("propagated runtime exception message", "worker NFP boom", caught.getMessage());

        ArrayList<Runnable> errorTasks = new ArrayList<>();
        errorTasks.add(() -> {
            throw new AssertionError("worker fatal error");
        });
        Throwable wrapped = null;
        try {
            PolygonBinPacker.runLatched(errorTasks);
        } catch (Throwable t) {
            wrapped = t;
        }
        assertNotNull("worker Error must also unblock latch and propagate", wrapped);
        assertTrue("non-RuntimeException Throwable is wrapped in RuntimeException",
            wrapped instanceof RuntimeException && wrapped.getCause() instanceof AssertionError);
    }

    @Test(timeout = 15000)
    public void folderPackingCheckWritablePreservesExistingAtlasBytes() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-packing-safety");
        File atlasFile = new File(dir, "hero.atlas");
        byte[] originalBytes = "existing atlas bytes\n".getBytes(StandardCharsets.UTF_8);
        Files.write(atlasFile.toPath(), originalBytes);
        try {
            EditorGlobals.checkWritable(atlasFile.getAbsolutePath());
            assertTrue("existing writable atlas stays intact after checkWritable", atlasFile.exists());
            assertTrue("existing atlas content is not truncated or deleted",
                java.util.Arrays.equals(originalBytes, Files.readAllBytes(atlasFile.toPath())));

            File inDir = new File(dir, "in");
            assertTrue("created input dir", inDir.mkdirs());
            atlasFile.setWritable(false);
            TestFixtures.headless(() -> {
                boolean prevHeadless = EditorGlobals.editor.headlessFlag;
                Application prevApp = Gdx.app;
                CountDownLatch dialogPosted = new CountDownLatch(1);
                CountDownLatch progressCompleted = new CountDownLatch(1);
                Application appProxy = (Application)Proxy.newProxyInstance(
                    Application.class.getClassLoader(),
                    new Class<?>[]{Application.class},
                    (proxy, method, args) -> {
                        if ("postRunnable".equals(method.getName())) {
                            dialogPosted.countDown();
                            return null;
                        }
                        return null;
                    });
                EditorGlobals.editor.headlessFlag = false;
                Gdx.app = appProxy;
                try {
                    RigflowPackerSettings settings = new RigflowPackerSettings();
                    FolderPackingJob job = new FolderPackingJob("hero", settings, dir.getAbsolutePath(),
                        new ProgressTracker() {
                            @Override
                            public void progress(float progress) {
                                if (progress >= 1.0f) {
                                    progressCompleted.countDown();
                                }
                            }
                        }, null, null, inDir.getAbsolutePath());
                    boolean aborted = job.pack();
                    assertTrue("non-writable atlas aborts pack cleanly", aborted);
                    assertEquals("progress reached 1.0 on write error", 0L, progressCompleted.getCount());
                    assertEquals("write error dialog was posted via Gdx.app.postRunnable", 0L, dialogPosted.getCount());
                } finally {
                    EditorGlobals.editor.headlessFlag = prevHeadless;
                    Gdx.app = prevApp;
                }
                return null;
            });
            assertTrue("non-writable existing atlas is still preserved",
                java.util.Arrays.equals(originalBytes, Files.readAllBytes(atlasFile.toPath())));
        } finally {
            atlasFile.setWritable(true);
            TestFixtures.deleteRecursively(dir);
        }
    }

    @Test(timeout = 15000)
    public void editorGlobalsMainThreadDispatchHandlesAsyncExceptions() throws Exception {
        TestFixtures.headless(() -> {
            Application previousApp = Gdx.app;
            boolean previousHeadless = EditorGlobals.commandLine.headless;
            ExecutorService mainMock = Executors.newSingleThreadExecutor();
            Application appProxy = (Application)Proxy.newProxyInstance(
                Application.class.getClassLoader(),
                new Class<?>[]{Application.class},
                (proxy, method, args) -> {
                    if ("postRunnable".equals(method.getName()) && args != null && args.length == 1) {
                        mainMock.execute((Runnable)args[0]);
                        return null;
                    }
                    return null;
                });
            Gdx.app = appProxy;
            try {
                CountDownLatch postedInvoked = new CountDownLatch(1);
                Thread bg = new Thread(() -> EditorGlobals.postToMainThread(() -> {
                    postedInvoked.countDown();
                    throw new IllegalStateException("posted async failure");
                }));
                bg.start();
                bg.join(5000);
                assertFalse("postToMainThread returns cleanly without hanging", bg.isAlive());
                assertTrue("posted task ran on mock main thread", postedInvoked.await(5, TimeUnit.SECONDS));

                EditorGlobals.commandLine.headless = false;
                AtomicReference<Throwable> waitResult = new AtomicReference<>();
                Thread bgWait = new Thread(() -> {
                    try {
                        EditorGlobals.runOnMainThreadAndWait(() -> {
                            throw new IllegalArgumentException("sync wait failure");
                        });
                    } catch (Throwable t) {
                        waitResult.set(t);
                    }
                });
                bgWait.start();
                bgWait.join(5000);
                assertFalse("runOnMainThreadAndWait unblocks even when task throws", bgWait.isAlive());
                assertNotNull("runOnMainThreadAndWait propagates exception", waitResult.get());
                assertTrue("propagated cause preserves original exception",
                    waitResult.get() instanceof RuntimeException
                        && waitResult.get().getCause() instanceof IllegalArgumentException);
            } finally {
                Gdx.app = previousApp;
                EditorGlobals.commandLine.headless = previousHeadless;
                mainMock.shutdownNow();
            }
            return null;
        });
    }

    @Test
    public void audioManagerIsReadyIsVolatile() throws Exception {
        assertTrue("AudioManager.isReady must be volatile for cross-thread polling",
            Modifier.isVolatile(AudioManager.class.getField("isReady").getModifiers()));
    }
}
