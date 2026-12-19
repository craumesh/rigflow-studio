package org.rigflow.editor.integration;

import org.rigflow.editor.integration.LauncherSmokeTest.Child;
import org.rigflow.test.OwnedProcesses;
import org.rigflow.test.Test;
import org.rigflow.test.TestRunner;
import org.rigflow.test.GoldenCompare;
import org.rigflow.test.TestFixtures;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.nio.file.ClosedWatchServiceException;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.rigflow.test.Assert.*;

/**
 * Smoke tests for the distribution folder produced by ./build.sh dist: the jlink runtime,
 * the two jars, fonts/ and the two launch scripts. Runs only with {@code ./build.sh dist-smoke} (-Drigflow.dist=<folder>);
 * every other run skips all three cases. Each case copies the distribution (c_: only runtime/) to a folder whose name has
 * Korean letters and a space ("배포 시험 RigFlow"), runs it there with no Java on PATH (every PATH folder that has java.exe is
 * dropped, JAVA_HOME is removed), and ends what it started from the copied runtime when it is done. The user.home of every
 * child is a temporary folder of its own (a plain ASCII path), given with JDK_JAVA_OPTIONS because the scripts take no JVM
 * options.
 * <p>
 * The cases:
 * <ul>
 * <li>{@code a_}: RigFlow-console.bat --export (command-line mode through the script): exit code 0, "Complete.", the JSON
 *     equals the golden file, stderr has exactly one line "NOTE: Picked up JDK_JAVA_OPTIONS: ..." (so the options, and the
 *     isolated user.home, were applied) and otherwise only lines that known-warnings.txt allows, and rigflow.log is in the
 *     temporary user.home;</li>
 * <li>{@code b_}: RigFlow.bat starts the editor (javaw, hidden window, Korean locale so the fonts/ of the distribution are read,
 *     the Access Bridge assistive technology property so jdk.accessibility is needed). The editor creates the file
 *     -Drigflow.test.startedFile after its "Started." line; rigflow.log of the temporary user.home must then have no
 *     line with WARNING, 경고, SEVERE or 심각. The editor is a real one: the launcher's splash window shows on the user's
 *     screen for a moment;</li>
 * <li>{@code c_}: the copied runtime maps its CDS archive: {@code java -Xshare:on -version} exits with 0.</li>
 * </ul>
 */
public class DistSmokeTest {
    private static final String COPY_NAME = selectCopyName();

    /**
     * Picks a folder name with spaces and non-ASCII characters representable in the OS ANSI codepage
     * ({@code native.encoding}), because OpenJDK's Windows {@code java.exe} locates {@code java.dll}
     * via the ANSI path APIs. Uses Korean on Korean Windows (MS949/UTF-8) and Latin-1 on English Windows (Cp1252).
     */
    private static String selectCopyName() {
        String enc = System.getProperty("native.encoding", "UTF-8");
        java.nio.charset.Charset cs = java.nio.charset.Charset.forName(enc);
        for (String candidate : new String[]{"배포 시험 RigFlow", "Café Test RigFlow"}) {
            if (cs.newEncoder().canEncode(candidate)) {
                return candidate;
            }
        }
        return "Dist Test RigFlow";
    }
    private static final String[] PROXY_OPTIONS = {"-Dhttp.proxyHost=127.0.0.1", "-Dhttp.proxyPort=9", "-Dhttps.proxyHost=127.0.0.1", "-Dhttps.proxyPort=9"};
    private static final String[] WARNING_WORDS = {"WARNING", "경고", "SEVERE", "심각"};

    // ------------------------------------------------------------------ the cases

