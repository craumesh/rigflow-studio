package com.ownProject.rigflow.test;

import java.io.BufferedWriter;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Runs every {@link Test} method of the {@code *Test} classes under a compiled test directory.
 * <p>
 * {@code java -cp <test classes>;<app classes> com.ownProject.rigflow.test.TestRunner <test classes dir> [name filter]}
 * <br>
 * {@code ... TestRunner <test classes dir> --classes <list file>}: only the classes of the list, in its order (one
 * class name per line; {@code Name#-method} leaves that method out; any class name, not only {@code *Test}).
 * <p>
 * Each test runs on its own thread so a hang is reported (see {@link Test#timeout()}) instead of blocking the run. A
 * test that does not finish in time ends the run: its thread may still change what the next test sees, so the tests
 * after it are reported as not run (and counted as failed). With {@code -Drigflow.test.results=<file>} every test also
 * gets one line there: {@code PASS|FAIL|SKIP|TIMEOUT|NOT_RUN <id> <ms> [reason]}. Before the JVM ends, the processes the
 * tests left are ended ({@link OwnedProcesses}).
 * <p>
 * Exit code 0 when all tests pass, 3 when a test did not finish in time, 1 otherwise.
 * <p>
 * Uses only the JDK, as Regress, TestRunner, OwnedProcesses and Test do: build.sh compiles Regress alone, without the
 * jars, to check the arguments of ./build.sh regress before it builds.
 */
public final class TestRunner {
    /** The runner's own output: TexturePackingService replaces System.out while it packs. */
    private static final PrintStream OUT = System.out;
    public static final int EXIT_TIMEOUT = 3;

    public static void main(String[] args) {
        int exitCode = 1;
        try {
            exitCode = runAll(args);
        } catch (Throwable t) {
            OUT.println("FAIL the test runner itself:");
            t.printStackTrace(OUT);
        } finally {
            try {
                OwnedProcesses.endAll(OUT);
            } catch (Throwable t) {
                OUT.println("FAIL ending the processes left by the tests:");
                t.printStackTrace(OUT);
            }
            OUT.flush();
            // Always ends the JVM: the GUI tests leave the editor's threads running (its render loop posts itself again).
            Runtime.getRuntime().halt(exitCode);
        }
    }

    /** One class to run, with the methods its list line leaves out. */
    public static final class Planned {
        public final String className;
        public final Set<String> excluded;

        Planned(String className, Set<String> excluded) {
            this.className = className;
            this.excluded = excluded;
        }
    }

    /**
     * The classes a run takes: those of the list file in its order, or else the classes under root that the mode
     * selects (by name), filtered by the name filter.
     */
    public static List<Planned> plan(File root, File listFile, String filter) throws IOException {
        List<Planned> planned = new ArrayList<>();
        if (listFile != null) {
            for (String line : Files.readAllLines(listFile.toPath(), StandardCharsets.UTF_8)) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] parts = line.split("#-");
                planned.add(new Planned(parts[0].trim(), new HashSet<>(Arrays.asList(parts).subList(1, parts.length))));
            }
        } else {
            for (String name : classesOfKind(root, Boolean.getBoolean("rigflow.gui"), Boolean.getBoolean("rigflow.smoke"))) planned.add(new Planned(name, Collections.emptySet()));
        }
        if (filter != null) {
            planned.removeIf(p -> Arrays.stream(filter.split(",")).noneMatch(p.className::contains)); // a,b,c: any of them
        }
        return planned;
    }

    /** The test methods of a class, in the order they run (by name). */
    public static List<Method> testMethods(Class<?> type, Set<String> excluded) {
        Method[] methods = type.getMethods();
        Arrays.sort(methods, Comparator.comparing(Method::getName));
        List<Method> tests = new ArrayList<>();
        for (Method m : methods) {
            if (m.getAnnotation(Test.class) == null || m.getParameterCount() != 0 || Modifier.isStatic(m.getModifiers())) continue;
            if (excluded.contains(m.getName())) continue;
            tests.add(m);
        }
        return tests;
    }

    /** Declared @Test methods that TestRunner cannot run because they are not public, non-static, or zero-arg. */
    public static List<String> invalidTestMethods(Class<?> type) {
        Method[] methods = type.getDeclaredMethods();
        Arrays.sort(methods, Comparator.comparing(Method::getName));
        List<String> invalid = new ArrayList<>();
        for (Method m : methods) {
            if (m.getAnnotation(Test.class) == null) continue;
            if (!Modifier.isPublic(m.getModifiers()) || Modifier.isStatic(m.getModifiers()) || m.getParameterCount() != 0) {
                invalid.add(id(type, m) + " (@Test method must be public, non-static, and take no parameters)");
            }
        }
        return invalid;
    }

    public static String id(Class<?> type, Method m) {
        return type.getSimpleName() + "." + m.getName();
    }

    private static int runAll(String[] args) throws Exception {
        File root = new File(args[0]);
        File listFile = null;
        String filter = null;
        if (args.length > 2 && args[1].equals("--classes")) listFile = new File(args[2]);
        else if (args.length > 1) filter = args[1];
        List<Planned> planned = plan(root, listFile, filter);
        OUT.println("Java " + System.getProperty("java.version") + " " + System.getProperty("os.arch")
                + " (" + System.getProperty("sun.arch.data.model") + "-bit)");
        String resultsPath = System.getProperty("rigflow.test.results");
        try (BufferedWriter results = resultsPath == null ? null : Files.newBufferedWriter(new File(resultsPath).toPath(), StandardCharsets.UTF_8)) {
            return runPlanned(planned, results);
        }
    }

    private static int runPlanned(List<Planned> planned, BufferedWriter results) throws Exception {
        int passed = 0, failed = 0, skipped = 0;
        List<String> failures = new ArrayList<>();
        String timedOut = null;
        for (Planned p : planned) {
            Class<?> type;
            List<Method> methods;
            List<String> invalidMethods;
            try {
                type = Class.forName(p.className);
                methods = testMethods(type, p.excluded);
                invalidMethods = invalidTestMethods(type);
            } catch (Throwable t) { // a class that does not load (for example built against other jars) fails, the others still run
                failed++;
                failures.add(p.className);
                if (timedOut != null) {
                    OUT.println("NOT_RUN " + p.className + " (after the timeout of " + timedOut + "; the class does not load)");
                    result(results, "NOT_RUN", p.className, 0, "after the timeout of " + timedOut);
                } else {
                    OUT.println("FAIL " + p.className + " (the class does not load)");
                    t.printStackTrace(OUT);
                    result(results, "FAIL", p.className, 0, "the class does not load: " + t);
                }
                continue;
            }
            for (String invalid : invalidMethods) {
                int space = invalid.indexOf(' ');
                String id = space < 0 ? invalid : invalid.substring(0, space);
                String reason = space < 0 ? invalid : invalid.substring(space + 1);
                failed++;
                failures.add(id);
                if (timedOut != null) {
                    OUT.println("NOT_RUN " + id + " (after the timeout of " + timedOut + ")");
                    result(results, "NOT_RUN", id, 0, "after the timeout of " + timedOut);
                } else {
                    OUT.println("FAIL " + invalid);
                    result(results, "FAIL", id, 0, reason);
                }
            }
            for (Method m : methods) {
                String id = id(type, m);
                if (timedOut != null) {
                    failed++;
                    failures.add(id);
                    OUT.println("NOT_RUN " + id + " (after the timeout of " + timedOut + ")");
                    result(results, "NOT_RUN", id, 0, "after the timeout of " + timedOut);
                    continue;
                }
                long start = System.nanoTime();
                Throwable error = run(type, m, m.getAnnotation(Test.class).timeout());
                long ms = (System.nanoTime() - start) / 1000000;
                if (error instanceof SkipException) {
                    skipped++;
                    OUT.println("SKIP " + id + "  (" + error.getMessage() + ")");
                    result(results, "SKIP", id, ms, error.getMessage());
                } else if (error == null) {
                    passed++;
                    OUT.println("PASS " + id);
                    result(results, "PASS", id, ms, null);
                } else {
                    failed++;
                    failures.add(id);
                    OUT.println("FAIL " + id);
                    error.printStackTrace(OUT);
                    if (error instanceof Hung) {
                        timedOut = id;
                        printAllThreads();
                        result(results, "TIMEOUT", id, ms, error.getMessage());
                    } else {
                        result(results, "FAIL", id, ms, String.valueOf(error));
                    }
                }
            }
        }
        OUT.println();
        OUT.println("passed " + passed + ", failed " + failed + ", skipped " + skipped);
        for (String f : failures) OUT.println("  failed: " + f);
        if (timedOut != null) return EXIT_TIMEOUT;
        return failed == 0 && passed > 0 ? 0 : 1;
    }

    private static void result(BufferedWriter results, String status, String id, long ms, String reason) throws IOException {
        if (results == null) return;
        String line = status + " " + id + " " + ms;
        if (reason != null) line += " " + reason.replace('\r', ' ').replace('\n', ' ');
        results.write(line);
        results.newLine();
        results.flush(); // a JVM that dies later keeps the lines written so far
    }

    private static void printAllThreads() {
        OUT.println("threads when the test timed out:");
        for (Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
            Thread t = e.getKey();
            OUT.println("\"" + t.getName() + "\" " + t.getState() + (t.isDaemon() ? " daemon" : ""));
            for (StackTraceElement frame : e.getValue()) OUT.println("    at " + frame);
        }
    }

    /** Thrown by a test that cannot run in this environment (for example native code for another platform). */
    public static final class SkipException extends RuntimeException {
        public SkipException(String reason) {
            super(reason);
        }
    }

    /** A test that did not finish within its timeout. */
    private static final class Hung extends AssertionError {
        Hung(String message) {
            super(message);
        }
    }

    private static Throwable run(Class<?> type, Method m, long timeout) throws InterruptedException {
        AtomicReference<Throwable> error = new AtomicReference<>();
        Thread thread = new Thread(() -> {
            try {
                m.invoke(type.newInstance());
            } catch (InvocationTargetException e) {
                error.set(e.getCause());
            } catch (Throwable t) {
                error.set(t);
            }
        }, "test-" + m.getName());
        thread.setDaemon(true);
        thread.start();
        thread.join(timeout);
        if (thread.isAlive()) {
            StackTraceElement[] trace = thread.getStackTrace();
            thread.interrupt();
            Hung hung = new Hung("did not finish within " + timeout + " ms");
            hung.setStackTrace(trace);
            return hung;
        }
        return error.get();
    }

    /** The *Test classes under root that a mode runs, sorted by name (smoke: *SmokeTest; gui: *GuiTest; else the rest). */
    public static List<String> classesOfKind(File root, boolean gui, boolean smoke) {
        return classesOfKind(root, gui, smoke, ".class");
    }

    /** The same pick from files ending in extension: ".class" under compiled classes, ".java" under the test sources. */
    public static List<String> classesOfKind(File root, boolean gui, boolean smoke, String extension) {
        List<String> classes = new ArrayList<>();
        collect(root, root, classes, gui, smoke, extension);
        Collections.sort(classes);
        return classes;
    }

    /** Smoke mode runs only *SmokeTest classes; otherwise GUI mode picks *GuiTest and the default mode the rest. */
    private static boolean kindSelected(String fileName, boolean gui, boolean smokeMode, String extension) {
        boolean smoke = fileName.endsWith("SmokeTest" + extension);
        if (smokeMode) return smoke;
        return !smoke && fileName.endsWith("GuiTest" + extension) == gui;
    }

    private static void collect(File root, File dir, List<String> out, boolean gui, boolean smoke, String extension) {
        File[] files = dir.listFiles();
        if (files == null) return;
        for (File f : files) {
            if (f.isDirectory()) collect(root, f, out, gui, smoke, extension);
            else if (f.getName().endsWith("Test" + extension) && !f.getName().contains("$") && kindSelected(f.getName(), gui, smoke, extension)) {
                // *GuiTest classes start the real editor; they run only in GUI mode (-Drigflow.gui=true).
                // *SmokeTest classes run the built jars in child JVMs; they run only in smoke mode (-Drigflow.smoke=true).
                String rel = root.toURI().relativize(f.toURI()).getPath();
                out.add(rel.substring(0, rel.length() - extension.length()).replace('/', '.'));
            }
        }
    }
}
