package com.ownProject.rigflow.editor.integration;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonWriter;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.backend.PerfRenderProbe;
import com.ownProject.rigflow.editor.export.ExportGif;
import com.ownProject.rigflow.editor.export.ExportOutputType;
import com.ownProject.rigflow.editor.export.ExportScopeType;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import com.ownProject.rigflow.editor.format.SkeletonBinaryExporter;
import com.ownProject.rigflow.editor.format.SkeletonJsonExporter;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.test.GuiApp;
import com.ownProject.rigflow.test.PerfProjectGenerator;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestRunner;
import com.ownProject.rigflow.test.TestFixtures;

import java.awt.EventQueue;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Editor rendering and interaction performance baseline (run manually via {@code ./build.sh gui-test}).
 * It runs only when {@code RIGFLOW_PERF_OUT=<file>} is set;
 * otherwise every method ends with a SkipException so that an ordinary gui-test run does not get longer. The figures are
 * appended to that file, one per line, and printed:
 * <pre>
 * # &lt;date and time&gt; java.version=.. java.vendor=.. os=.. project_sha256=.. input_sha256=..
 * &lt;figure&gt; &lt;value&gt; &lt;unit&gt; [note]
 * </pre>
 * The load is a large synthetic project (test/PerfProjectGenerator): 500 bones, 405 slots, 200 meshes of 400 weighted
 * vertices, 20 animations of 10 s with 1.6 million keys. Real projects are far smaller on purpose: this is a load test.
 * <p>
 * Methods run in name order, and the order matters:
 * <ul>
 * <li>{@code a_launcherStartup}: generates the project (headless editor, so it must run before the editor of this JVM starts),
 *     then starts the real launcher as a child process, 1 cold and 5 warm times, and times it from process start to the
 *     "Started." line the editor logs;</li>
 * <li>{@code b_openLargeProject}: starts the editor of this JVM, opens the project through MainMenu.openProject and
 *     finishProjectLoad (the path of opening a forwarded or dropped project file) 5 times, from the call to the end of the
 *     first frame that follows (render and glFinish);</li>
 * <li>{@code c_playbackRenderTime}: plays the animation with the most keys and times 600 frames of
 *     {@code applicationListener.render()} + {@code glFinish()}, the first 60 dropped;</li>
 * <li>{@code d_gifExport}: exports 3 s of that animation as GIF with ImageExportOperation, as ImageExportGoldenGuiTest does.</li>
 * <li>{@code e_jsonExport}, {@code f_binaryExport}: export the skeleton (nonessential data on, no key clean-up) to JSON and to .rfb with
 *     SkeletonJsonExporter and SkeletonBinaryExporter on the render thread, 5 times each; the _size line also has the SHA-256 of the file.</li>
 * </ul>
 * The launcher jar (and the rigflow.jar next to it) is taken from the folder in the system property rigflow.jars, which
 * build.sh gives its test JVM from RIGFLOW_JARS, and from build/libs without it; so a build of another commit can be timed
 * with RIGFLOW_JARS=<folder>.
 * Run it standalone (never with another test in the same JVM, since {@code a_} starts before the editor initializes):
 * without {@code RIGFLOW_PERF_OUT} every method is a SKIP, so the ordinary gui-test run needs no filter. Another build is timed
 * with RIGFLOW_JARS=&lt;folder&gt; and another JVM for the test process with TEST_JAVA=&lt;path of java&gt;:
 * <pre>
 * RIGFLOW_PERF_OUT=build/perf/jdk25.txt TEST_FILTER=PerfBaselineGuiTest ./build.sh gui-test
 * </pre>
 * The child processes show the launcher's splash window for a moment; nothing in the run needs mouse or keyboard input.
 * Frame times are measured around render() because the render loop caps the frame rate (60 fps) and a wall-clock frame
 * interval would only show that cap.
 */