    @Test(timeout = LauncherSmokeTest.ONE_CHILD_TEST_TIMEOUT)
    public void a_consoleScriptRunsCommandLineMode() throws Exception {
        File dist = distDir();
        File plain = plainTempDir("rigflow-dist-console");
        File copyRoot = TestFixtures.tempDir("rigflow-dist-copy");
        File copy = new File(copyRoot, COPY_NAME);
        try {
            copyTree(dist, copy);
            OwnedProcesses.registerFolder(new File(copy, "runtime/bin"));
            File project = new File(plain, "baseline-project.rigflow");
            Files.write(project.toPath(), TestFixtures.resourceBytes("/fixtures/golden/baseline-project.rigflow"));
            File settings = new File(plain, "export-json.json");
            Files.write(settings.toPath(), LauncherSmokeTest.JSON_SETTINGS.getBytes(StandardCharsets.UTF_8));
            File home = new File(plain, "home");
            File out = new File(plain, "out");
            assertTrue("home folder " + home, home.isDirectory() || home.mkdirs());

            List<String> options = new ArrayList<>();
            options.add("-Duser.home=" + slashes(home));
            options.addAll(Arrays.asList(PROXY_OPTIONS));
            String jdkJavaOptions = String.join(" ", options);

            ProcessBuilder builder = scriptBuilder(new File(copy, "RigFlow-console.bat"),
                    Arrays.asList("--input", project.getAbsolutePath(), "--output", out.getAbsolutePath(), "--export", settings.getAbsolutePath()), plain, jdkJavaOptions);
            Child child = LauncherSmokeTest.runChild(builder);

            assertTrue("RigFlow-console.bat --export exit code " + child.exit + ": " + child.command + "\n--- stdout (end) ---\n" + child.stdoutTail()
                    + "\n--- stderr (end) ---\n" + child.stderrTail(), child.exit == 0);
            assertTrue("stdout has \"Complete.\"\n--- stdout (end) ---\n" + child.stdoutTail(), child.stdout().contains("Complete."));

            String note = "NOTE: Picked up JDK_JAVA_OPTIONS: " + jdkJavaOptions;
            int notes = 0;
            for (String line : child.stderr().split("\n")) if (line.trim().equals(note)) notes++;
            assertEquals("lines \"" + note + "\" on stderr (the options were not applied when 0)\n--- stderr (end) ---\n" + child.stderrTail(), 1, notes);
            child.assertStderrOnlyKnownWarningsAnd(note);

            File log = new File(new File(home, LauncherSmokeTest.dataDirName()), "rigflow.log");
            assertTrue("rigflow.log " + log + " is in the temporary user.home (the user.home option did not apply when it is missing)", log.isFile());

            File json = new File(out, "skeleton.json");
            assertTrue(json + " written by --export; files: " + String.join(", ", names(out)) + "\n--- stdout (end) ---\n" + child.stdoutTail(), json.isFile());
            String diff = GoldenCompare.diffJson(TestFixtures.golden("full-skeleton.export.json"), Files.readAllBytes(json.toPath()));
            assertTrue("skeleton.json of RigFlow-console.bat differs from golden/full-skeleton.export.json: " + diff, diff == null);
        } finally {
            try {
                cleanUp(new File(copy, "runtime/bin"), copyRoot);
            } finally {
                TestFixtures.deleteRecursively(plain);
            }
        }
    }

