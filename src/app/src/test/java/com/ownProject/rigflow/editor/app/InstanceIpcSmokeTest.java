package com.ownProject.rigflow.editor.app;

import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Verifies that a second editor that does not get the single-instance lock (InstanceLockManager.acquire)
 * calls release(), which deletes .rigflow.ipc, the file in which the first instance, which holds the lock, told its port and token.
 * Afterwards nobody finds the first instance: the launcher's forward of a project path (SingleInstanceLock.forwardOverLoopbackIpc) finds no file
 * and fails although the first instance still listens.
 * <p>
 * Runs only with {@code ./build.sh smoke} (see LauncherSmokeTest). Three kinds of child JVM, all with the same
 * {@code -Duser.home=<temporary folder>}: the test JVM itself never takes the lock and never asks for the user data folder (the
 * a secondary process must not delete the lock file in a shutdown hook, in the real user.home that would be the file of a running editor of the user),
 * and the forward goes through a child that has the same temporary user.home as the first instance:
 * <ul>
 * <li>{@link FirstInstance}: acquire(null), then a thread that waits in acceptForwardedPath(); prints READY when the lock is held and
 * the server is up, and RECEIVED &lt;path&gt; when a path was forwarded; ends after that;</li>
 * <li>{@link SecondInstance}: acquire(null), prints ACQUIRE true/false and ends (System.exit(0));</li>
 * <li>{@link Forwarder}: calls SingleInstanceLock.forwardOverLoopbackIpc(path) of build/libs/rigflow-launcher.jar by reflection (the launcher is not on
 * the compile path of the tests) and prints FORWARD true/false.</li>
 * </ul>
 * The test reads the child's lines (no waiting for a time to pass) and looks for the file in the temporary user.home itself.
 * Wanted after a second instance did not get the lock: {@code Rigflow/.rigflow.ipc} is still there, the forward answers true and the first
 * instance receives the path. The control (first instance and forwarder only) is not changed by the fix.
 */
public class InstanceIpcSmokeTest {
    /** The longest a child may run; a child that does not end is ended and the test fails. */
    private static final int CHILD_LIMIT_SECONDS = 60;
    private static final long TEST_TIMEOUT = 4 * CHILD_LIMIT_SECONDS * 1000L + 60000L;
    private static final String LAUNCHER_LOCK = "com.ownProject.rigflow.editor.launcher.internal.SingleInstanceLock";

    // ------------------------------------------------------------------ the children

    public static final class FirstInstance {
        public static void main(String[] args) throws Exception {
            if (!InstanceLockManager.acquire(null)) {
                System.out.println("NOLOCK");
                System.out.flush();
                System.exit(2);
            }
            Thread accept = new Thread(() -> {
                String path = InstanceLockManager.acceptForwardedPath();
                System.out.println("RECEIVED " + path);
                System.out.flush();
            }, "accept-forwarded-path");
            accept.start();
            // The server socket is bound in acquire: a forward that comes before accept() is called waits in its backlog.
            System.out.println(InstanceLockManager.isServerActive() ? "READY" : "NOSERVER");
            System.out.flush();
            accept.join();
            System.exit(0);
        }
    }

    public static final class SecondInstance {
        public static void main(String[] args) {
            boolean acquired = InstanceLockManager.acquire(null);
            System.out.println("ACQUIRE " + acquired);
            System.out.flush();
            System.exit(0);
        }
    }

    public static final class Forwarder {
        public static void main(String[] args) throws Exception {
            Method forward = Class.forName(LAUNCHER_LOCK).getMethod("forwardOverLoopbackIpc", String.class);
            System.out.println("FORWARD " + forward.invoke(null, args[0]));
            System.out.flush();
            System.exit(0);
        }
    }

    // ------------------------------------------------------------------ child process

    private static final String END = "\u0000end of output";

    private static final class Child {
        final List<String> command;
        final Process process;
        final StringBuilder out = new StringBuilder(), err = new StringBuilder();
        private final BlockingQueue<String> lines = new LinkedBlockingQueue<>();

        Child(List<String> command, File workDir) throws IOException {
            this.command = command;
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.directory(workDir);
            process = builder.start();
            pump(process.getInputStream(), out, lines);
            pump(process.getErrorStream(), err, null);
        }