public class PerfBaselineGuiTest {
    /** The runner's own output: System.out is replaced while the editor packs textures. */
    private static final PrintStream OUT = System.out;
    private static final String OUT_ENV = "RIGFLOW_PERF_OUT";
    private static final String SKIP_MESSAGE = "성능 측정은 RIGFLOW_PERF_OUT을 줄 때만 돈다";

    private static final int STARTUP_WARM_RUNS = 5;
    private static final long STARTUP_TIMEOUT_SECONDS = 120;
    private static final int OPEN_RUNS = 5;
    private static final int PLAYBACK_FRAMES = 600;
    private static final int PLAYBACK_DISCARDED_FRAMES = 60;
    private static final int GIF_RUNS = 3;
    private static final int EXPORT_RUNS = 5;
    private static final int GIF_FRAMES = 90;
    private static final float GIF_FPS = 30.0f;

    private static PerfProjectGenerator.Result project;
    private static File outFile;

    // ------------------------------------------------------------------ a: launcher start, project generation

    @Test(timeout = 3600000)
    public void a_launcherStartup() throws Exception {
        File out = requireOut();
        assertTrue("run this class alone (TEST_FILTER=PerfBaselineGuiTest): the project is generated with a headless editor and "
                + "the editor of this JVM must not have started", EditorGlobals.ui == null);
        File repo = repositoryRoot();
        // The jars folder: -Drigflow.jars (build.sh run_tests: RIGFLOW_JARS, e.g. a build of an earlier commit to compare with), else build/libs.
        String jarsProperty = System.getProperty("rigflow.jars");
        File jars = jarsProperty != null && !jarsProperty.isEmpty() ? new File(jarsProperty) : new File(repo, "build/libs");
        File jar = new File(jars, "rigflow-launcher.jar");
        assertTrue("rigflow-launcher.jar exists in the jars folder " + jars + " (./build.sh all, or RIGFLOW_JARS=<folder>): " + jar, jar.isFile());
        assertTrue("rigflow.jar exists next to the launcher in " + jars + " (./build.sh all, or RIGFLOW_JARS=<folder>)", new File(jar.getParentFile(), "rigflow.jar").isFile());

        // The load: generated fresh in build/perf/work (ignored by git), the same folder every time because the project
        // file records its own path (so project_sha256 compares between runs on the same checkout; input_sha256 does not
        // depend on the location).
        File work = new File(repo, "build/perf/work");
        TestFixtures.deleteRecursively(work);
        assertTrue("work folder " + work, work.mkdirs());
        project = PerfProjectGenerator.generate(work, new PerfProjectGenerator.Config());
        assertEquals("import warnings of the generated project", "", project.warnings);
        System.gc();

        String date = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss").format(new Date());
        emit(out, "# " + date + " java.version=" + System.getProperty("java.version") + " java.vendor=" + System.getProperty("java.vendor")
                + " os=" + System.getProperty("os.name") + " " + System.getProperty("os.version") + " " + System.getProperty("os.arch")
                + " project_sha256=" + project.projectSha256 + " input_sha256=" + project.inputSha256);
        emit(out, "# generate_time " + project.generateMillis + " ms (project generation, not a baseline figure)");
        for (String line : project.lines()) emit(out, line);

        // Startup of the real launcher, started as a user would start it (java -jar rigflow-launcher.jar). A user.home of its own:
        // preferences, the single-instance lock (<user.home>/Rigflow/.rigflow.lock) and the IPC file are in it, so a running
        // editor of the user is neither affected nor asked to open anything. The extracted natives are not: they go to
        // %TEMP%\.rigflow\<user> (the first candidate of SafeTempFiles), so "cold" below is cold for the preferences only and
        // does not necessarily include extracting the native libraries. No project is passed to the
        // launcher, which is the only case where it would forward to another instance.
        File home = Files.createTempDirectory("rigflow-perf-home").toFile();
        try {
            long cold = launchOnce(repo, jar, home);
            emit(out, "startup_cold " + cold + " ms empty user.home, first start");
            List<Long> warm = new ArrayList<>();
            for (int i = 1; i <= STARTUP_WARM_RUNS; i++) {
                long millis = launchOnce(repo, jar, home);
                warm.add(millis);
                emit(out, "startup_warm_run" + i + " " + millis + " ms");
            }
            emit(out, "startup_warm_median " + medianLong(warm) + " ms n=" + warm.size());
            emit(out, "startup_warm_min " + Collections.min(warm) + " ms n=" + warm.size());
            emit(out, "startup_warm_max " + Collections.max(warm) + " ms n=" + warm.size());
        } finally {
            TestFixtures.deleteRecursively(home);
        }
    }