    @Test(timeout = LauncherSmokeTest.TWO_CHILDREN_TEST_TIMEOUT)
    public void b_windowScriptStartsTheEditor() throws Exception {
        File dist = distDir();
        File plain = plainTempDir("rigflow-dist-window");
        File copyRoot = TestFixtures.tempDir("rigflow-dist-copy");
        File copy = new File(copyRoot, COPY_NAME);
        File startedDir = new File(plain, "started");
        File started = new File(startedDir, "started");
        File home = new File(plain, "home");
        File runtimeBin = new File(copy, "runtime/bin");
        WatchService watcher = null;
        try {
            copyTree(dist, copy);
            OwnedProcesses.registerFolder(new File(copy, "runtime/bin"));
            assertTrue("started folder " + startedDir, startedDir.isDirectory() || startedDir.mkdirs());
            assertTrue("home folder " + home, home.isDirectory() || home.mkdirs());
            Path binReal = runtimeBin.toPath().toRealPath();

            List<String> options = new ArrayList<>(Arrays.asList("-Drigflow.test.hiddenWindow=true", "-Duser.home=" + slashes(home),
                    "-Duser.language=ko", "-Duser.country=KR"));
            options.addAll(Arrays.asList(PROXY_OPTIONS));
            options.add("-Djavax.accessibility.assistive_technologies=com.sun.java.accessibility.AccessBridge");
            options.add("-Drigflow.test.startedFile=" + slashes(started));

            // (1) the watch is registered before the editor can create the file
            watcher = FileSystems.getDefault().newWatchService();
            startedDir.toPath().register(watcher, StandardWatchEventKinds.ENTRY_CREATE);
            CountDownLatch done = new CountDownLatch(1);
            Thread watchThread = watchForFile(watcher, started.getName(), done);

            // (2) the script ends right after "start" made javaw; its output goes nowhere because javaw holds the pipes until it ends
            ProcessBuilder builder = scriptBuilder(new File(copy, "RigFlow.bat"), Arrays.<String>asList(), plain, String.join(" ", options));
            builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);
            builder.redirectError(ProcessBuilder.Redirect.DISCARD);
            Process cmd = builder.start();
            boolean scriptEnded = false;
            try {
                scriptEnded = cmd.waitFor(LauncherSmokeTest.CHILD_LIMIT_SECONDS, TimeUnit.SECONDS);
            } finally {
                if (!scriptEnded) {
                    cmd.descendants().forEach(ProcessHandle::destroy);
                    cmd.destroy();
                }
            }
            assertTrue("RigFlow.bat did not end within " + LauncherSmokeTest.CHILD_LIMIT_SECONDS + " s and was ended", scriptEnded);

            // (3) javaw of the copied runtime, found once
            List<ProcessHandle> javaw = findProcesses(binReal, "javaw.exe");
            if (javaw.isEmpty() && !started.exists()) {
                fail("no javaw.exe of " + runtimeBin + " is running and " + started + " does not exist: the editor ended before \"Started.\" (RigFlow.bat exit code "
                        + cmd.exitValue() + ")\n--- rigflow.log (end) ---\n" + logTail(home));
            }
            // (4), (5) the file exists already, or one of two signals ends the wait: the file is created, or javaw ends
            if (!started.exists()) {
                for (ProcessHandle handle : javaw) handle.onExit().thenRun(done::countDown);
                done.await(LauncherSmokeTest.CHILD_LIMIT_SECONDS, TimeUnit.SECONDS);
            }
            // (6)
            if (!started.exists()) {
                boolean alive = false;
                for (ProcessHandle handle : javaw) alive |= handle.isAlive();
                fail("no " + started + " within " + LauncherSmokeTest.CHILD_LIMIT_SECONDS + " s; javaw.exe " + (alive ? "still runs (the editor did not reach \"Started.\")"
                        : "has ended before \"Started.\"") + "\n--- rigflow.log (end) ---\n" + logTail(home));
            }
            watchThread.interrupt();

            File log = new File(new File(home, LauncherSmokeTest.dataDirName()), "rigflow.log");
            assertTrue("rigflow.log " + log + " is in the temporary user.home", log.isFile());
            List<String> hits = new ArrayList<>();
            for (String line : new String(Files.readAllBytes(log.toPath()), StandardCharsets.UTF_8).split("\r?\n")) {
                for (String word : WARNING_WORDS) {
                    if (line.contains(word)) {
                        hits.add(line);
                        break;
                    }
                }
            }
            assertTrue("rigflow.log of the editor started by RigFlow.bat has " + hits.size() + " line(s) with WARNING, 경고, SEVERE or 심각:\n  "
                    + String.join("\n  ", hits) + "\n--- rigflow.log (end) ---\n" + logTail(home), hits.isEmpty());
        } finally {
            try {
                if (watcher != null) watcher.close();
            } finally {
                try {
                    cleanUp(runtimeBin, copyRoot);
                } finally {
                    TestFixtures.deleteRecursively(plain);
                }
            }
        }
    }

    @Test(timeout = LauncherSmokeTest.ONE_CHILD_TEST_TIMEOUT)
    public void c_copiedRuntimeMapsCdsArchive() throws Exception {
        File dist = distDir();
        File copyRoot = TestFixtures.tempDir("rigflow-dist-copy");
        File copy = new File(copyRoot, COPY_NAME);
        try {
            copyTree(new File(dist, "runtime"), new File(copy, "runtime"));
            OwnedProcesses.registerFolder(new File(copy, "runtime/bin"));
            File java = new File(copy, "runtime/bin/java.exe");
            assertTrue(java + " exists in the copy", java.isFile());
            ProcessBuilder builder = new ProcessBuilder(java.getAbsolutePath(), "-Xshare:on", "-version");
            builder.directory(copyRoot);
            isolateJava(builder);
            Child child = LauncherSmokeTest.runChild(builder);
            // -Xshare:on does not start the JVM when the CDS archive cannot be mapped
            assertTrue(java + " -Xshare:on -version exit code " + child.exit + " (the CDS archive of the copied runtime is not mapped)\n--- stdout (end) ---\n"
                    + child.stdoutTail() + "\n--- stderr (end) ---\n" + child.stderrTail(), child.exit == 0);
        } finally {
            cleanUp(new File(copy, "runtime/bin"), copyRoot);
        }
    }

    // ------------------------------------------------------------------ helpers

    private static File distDir() {
        String dist = System.getProperty("rigflow.dist");
        if (dist == null || dist.isEmpty()) throw new TestRunner.SkipException("-Drigflow.dist (./build.sh dist-smoke)");
        File dir = new File(dist);
        assertTrue("-Drigflow.dist " + dir + " is a folder with runtime/ (./build.sh dist builds it)", new File(dir, "runtime").isDirectory());
        return dir;
    }

    /** A new temporary folder whose path is plain ASCII without a space, so the values given in JDK_JAVA_OPTIONS need no quotes. */
    private static File plainTempDir(String prefix) throws IOException {
        File dir = TestFixtures.tempDir(prefix);
        String path = dir.getAbsolutePath();
        if (!path.matches("[\\x21-\\x7E]+")) {
            TestFixtures.deleteRecursively(dir);
            fail("the temporary folder " + path + " has a space or a non-ASCII character; this test needs a plain path for its JDK_JAVA_OPTIONS values (set java.io.tmpdir)");
        }
        return dir;
    }

    private static String slashes(File file) {
        return file.getAbsolutePath().replace('\\', '/');
    }

    private static String[] names(File dir) {
        String[] names = dir.list();
        if (names == null) return new String[] {"(no folder " + dir + ")"};
        Arrays.sort(names);
        return names;
    }

    private static void copyTree(File from, File to) throws IOException {
        Path source = from.toPath(), target = to.toPath();
        Files.walkFileTree(source, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Files.createDirectories(target.resolve(source.relativize(dir).toString()));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.copy(file, target.resolve(source.relativize(file).toString()), StandardCopyOption.COPY_ATTRIBUTES);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** No Java on PATH (every folder with a java.exe is dropped), no JAVA_HOME, and OpenAL Soft's silent output as in the other children. */
    private static void isolateJava(ProcessBuilder builder) {
        Map<String, String> env = builder.environment();
        env.remove("JAVA_HOME");
        String path = env.get("PATH");
        if (path != null) {
            List<String> kept = new ArrayList<>();
            for (String entry : path.split(File.pathSeparator)) {
                String folder = entry.replace("\"", "").trim();
                if (folder.isEmpty() || new File(folder, "java.exe").exists()) continue;
                kept.add(entry);
            }
            env.put("PATH", String.join(File.pathSeparator, kept));
        }
        env.put("ALSOFT_DRIVERS", "null");
    }

    /**
     * cmd /d /s /c ""script" "arg" ...": /s removes only the outer quotes, so the script path with spaces and Korean letters
     * and every argument stay quoted. The options reach the Java of the script as JDK_JAVA_OPTIONS.
     */
    private static ProcessBuilder scriptBuilder(File script, List<String> args, File workDir, String jdkJavaOptions) {
        StringBuilder line = new StringBuilder("\"\"").append(script.getAbsolutePath()).append('"');
        for (String arg : args) line.append(" \"").append(arg).append('"');
        line.append('"');
        ProcessBuilder builder = new ProcessBuilder("cmd", "/d", "/s", "/c", line.toString());
        builder.directory(workDir);
        isolateJava(builder);
        builder.environment().put("JDK_JAVA_OPTIONS", jdkJavaOptions);
        return builder;
    }

    /** Counts the latch down when a file with this name is created in the watched folder. The thread ends when the watch service is closed or the thread is interrupted. */
    private static Thread watchForFile(WatchService watcher, String name, CountDownLatch done) {
        Thread thread = new Thread(() -> {
            try {
                while (true) {
                    WatchKey key = watcher.take();
                    for (WatchEvent<?> event : key.pollEvents()) {
                        if (name.equals(String.valueOf(event.context()))) done.countDown();
                    }
                    if (!key.reset()) return;
                }
            } catch (InterruptedException | ClosedWatchServiceException ended) {
                // the test is done with the watch
            }
        }, "dist-smoke-watch");
        thread.setDaemon(true);
        thread.start();
        return thread;
    }

    /** The processes whose executable is a file of that folder (a real path, so a short 8.3 name compares equal); only the given file name when it is not null, otherwise java.exe and javaw.exe. */
    private static List<ProcessHandle> findProcesses(Path binReal, String onlyName) {
        List<ProcessHandle> found = new ArrayList<>();
        ProcessHandle.allProcesses().forEach(handle -> {
            String command = handle.info().command().orElse(null);
            if (command == null) return;
            try {
                Path real = Paths.get(command).toRealPath();
                String name = real.getFileName().toString().toLowerCase(Locale.ROOT);
                boolean wanted = onlyName != null ? name.equals(onlyName) : name.equals("java.exe") || name.equals("javaw.exe");
                if (wanted && binReal.equals(real.getParent())) found.add(handle);
            } catch (IOException | InvalidPathException gone) {
                // the process ended meanwhile or its executable is not readable: not one of ours
            }
        });
        return found;
    }

    /**
     * Ends what runs from the copied runtime (destroy, 10 s, destroyForcibly, 10 s), then deletes the copy once. A copy that
     * cannot be deleted is left and its path is printed; that does not fail the test.
     */
    private static void cleanUp(File runtimeBin, File copyRoot) {
        try {
            if (runtimeBin.isDirectory()) {
                List<ProcessHandle> running = findProcesses(runtimeBin.toPath().toRealPath(), null);
                for (ProcessHandle handle : running) handle.destroy();
                for (ProcessHandle handle : running) {
                    if (awaitExit(handle)) continue;
                    handle.destroyForcibly();
                    if (!awaitExit(handle)) System.out.println("  process " + handle.pid() + " of " + runtimeBin + " did not end after destroyForcibly");
                }
            }
        } catch (IOException e) {
            System.out.println("  cannot look for processes of " + runtimeBin + ": " + e);
        }
        TestFixtures.deleteRecursively(copyRoot);
        if (copyRoot.exists()) System.out.println("  the copy of the distribution could not be deleted and is left: " + copyRoot);
    }

    private static boolean awaitExit(ProcessHandle handle) {
        try {
            handle.onExit().get(10, TimeUnit.SECONDS);
            return true;
        } catch (TimeoutException e) {
            return false;
        } catch (ExecutionException e) {
            return !handle.isAlive();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return !handle.isAlive();
        }
    }

    private static String logTail(File home) {
        File log = new File(new File(home, LauncherSmokeTest.dataDirName()), "rigflow.log");
        if (!log.isFile()) return "(no " + log + ")";
        try {
            return LauncherSmokeTest.tail(new String(Files.readAllBytes(log.toPath()), StandardCharsets.UTF_8));
        } catch (IOException e) {
            return "(cannot read " + log + ": " + e + ")";
        }
    }
}