        private static void pump(InputStream in, StringBuilder text, BlockingQueue<String> queue) {
            Thread thread = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, nativeCharset()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        synchronized (text) {
                            text.append(line).append('\n');
                        }
                        if (queue != null) queue.add(line);
                    }
                } catch (IOException ignored) {
                    // the process was ended
                } finally {
                    if (queue != null) queue.add(END);
                }
            }, "ipc-child-output");
            thread.setDaemon(true);
            thread.start();
        }

        /** The next output line that starts with the prefix; null when the output ended or the limit passed first. */
        String awaitLine(String prefix, int seconds) throws InterruptedException {
            long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
            while (true) {
                String line = lines.poll(Math.max(1, end - System.nanoTime()), TimeUnit.NANOSECONDS);
                if (line == null) return null;
                if (line.equals(END)) {
                    lines.add(END);
                    return null;
                }
                if (line.startsWith(prefix)) return line;
            }
        }

        /** Waits for the child to end (up to the limit); a child that does not end is ended and the test fails. */
        int awaitExit() throws InterruptedException {
            if (!process.waitFor(CHILD_LIMIT_SECONDS, TimeUnit.SECONDS)) {
                kill();
                fail("the child did not end within " + CHILD_LIMIT_SECONDS + " s and was ended: " + report());
            }
            return process.exitValue();
        }

        void kill() throws InterruptedException {
            if (!process.isAlive()) return;
            process.descendants().forEach(ProcessHandle::destroy);
            process.destroyForcibly();
            process.waitFor(10, TimeUnit.SECONDS);
        }

        String stdout() {
            synchronized (out) {
                return out.toString();
            }
        }

        String report() {
            synchronized (err) {
                return command + "\n--- stdout ---\n" + stdout() + "--- stderr ---\n" + err;
            }
        }
    }

    private static Charset nativeCharset() {
        String name = System.getProperty("native.encoding");
        return name != null ? Charset.forName(name) : Charset.defaultCharset();
    }

    private static String javaCommand() {
        String java = System.getProperty("rigflow.smoke.java");
        if (java != null && !java.isEmpty()) return java;
        return new File(new File(System.getProperty("java.home"), "bin"), System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java").getPath();
    }

    /** The user data folder inside a user.home, as EditorGlobals.getUserDataFile names it (the test JVM does not call that method). */
    private static String dataFolderName() {
        String os = System.getProperty("os.name");
        if (os.contains("Linux")) return ".rigflow";
        if (os.contains("OS X")) return "Library/Application Support/Rigflow";
        return "Rigflow";
    }

    private static Child start(File dir, File home, Class<?> main, boolean withLauncherJar, String... args) throws IOException {
        String jars = System.getProperty("rigflow.smoke.jars");
        assertNotNull("-Drigflow.smoke.jars (run ./build.sh smoke)", jars);
        File launcher = new File(jars, "rigflow-launcher.jar");
        assertTrue(launcher + " exists (./build.sh smoke builds it)", launcher.isFile());
        // The test classes and the app jar of this run: the same class path as the test JVM has.
        String classPath = System.getProperty("java.class.path");
        if (withLauncherJar) classPath += File.pathSeparator + launcher.getPath();
        List<String> command = new ArrayList<>();
        command.add(javaCommand());
        command.add("-Duser.home=" + home.getAbsolutePath());
        command.addAll(Arrays.asList("--enable-native-access=ALL-UNNAMED", "-Dorg.lwjgl.system.memoryBackend=ffm"));
        String extraOptions = System.getenv("RIGFLOW_SMOKE_CHILD_OPTIONS");
        if (extraOptions != null && !extraOptions.trim().isEmpty()) command.addAll(Arrays.asList(extraOptions.trim().split("\\s+")));
        command.addAll(Arrays.asList("-cp", classPath, main.getName()));
        command.addAll(Arrays.asList(args));
        return new Child(command, dir);
    }

    // ------------------------------------------------------------------ the scene

    /**
     * A first instance holds the lock; optionally a second one tries to get it and ends; then a forwarder (same user.home) forwards a
     * project path. Returns the things that did not turn out as wanted; the setup itself (the first instance holds the lock, the second one does not get it)
     * is checked with assertions.
     */
    private static List<String> scene(boolean secondInstance) throws Exception {
        File dir = TestFixtures.tempDir("rigflow-ipc");
        File home = new File(dir, "home");
        assertTrue("home folder " + home, home.mkdirs());
        File ipcFile = new File(new File(home, dataFolderName()), ".rigflow.ipc");
        String path = new File(dir, "forwarded-project.rigflow").getAbsolutePath();
        List<String> problems = new ArrayList<>();
        Child first = null;
        try {
            first = start(dir, home, FirstInstance.class, false);
            String ready = first.awaitLine("READY", CHILD_LIMIT_SECONDS);
            assertNotNull("the first instance prints READY (it holds the lock and its IPC server is up)\n" + first.report(), ready);
            assertTrue("the first instance wrote " + ipcFile, ipcFile.isFile());

            if (secondInstance) {
                Child second = start(dir, home, SecondInstance.class, false);
                int exit = second.awaitExit();
                assertEquals("exit code of the second instance: " + second.report(), 0, exit);
                assertTrue("the second instance did not get the lock (the first holds it): " + second.report(), second.stdout().contains("ACQUIRE false"));
                if (!ipcFile.isFile()) problems.add(ipcFile + " is gone after the second instance did not get the lock");
            }

            Child forwarder = start(dir, home, Forwarder.class, true, path);
            int exit = forwarder.awaitExit();
            assertEquals("exit code of the forwarder: " + forwarder.report(), 0, exit);
            boolean forwarded = forwarder.stdout().contains("FORWARD true");
            assertTrue("the forwarder printed its result: " + forwarder.report(), forwarded || forwarder.stdout().contains("FORWARD false"));
            if (!forwarded) {
                problems.add("the forward to the first instance (SingleInstanceLock.forwardOverLoopbackIpc) answered false");
            } else {
                String received = first.awaitLine("RECEIVED ", CHILD_LIMIT_SECONDS);
                if (!("RECEIVED " + path).equals(received)) problems.add("the first instance received <" + received + ">, expected <RECEIVED " + path + ">");
            }
            return problems;
        } finally {
            if (first != null) first.kill();
            TestFixtures.deleteRecursively(dir);
        }
    }

    private static void assertNoProblems(String what, List<String> problems) {
        assertTrue(what + ": " + String.join("; ", problems), problems.isEmpty());
    }

    // ------------------------------------------------------------------ tests

    @Test(timeout = TEST_TIMEOUT)
    public void a_secondInstanceLeavesTheIpcFileOfTheFirstOne() throws Exception {
        assertNoProblems("first instance, then a second one that does not get the lock, then a forward", scene(true));
    }

    /** Control, not changed by the fix: without a second instance the forward reaches the first one. */
    @Test(timeout = TEST_TIMEOUT)
    public void b_forwardReachesTheFirstInstanceWithoutASecondOne() throws Exception {
        assertNoProblems("first instance, then a forward", scene(false));
    }
}