    /** One start of the launcher: milliseconds from ProcessBuilder.start() to the "Started." line on its stdout. The process is ended afterwards. */
    private static long launchOnce(File repo, File jar, File home) throws Exception {
        File java = new File(new File(System.getProperty("java.home"), "bin"), System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java");
        List<String> command = Arrays.asList(java.getPath(), "-Drigflow.test.hiddenWindow=true", "-Duser.home=" + home.getAbsolutePath(),
                "-Duser.language=en", "-Duser.country=US", "-Dhttp.proxyHost=127.0.0.1", "-Dhttp.proxyPort=9", "-Dhttps.proxyHost=127.0.0.1",
                "-Dhttps.proxyPort=9", "-jar", jar.getPath());
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(repo);
        builder.environment().put("ALSOFT_DRIVERS", "null"); // OpenAL Soft's silent output, as in ./build.sh gui-test

        StringBuilder stdout = new StringBuilder(), stderr = new StringBuilder();
        CountDownLatch done = new CountDownLatch(1); // "Started." seen, or the process ended
        AtomicLong startedAt = new AtomicLong();
        long begin = System.nanoTime();
        Process process = builder.start();
        Thread outReader = pump(process.getInputStream(), stdout, line -> {
            if (line.contains("Started.") && startedAt.compareAndSet(0, System.nanoTime())) done.countDown();
        });
        Thread errReader = pump(process.getErrorStream(), stderr, null);
        Thread exitWatcher = new Thread(() -> {
            try {
                process.waitFor();
            } catch (InterruptedException ignored) {
                return;
            }
            done.countDown();
        }, "perf-launcher-exit");
        exitWatcher.setDaemon(true);
        exitWatcher.start();
        try {
            boolean signalled = done.await(STARTUP_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            long started = startedAt.get();
            if (started == 0) {
                String why = signalled ? "the launcher ended with exit code " + exitCodeOf(process) + " without logging it"
                        : "no \"Started.\" within " + STARTUP_TIMEOUT_SECONDS + " s";
                fail("launcher start: " + why + "\n--- stdout (end) ---\n" + tail(stdout) + "\n--- stderr (end) ---\n" + tail(stderr));
            }
            return Math.round((started - begin) / 1e6);
        } finally {
            process.destroy();
            if (!process.waitFor(10, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                assertTrue("the launcher process ended after destroyForcibly", process.waitFor(10, TimeUnit.SECONDS));
            }
            outReader.join(2000);
            errReader.join(2000);
        }
    }

    private static String exitCodeOf(Process process) {
        try {
            return Integer.toString(process.exitValue());
        } catch (IllegalThreadStateException e) {
            return "(still running)";
        }
    }

    private interface LineListener {
        void line(String line);
    }

    /** Reads a child's output until it closes, keeping the last few KB for a failure message. */
    private static Thread pump(InputStream in, StringBuilder tail, LineListener listener) {
        Thread thread = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, Charset.defaultCharset()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    synchronized (tail) {
                        tail.append(line).append('\n');
                        if (tail.length() > 8000) tail.delete(0, tail.length() - 4000);
                    }
                    if (listener != null) listener.line(line);
                }
            } catch (java.io.IOException ignored) {
                // the process was ended
            }
        }, "perf-launcher-output");
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    private static String tail(StringBuilder text) {
        synchronized (text) {
            return text.length() > 3000 ? text.substring(text.length() - 3000) : text.toString();
        }
    }

    // ------------------------------------------------------------------ b: open the large project

    @Test(timeout = 3600000)
    public void b_openLargeProject() throws Exception {
        File out = requireOut();
        requireProject();
        GuiApp.startEditing();
        FileHandle file = new FileHandle(project.projectFile);
        PerfRenderProbe probe = onRenderThread("installing the probe", 30000, PerfRenderProbe::install);
        List<Long> micros = new ArrayList<>();
        try {
            for (int run = 1; run <= OPEN_RUNS; run++) {
                long[] callNanos = new long[1];
                // The call (and the load inside it) runs on the render thread; the probe times from its start to the end of the frame after it.
                boolean opened = onRenderThread("opening the project, run " + run, 1800000, () -> {
                    long begin = System.nanoTime();
                    probe.measureNextFrame(begin);
                    boolean ok = EditorGlobals.ui.mainMenu.openProject(file);
                    if (ok) EditorGlobals.ui.mainMenu.finishProjectLoad(file, false, false);
                    callNanos[0] = System.nanoTime() - begin;
                    return ok;
                });
                assertTrue("MainMenu.openProject opened " + file, opened);
                long frameNanos = probe.awaitNextFrame(300000);
                assertTrue("a frame was drawn after opening (run " + run + ")", frameNanos >= 0);
                GuiApp.checkErrors();
                assertLoaded();
                long millis = Math.round(frameNanos / 1e6);
                micros.add(frameNanos / 1000);
                emit(out, "open_project_first_frame_run" + run + " " + millis + " ms" + (run == 1 ? " first run (JIT warm-up)" : "") + " open call alone " + Math.round(callNanos[0] / 1e6) + " ms");
            }
        } finally {
            onRenderThread("removing the probe", 30000, () -> {
                probe.uninstall();
                return null;
            });
        }
        List<Long> all = micros, rest = micros.subList(1, micros.size());
        emit(out, "open_project_first_frame_median " + millis(medianLong(all)) + " ms n=" + all.size() + " all runs");
        emit(out, "open_project_first_frame_min " + millis(Collections.min(all)) + " ms n=" + all.size() + " all runs");
        emit(out, "open_project_first_frame_max " + millis(Collections.max(all)) + " ms n=" + all.size() + " all runs");
        emit(out, "open_project_first_frame_median_after_first " + millis(medianLong(rest)) + " ms n=" + rest.size() + " runs 2-" + all.size());
        emit(out, "open_project_first_frame_min_after_first " + millis(Collections.min(rest)) + " ms n=" + rest.size() + " runs 2-" + all.size());
        emit(out, "open_project_first_frame_max_after_first " + millis(Collections.max(rest)) + " ms n=" + rest.size() + " runs 2-" + all.size());
    }

    // ------------------------------------------------------------------ c: render time during playback

    @Test(timeout = 3600000)
    public void c_playbackRenderTime() throws Exception {
        File out = requireOut();
        requireProject();
        GuiApp.startEditing();
        ensureLoaded();

        // Select the animation with the most keys, enter animate mode, loop, play forward, and time the frames from the first one.
        Object[] started = onRenderThread("starting playback", 1800000, () -> {
            SkeletonModel skeleton = EditorGlobals.editor.project.skeletons.first();
            AnimationModel longest = longestAnimation(skeleton);
            longest.setSelected(true);
            if (!EditorGlobals.editor.animateMode) EditorGlobals.ui.topBar.setupButton.toggle();
            assertTrue("animate mode is on", EditorGlobals.editor.animateMode);
            if (!EditorGlobals.ui.dopesheet.dopesheet.timeline.repeatButton.isChecked()) EditorGlobals.ui.dopesheet.dopesheet.timeline.repeatButton.setChecked(true);
            EditorGlobals.ui.dopesheet.dopesheet.timeline.setCurrentFrame(0.0f);
            PerfRenderProbe probe = PerfRenderProbe.install();
            probe.measureFrames(PLAYBACK_DISCARDED_FRAMES + PLAYBACK_FRAMES);
            EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton.setChecked(true);
            assertTrue("the editor is playing", EditorGlobals.editor.isPlayingAnimation());
            return new Object[]{probe, longest.name, keysOf(longest)};
        });
        PerfRenderProbe probe = (PerfRenderProbe)started[0];
        long[] samples;
        try {
            samples = probe.awaitFrames(600000);
            assertNotNull("the frames were rendered (got " + probe.framesMeasured() + " of " + (PLAYBACK_DISCARDED_FRAMES + PLAYBACK_FRAMES) + ")", samples);
        } finally {
            onRenderThread("stopping playback", 60000, () -> {
                EditorGlobals.ui.dopesheet.dopesheet.timeline.playForwardButton.setChecked(false);
                probe.uninstall();
                return null;
            });
        }
        GuiApp.checkErrors();

        int[] window = onRenderThread("reading the window", 30000, () -> new int[]{Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight(),
                EditorGlobals.advancedPrefs.msaa, glSamples()});
        long[] kept = Arrays.copyOfRange(samples, PLAYBACK_DISCARDED_FRAMES, samples.length);
        long[] sorted = kept.clone();
        Arrays.sort(sorted);
        double sum = 0;
        for (long v : kept) sum += v;
        String note = "n=" + kept.length + " frames after the first " + PLAYBACK_DISCARDED_FRAMES + " animation=" + started[1] + " keys=" + started[2];
        emit(out, "playback_render_mean " + ms(sum / kept.length) + " ms " + note);
        emit(out, "playback_render_median " + ms(percentile(sorted, 0.5)) + " ms " + note);
        emit(out, "playback_render_p95 " + ms(percentile(sorted, 0.95)) + " ms nearest rank, " + note);
        emit(out, "playback_render_max " + ms(sorted[sorted.length - 1]) + " ms (not smoothed) " + note);
        emit(out, "playback_backbuffer " + window[0] + "x" + window[1] + " pixels");
        emit(out, "playback_msaa " + window[2] + " samples preference (advanced prefs), framebuffer GL_SAMPLES=" + window[3]);
    }

    private static int glSamples() {
        try {
            java.nio.IntBuffer buffer = com.badlogic.gdx.utils.BufferUtils.newIntBuffer(16);
            Gdx.gl.glGetIntegerv(0x80A9, buffer); // GL_SAMPLES
            return buffer.get(0);
        } catch (Throwable t) {
            return -1;
        }
    }

    // ------------------------------------------------------------------ d: GIF export

    @Test(timeout = 3600000)
    public void d_gifExport() throws Exception {
        File out = requireOut();
        requireProject();
        GuiApp.startEditing();
        ensureLoaded();

        String[] names = onRenderThread("reading the project", 60000, () -> {
            SkeletonModel skeleton = EditorGlobals.editor.project.skeletons.first();
            return new String[]{skeleton.name, longestAnimation(skeleton).name};
        });
        File gif = new File(project.dir, "perf-export.gif");
        ExportGif settings = new ExportGif(); // what the export dialog's defaults give, apart from the range and the frame rate
        settings.output = gif.getAbsolutePath();
        settings.exportType = "animation";
        settings.skeletonType = ExportScopeType.single;
        settings.skeleton = names[0];
        settings.animationType = ExportScopeType.single;
        settings.animation = names[1];
        settings.skinType = ExportScopeType.current;
        settings.outputType = ExportOutputType.singleFile;
        settings.renderImages = true;
        settings.renderBones = false;
        settings.renderOthers = false;
        settings.linearFiltering = true;
        settings.msaa = onRenderThread("reading the preferences", 30000, () -> EditorGlobals.advancedPrefs.msaa);
        settings.scale = 100.0f; // percent: scale 1
        settings.pad = true;
        settings.fps = GIF_FPS;
        settings.rangeStart = 0;
        settings.rangeEnd = GIF_FRAMES - 1; // frames 0..89 at 30 fps: 0 to 3 s
        settings.colors = 256;
        settings.colorDither = 50.0f;
        settings.alphaThreshold = 8;
        settings.alphaDither = 40.0f;
        settings.transparency = true;
        settings.background = null;
        settings.quality = 8;
        settings.repeat = 0;

        List<Long> micros = new ArrayList<>();
        long gifBytes = -1;
        int frames = -1, width = -1, height = -1;
        for (int run = 1; run <= GIF_RUNS; run++) {
            gif.delete();
            long setupBegin = System.nanoTime();
            ImageExportOperation operation = onRenderThread("preparing the export, run " + run, 1800000, () -> new ImageExportOperation(settings, false, 0));
            long setupNanos = System.nanoTime() - setupBegin;
            assertEquals("frames the export renders", GIF_FRAMES, operation.frameCount);
            long begin = System.nanoTime();
            operation.runExport(new StringBuilder()); // on this (background) thread; the frames are rendered on the render thread
            long nanos = System.nanoTime() - begin;
            GuiApp.checkErrors();
            assertTrue("GIF written: " + gif, gif.isFile() && gif.length() > 0);
            gifBytes = gif.length();
            frames = operation.frameCount;
            width = operation.maxOutputWidth;
            height = operation.maxOutputHeight;
            micros.add(nanos / 1000);
            emit(out, "gif_export_run" + run + " " + Math.round(nanos / 1e6) + " ms runExport wall clock; ImageExportOperation constructor " + Math.round(setupNanos / 1e6) + " ms");
        }
        emit(out, "gif_export_median " + millis(medianLong(micros)) + " ms n=" + micros.size() + " runExport wall clock, " + frames + " frames " + width + "x" + height + " animation=" + names[1]);
        emit(out, "gif_export_min " + millis(Collections.min(micros)) + " ms n=" + micros.size());
        emit(out, "gif_export_max " + millis(Collections.max(micros)) + " ms n=" + micros.size());
        emit(out, "gif_export_size " + gifBytes + " bytes " + frames + " frames " + width + "x" + height);
        gif.delete();
    }

    // ------------------------------------------------------------------ e, f: skeleton export to JSON and to the binary format

    /**
     * The JSON export of the skeleton of the large project (nonessential data on, no key clean-up), as the export dialog calls it:
     * SkeletonJsonExporter.exportSkeleton on the render thread. The figure is the call alone; the file's SHA-256 is written next to
     * it, so that the output of a build before a change of the export can be compared byte for byte with the output after it.
     */
    @Test(timeout = 3600000)
    public void e_jsonExport() throws Exception {
        exportSkeleton("json_export", false);
    }

    /** The same for the binary (.rfb) export (SkeletonBinaryExporter.exportTo). */
    @Test(timeout = 3600000)
    public void f_binaryExport() throws Exception {
        exportSkeleton("binary_export", true);
    }

    private static void exportSkeleton(String metric, boolean binary) throws Exception {
        File out = requireOut();
        requireProject();
        GuiApp.startEditing();
        ensureLoaded();

        File file = new File(project.dir, "perf-export." + (binary ? "rfb" : "json"));
        List<Long> micros = new ArrayList<>();
        String sha256 = null;
        long fileBytes = -1;
        for (int run = 1; run <= EXPORT_RUNS; run++) {
            file.delete();
            long[] nanos = new long[1];
            onRenderThread("exporting the skeleton, run " + run, 1800000, () -> {
                SkeletonModel skeleton = EditorGlobals.editor.project.skeletons.first();
                StringBuilder report = new StringBuilder();
                long begin = System.nanoTime();
                if (binary) SkeletonBinaryExporter.INSTANCE.exportTo(skeleton, new FileHandle(file), true, false, report);
                else new SkeletonJsonExporter().exportSkeleton(skeleton, new FileHandle(file), JsonWriter.OutputType.json, false, true, false, report);
                nanos[0] = System.nanoTime() - begin;
                return null;
            });
            GuiApp.checkErrors();
            assertTrue("skeleton file written: " + file, file.isFile() && file.length() > 0);
            String hash = sha256Of(file);
            if (sha256 == null) sha256 = hash;
            assertEquals("the output of run " + run + " is the output of run 1 (SHA-256)", sha256, hash);
            fileBytes = file.length();
            micros.add(nanos[0] / 1000);
            emit(out, metric + "_run" + run + " " + Math.round(nanos[0] / 1e6) + " ms export call wall clock" + (run == 1 ? " first run (JIT warm-up)" : ""));
        }
        List<Long> all = micros, rest = micros.subList(1, micros.size());
        emit(out, metric + "_median " + millis(medianLong(all)) + " ms n=" + all.size() + " all runs");
        emit(out, metric + "_min " + millis(Collections.min(all)) + " ms n=" + all.size() + " all runs");
        emit(out, metric + "_max " + millis(Collections.max(all)) + " ms n=" + all.size() + " all runs");
        emit(out, metric + "_median_after_first " + millis(medianLong(rest)) + " ms n=" + rest.size() + " runs 2-" + all.size());
        emit(out, metric + "_min_after_first " + millis(Collections.min(rest)) + " ms n=" + rest.size() + " runs 2-" + all.size());
        emit(out, metric + "_max_after_first " + millis(Collections.max(rest)) + " ms n=" + rest.size() + " runs 2-" + all.size());
        emit(out, metric + "_size " + fileBytes + " bytes sha256=" + sha256 + " nonessential=true cleanUp=false");
        file.delete();
    }

    private static String sha256Of(File file) throws Exception {
        java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
        StringBuilder hex = new StringBuilder();
        for (byte b : digest.digest(Files.readAllBytes(file.toPath()))) hex.append(String.format("%02x", b));
        return hex.toString();
    }

    // ------------------------------------------------------------------ the project in the editor

    private static void requireProject() {
        assertNotNull("the project generated by a_launcherStartup (it runs first in this class; do not run b, c or d alone)", project);
    }

    private static void ensureLoaded() throws Exception {
        boolean loaded = onRenderThread("checking the project", 60000, () -> isLoaded());
        if (loaded) return;
        FileHandle file = new FileHandle(project.projectFile);
        assertTrue("project opened", onRenderThread("opening the project", 1800000, () -> {
            boolean ok = EditorGlobals.ui.mainMenu.openProject(file);
            if (ok) EditorGlobals.ui.mainMenu.finishProjectLoad(file, false, false);
            return ok;
        }));
        GuiApp.settle();
        assertLoaded();
    }

    private static boolean isLoaded() {
        return EditorGlobals.editor.project.skeletons.size == 1 && EditorGlobals.editor.project.skeletons.first().bones.size == project.bones
                && EditorGlobals.editor.project.skeletons.first().animations.size == project.animations;
    }

    private static void assertLoaded() throws Exception {
        assertTrue("the opened project is the generated one (" + project.bones + " bones, " + project.animations + " animations)",
                onRenderThread("checking the project", 60000, () -> isLoaded()));
    }

    private static AnimationModel longestAnimation(SkeletonModel skeleton) {
        AnimationModel best = null;
        long bestKeys = -1;
        for (AnimationModel animation : skeleton.animations) {
            long keys = keysOf(animation);
            if (keys > bestKeys) {
                bestKeys = keys;
                best = animation;
            }
        }
        assertNotNull("the project has animations", best);
        return best;
    }

    private static long keysOf(AnimationModel animation) {
        long keys = 0;
        for (TimelineGroupModel group : animation.timelineGroups)
            for (TimelineModel timeline : group.timelines) keys += timeline.keys.size;
        return keys;
    }

    // ------------------------------------------------------------------ the render thread, with a limit that fits a load

    /** Like GuiApp.ui, but with a limit in line with a load of seconds or minutes instead of 30 s. */
    private static <T> T onRenderThread(String what, long timeoutMillis, Callable<T> task) throws Exception {
        if (EventQueue.isDispatchThread()) return task.call();
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        CountDownLatch done = new CountDownLatch(1);
        EventQueue.invokeLater(() -> {
            try {
                result.set(task.call());
            } catch (Throwable t) {
                error.set(t);
            } finally {
                done.countDown();
            }
        });
        if (!done.await(timeoutMillis, TimeUnit.MILLISECONDS)) {
            AssertionError hung = new AssertionError("the render thread did not finish " + what + " within " + timeoutMillis + " ms; its stack is attached");
            for (java.util.Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet())
                if (e.getKey().getName().startsWith("AWT-EventQueue")) hung.setStackTrace(e.getValue());
            throw hung;
        }
        if (error.get() != null) {
            if (error.get() instanceof AssertionError) throw (AssertionError)error.get();
            throw new RuntimeException(what + " failed", error.get());
        }
        return result.get();
    }

    // ------------------------------------------------------------------ output and statistics

    private static File requireOut() {
        String value = System.getenv(OUT_ENV);
        if (value == null || value.isEmpty()) throw new TestRunner.SkipException(SKIP_MESSAGE);
        if (outFile == null) {
            outFile = new File(value).getAbsoluteFile();
            File parent = outFile.getParentFile();
            if (parent != null) parent.mkdirs();
        }
        return outFile;
    }

    private static void emit(File out, String line) throws Exception {
        Files.write(out.toPath(), Collections.singletonList(line), Charset.forName("UTF-8"), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        OUT.println("[perf] " + line);
        OUT.flush();
    }

    /** The checkout this class was compiled in: the folder with build.sh above build/classes/test (or above the working directory). */
    private static File repositoryRoot() throws Exception {
        List<File> starts = new ArrayList<>();
        try {
            starts.add(new File(PerfBaselineGuiTest.class.getProtectionDomain().getCodeSource().getLocation().toURI()));
        } catch (Exception ignored) {
            // no code source: use the working directory
        }
        starts.add(new File("").getAbsoluteFile());
        for (File start : starts)
            for (File dir = start; dir != null; dir = dir.getParentFile())
                if (new File(dir, "build.sh").isFile() && new File(dir, "src/app").isDirectory()) return dir;
        throw new AssertionError("the repository root (a folder with build.sh and src/app) was not found above " + starts);
    }

    private static long medianLong(List<Long> values) {
        List<Long> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int n = sorted.size();
        return n % 2 == 1 ? sorted.get(n / 2) : Math.round((sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2.0);
    }

    /** Nearest-rank percentile of sorted values (p in 0..1); for p = 0.5 with an even count, the mean of the middle two. */
    private static double percentile(long[] sorted, double p) {
        int n = sorted.length;
        if (p == 0.5 && n % 2 == 0) return (sorted[n / 2 - 1] + sorted[n / 2]) / 2.0;
        int rank = (int)Math.ceil(p * n);
        return sorted[Math.max(1, Math.min(n, rank)) - 1];
    }

    /** Milliseconds with three decimals from nanoseconds. */
    private static String ms(double nanos) {
        return String.format(java.util.Locale.ROOT, "%.3f", nanos / 1e6);
    }

    /** Milliseconds as a whole number from microseconds. */
    private static long millis(long micros) {
        return Math.round(micros / 1000.0);
    }
}
