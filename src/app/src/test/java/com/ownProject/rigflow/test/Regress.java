package com.ownProject.rigflow.test;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * The regression run behind {@code ./build.sh regress}: picks the tests (kind, class, screen filter), splits the GUI
 * tests over several JVMs, runs the units side by side, each with its own user.home and java.io.tmpdir (in
 * %TEMP%\rigflow-regress\&lt;checkout&gt;\&lt;run id&gt;\&lt;unit&gt; for fast local temp I/O), and judges the
 * results against the baseline (src/app/src/test/resources/regression/baseline.txt). Writes summary.json, summary.txt,
 * units.txt and the units' logs into the run folder (build/regression/&lt;run id&gt;), and build/regression/latest.json.
 * <p>
 * build.sh compiles the tests into the run folder and gives, before {@code --}, the run folder, the compiled tests, the
 * folder with launch-&lt;kind&gt;.txt (how build.sh starts a test JVM of that kind) and the project root; the user's
 * arguments follow {@code --}. Exit code 0 when no test failed anew, 1 when one did, 2 for a usage error.
 * <p>
 * Uses only the JDK, as Regress, TestRunner, OwnedProcesses and Test do: build.sh compiles Regress alone, without the
 * jars, to check the arguments of ./build.sh regress before it builds.
 */
public final class Regress {
    static final List<String> KINDS = Arrays.asList("unit", "gui", "smoke", "dist");
    /** The user options that take a value (--no-screen and --no-build take none). */
    static final List<String> VALUE_OPTIONS = Arrays.asList("--kind", "--class", "--units-from", "--jobs");
    /** GUI units when --jobs is not given: measured GUI medians were 652, 324, 221, 169 and 115 s for 1, 2, 3, 4 and 6 units. */
    static final int DEFAULT_JOBS = 6;
    /** Added to the sum of a unit's test timeouts: starting the JVM and the editor, and ending them. */
    static final long UNIT_MARGIN_MS = 60000;
    /** Default seconds per test when a class has no recorded timing history. */
    static final double SECONDS_PER_TEST = 6.3;
    /** Run folders kept in build/regression. */
    static final int KEEP_RUNS = 5;
    /** Never run by regress: performance measurements, which other units running beside them would distort. */
    static final Set<String> ALWAYS_LEFT_OUT = new HashSet<>(Collections.singletonList("PerfBaselineGuiTest"));
    /** Pinned to the first GUI unit so the native dialogs of the GUI tests come from one JVM at a time. */
    static final String PINNED_GUI_CLASS = "NativeFileDialogGuiTest";
    /** The folder in java.io.tmpdir with the units' user.home and java.io.tmpdir, one folder per run. */
    static final String TEMP_FOLDER = "rigflow-regress";
    /** In a run folder: locked while the run lasts. */
    static final String RUNNING_LOCK = "running.lock";
    /** Written by build.sh into a run folder whose test sources did not compile. */
    static final String NOT_RUN_MARK = "not-run.txt";

    private static final PrintStream OUT = System.out;

    public static final class UsageException extends Exception {
        UsageException(String message) {
            super(message);
        }
    }

    static final class Options {
        Set<String> kinds = new LinkedHashSet<>();
        List<String> classes = new ArrayList<>();
        boolean noScreen;
        File unitsFrom;
        int jobs = DEFAULT_JOBS;
        File runDir, classesDir, launchDir, root;
        /** --check: only check the arguments, against the regression resources in this folder (build.sh, before it builds). */
        File checkResources;
        /** --sources, with --check: the test sources, to see before the build whether the selectors pick a class. */
        File checkSources;
        List<String> userArgs = new ArrayList<>();
    }

    /** One JVM: a kind, a name and the classes it runs in order. */
    static final class Unit {
        final String name, kind;
        final List<TestRunner.Planned> classes = new ArrayList<>();
        double weight;
        long limitMs;
        final List<String> expected = new ArrayList<>(); // kind:id in run order
        int exitCode = -1;
        boolean pastLimit;
        long seconds;
        String leftProcesses = "";
        String keptHome = ""; // a failed unit's user.home, kept to look at

        Unit(String name, String kind) {
            this.name = name;
            this.kind = kind;
        }
    }

    static final class Result {
        final String status, reason;
        final long ms;

        Result(String status, long ms, String reason) {
            this.status = status;
            this.ms = ms;
            this.reason = reason;
        }
    }

    /** What a run picked: classes per kind, and what it left out (with the reason). */
    static final class Selection {
        final Map<String, List<TestRunner.Planned>> byKind = new LinkedHashMap<>();
        final List<String> leftOut = new ArrayList<>();
    }

    static final class Verdict {
        final Map<String, String> outcome = new LinkedHashMap<>(); // key -> PASS, SKIP, NEW_SKIP, FAIL, TIMEOUT, NOT_RUN, MISSING, KNOWN_FAIL, UNEXPECTED
        final List<String> newFailures = new ArrayList<>();
        final List<String> newSkips = new ArrayList<>();
        int passed, knownSkips;

        boolean passes() {
            return newFailures.isEmpty() && newSkips.isEmpty() && passed + knownSkips > 0;
        }
    }

    public static void main(String[] args) {
        int code;
        try {
            code = run(args);
        } catch (UsageException e) {
            OUT.println("[regress] " + e.getMessage());
            OUT.println("[regress] usage: ./build.sh regress [--kind unit,gui,smoke,dist] [--class A,B]"
                    + " [--no-screen] [--units-from <run folder or units.txt>] [--jobs N] [--no-build]");
            code = 2;
        } catch (Throwable t) {
            OUT.println("[regress] the regression run itself failed:");
            t.printStackTrace(OUT);
            code = 1;
        }
        OUT.flush();
        System.exit(code);
    }

    static Options parse(String[] args) throws UsageException {
        Options o = new Options();
        int i = 0;
        for (; i < args.length && !args[i].equals("--"); i += 2) {
            if (i + 1 >= args.length) throw new UsageException("missing value after " + args[i]);
            File f = new File(args[i + 1]);
            switch (args[i]) {
                case "--run-dir": o.runDir = f; break;
                case "--classes-dir": o.classesDir = f; break;
                case "--launch-dir": o.launchDir = f; break;
                case "--root": o.root = f; break;
                case "--check": o.checkResources = f; break;
                case "--sources": o.checkSources = f; break;
                default: throw new UsageException("unknown internal option " + args[i]);
            }
        }
        for (i++; i < args.length; i++) {
            String a = args[i];
            o.userArgs.add(a);
            if (a.equals("--no-screen")) {
                o.noScreen = true;
                continue;
            }
            if (a.equals("--no-build")) continue; // build.sh's
            if (!VALUE_OPTIONS.contains(a)) throw new UsageException("unknown option " + a);
            if (i + 1 >= args.length) throw new UsageException("missing value after " + a);
            String value = args[++i];
            o.userArgs.add(value);
            switch (a) {
                case "--kind":
                    for (String k : list(value)) {
                        if (!KINDS.contains(k)) throw new UsageException("unknown kind " + k + " (unit, gui, smoke, dist)");
                        o.kinds.add(k);
                    }
                    break;
                case "--class": o.classes.addAll(list(value)); break;
                case "--units-from": o.unitsFrom = new File(value); break;
                case "--jobs":
                    try {
                        o.jobs = Integer.parseInt(value);
                    } catch (NumberFormatException e) {
                        throw new UsageException("--jobs " + value + " is not a number");
                    }
                    if (o.jobs < 1) throw new UsageException("--jobs must be 1 or more");
                    break;
                default: throw new UsageException("unknown option " + a);
            }
        }
        if (o.unitsFrom != null && (!o.kinds.isEmpty() || !o.classes.isEmpty() || o.noScreen)) {
            throw new UsageException("--units-from runs the units as they were; it takes no other selector");
        }
        if (o.kinds.isEmpty()) o.kinds.addAll(KINDS);
        return o;
    }

    private static List<String> list(String value) {
        List<String> out = new ArrayList<>();
        for (String s : value.split(",")) if (!s.trim().isEmpty()) out.add(s.trim());
        return out;
    }

    static String simpleName(String className) {
        return className.substring(className.lastIndexOf('.') + 1);
    }

    /**
     * The checks that need no compiled test: the options (parse), the units file and, from the test
     * sources' file names, whether the selectors pick a class. build.sh runs them before it builds, so a wrong argument
     * ends the command at once. Whether a picked class has tests is known only after the tests are compiled.
     */
    static void check(Options o) throws IOException, UsageException {
        if (o.unitsFrom != null) {
            readUnits(o.unitsFrom.isDirectory() ? new File(o.unitsFrom, "units.txt") : o.unitsFrom);
            return;
        }
        if (o.checkSources == null) return;
        Selection sel = select(o, classesByKind(o.checkSources, ".java"), readLines(new File(o.checkResources, "screen-tests.txt")));
        if (sel.byKind.isEmpty()) throw new UsageException("the selectors pick no test");
    }

    /** The test classes of each kind under root, from files ending in extension (see TestRunner.classesOfKind). */
    static Map<String, List<String>> classesByKind(File root, String extension) {
        Map<String, List<String>> classesByKind = new LinkedHashMap<>();
        classesByKind.put("unit", TestRunner.classesOfKind(root, false, false, extension));
        classesByKind.put("gui", TestRunner.classesOfKind(root, true, false, extension));
        classesByKind.put("smoke", TestRunner.classesOfKind(root, false, true, extension));
        classesByKind.put("dist", TestRunner.classesOfKind(root, false, true, extension));
        return classesByKind;
    }

    /**
     * Picks the classes of each kind. Every selector given narrows the pick; screen lists the tests that show
     * windows on the screen (Class or Class#method).
     */
    static Selection select(Options o, Map<String, List<String>> classesByKind, List<String> screen) {
        Set<String> screenClasses = new HashSet<>();
        Map<String, Set<String>> screenMethods = new LinkedHashMap<>();
        for (String line : screen) {
            int hash = line.indexOf('#');
            if (hash < 0) screenClasses.add(line);
            else screenMethods.computeIfAbsent(line.substring(0, hash), k -> new LinkedHashSet<>()).add(line.substring(hash + 1));
        }
        Selection sel = new Selection();
        for (String kind : o.kinds) {
            List<TestRunner.Planned> picked = new ArrayList<>();
            for (String name : classesByKind.getOrDefault(kind, Collections.emptyList())) {
                String simple = simpleName(name);
                if (ALWAYS_LEFT_OUT.contains(simple)) {
                    sel.leftOut.add(kind + ":" + simple + " (performance measurement, run it with ./build.sh gui-test)");
                    continue;
                }
                if (!o.classes.isEmpty() && o.classes.stream().noneMatch(name::contains)) continue;
                Set<String> excluded = new LinkedHashSet<>();
                if (o.noScreen) {
                    if (screenClasses.contains(simple)) {
                        sel.leftOut.add(kind + ":" + simple + " (shows windows on the screen, --no-screen)");
                        continue;
                    }
                    for (String m : screenMethods.getOrDefault(simple, Collections.emptySet())) {
                        excluded.add(m);
                        sel.leftOut.add(kind + ":" + simple + "." + m + " (shows windows on the screen, --no-screen)");
                    }
                }
                picked.add(new TestRunner.Planned(name, excluded));
            }
            if (!picked.isEmpty()) sel.byKind.put(kind, picked);
        }
        return sel;
    }

    /**
     * One unit per kind, except gui: up to jobs units, the pinned class in the first, the other classes longest first
     * into the lightest unit. Each unit runs its classes by name.
     */
    static List<Unit> split(Selection sel, int jobs, Map<String, Double> weights) {
        List<Unit> units = new ArrayList<>();
        for (Map.Entry<String, List<TestRunner.Planned>> e : sel.byKind.entrySet()) {
            String kind = e.getKey();
            if (!kind.equals("gui")) {
                Unit u = new Unit(kind, kind);
                u.classes.addAll(e.getValue());
                units.add(u);
                continue;
            }
            List<TestRunner.Planned> classes = new ArrayList<>(e.getValue());
            int n = Math.min(jobs, classes.size());
            List<Unit> gui = new ArrayList<>();
            for (int i = 0; i < n; i++) gui.add(new Unit("gui-" + (i + 1), "gui"));
            classes.sort(Comparator.comparing((TestRunner.Planned p) -> -weights.getOrDefault(p.className, 0.0)).thenComparing(p -> p.className));
            for (TestRunner.Planned p : classes) {
                Unit target = gui.get(0);
                if (!simpleName(p.className).equals(PINNED_GUI_CLASS)) {
                    for (Unit u : gui) if (u.weight < target.weight) target = u;
                }
                target.classes.add(p);
                target.weight += weights.getOrDefault(p.className, 0.0);
            }
            for (Unit u : gui) {
                u.classes.sort(Comparator.comparing(p -> p.className));
                units.add(u);
            }
        }
        return units;
    }

    /**
     * The key of a test: kind:id, and kind:id@unit when its class is in more than one unit of the kind (a units file
     * written by hand, e.g. one class after each of several others), so the units' results do not overwrite each other.
     */
    static String key(Unit u, String id, Set<String> shared) {
        String kindId = u.kind + ":" + id;
        int dot = id.lastIndexOf('.');
        String cls = dot < 0 ? id : id.substring(0, dot);
        return shared.contains(u.kind + ":" + cls) ? kindId + "@" + u.name : kindId;
    }

    /** kind:id without the @unit of a class that is in several units: what the baseline lists. */
    static String baseKey(String key) {
        int at = key.indexOf('@');
        return at < 0 ? key : key.substring(0, at);
    }

    /** kind:SimpleClassName of the classes that more than one unit runs. */
    static Set<String> classesInSeveralUnits(List<Unit> units) {
        Map<String, Integer> count = new LinkedHashMap<>();
        for (Unit u : units) {
            Set<String> once = new LinkedHashSet<>();
            for (TestRunner.Planned p : u.classes) once.add(u.kind + ":" + simpleName(p.className));
            for (String c : once) count.merge(c, 1, Integer::sum);
        }
        Set<String> shared = new HashSet<>();
        for (Map.Entry<String, Integer> e : count.entrySet()) if (e.getValue() > 1) shared.add(e.getKey());
        return shared;
    }

    /** Compares the results with what was expected: every expected key needs a result, every result an expected key. */
    static Verdict judge(Map<String, String> expectedKinds, Map<String, Result> results, Set<String> knownSkips, Set<String> knownFails) {
        Verdict v = new Verdict();
        for (String key : expectedKinds.keySet()) {
            Result r = results.get(key);
            String outcome;
            if (r == null) outcome = "MISSING";
            else if (r.status.equals("PASS")) outcome = "PASS";
            else if (r.status.equals("SKIP")) outcome = knownSkips.contains(baseKey(key)) ? "SKIP" : "NEW_SKIP";
            else if (r.status.equals("FAIL") && knownFails.contains(baseKey(key))) outcome = "KNOWN_FAIL";
            else outcome = r.status; // FAIL, TIMEOUT, NOT_RUN
            v.outcome.put(key, outcome);
            switch (outcome) {
                case "PASS": v.passed++; break;
                case "SKIP": v.knownSkips++; break;
                case "KNOWN_FAIL": break;
                case "NEW_SKIP": v.newSkips.add(key); break;
                default: v.newFailures.add(key);
            }
        }
        for (Map.Entry<String, Result> e : results.entrySet()) {
            if (expectedKinds.containsKey(e.getKey())) continue;
            v.outcome.put(e.getKey(), "UNEXPECTED " + e.getValue().status); // a class that did not load, or a test the plan did not have
            v.newFailures.add(e.getKey());
        }
        return v;
    }

    static int run(String[] args) throws Exception {
        Options o;
        try {
            o = parse(args);
            if (o.checkResources != null) {
                check(o);
                return 0;
            }
            if (o.runDir == null || o.classesDir == null || o.launchDir == null || o.root == null) {
                throw new UsageException("start it with ./build.sh regress");
            }
        } catch (UsageException e) {
            try {
                markNotRun(args, e.getMessage());
            } catch (IOException notWritten) {
                e.addSuppressed(notWritten); // still a usage error (exit code 2); main prints the message only
            }
            throw e;
        }
        // Held while this run lasts: another run's pruning leaves a run folder alone while its lock is held.
        try (java.nio.channels.FileChannel lockFile = java.nio.channels.FileChannel.open(new File(o.runDir, RUNNING_LOCK).toPath(),
                java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.WRITE);
             java.nio.channels.FileLock lock = lockFile.lock()) {
            return runLocked(o);
        }
    }

    /**
     * Writes NOT_RUN_MARK into the run folder build.sh made (named by --run-dir) when the arguments are wrong: the run
     * ends before its lock file exists, and the mark lets a later run prune the folder.
     */
    private static void markNotRun(String[] args, String why) throws IOException {
        for (int i = 0; i + 1 < args.length && !args[i].equals("--"); i++) {
            if (args[i].equals("--run-dir") && new File(args[i + 1]).isDirectory()) {
                Files.write(new File(args[i + 1], NOT_RUN_MARK).toPath(), Collections.singletonList("usage error: " + why), StandardCharsets.UTF_8);
                return;
            }
        }
    }

    /**
     * %TEMP%\rigflow-regress\&lt;checkout&gt;: one folder per checkout (named from its path), so the run ids of two checkouts
     * (unique only within one build/regression) never share a temporary folder, and pruneTemp sees only this checkout's.
     */
    static File checkoutTempFolder(File tmp, File root) {
        String path;
        try {
            path = root.getCanonicalPath();
        } catch (IOException e) {
            path = root.getAbsolutePath();
        }
        String name = String.format("%08x", path.toLowerCase(Locale.ROOT).hashCode());
        return new File(new File(tmp, TEMP_FOLDER), name);
    }

    private static int runLocked(Options o) throws Exception {
        long started = System.nanoTime();
        File regression = o.runDir.getParentFile();
        File tempRoot = new File(checkoutTempFolder(new File(System.getProperty("java.io.tmpdir")), o.root), o.runDir.getName());
        File resources = new File(o.classesDir, "regression");

        List<Unit> units;
        List<String> leftOut = new ArrayList<>();
        if (o.unitsFrom != null) {
            units = readUnits(o.unitsFrom.isDirectory() ? new File(o.unitsFrom, "units.txt") : o.unitsFrom);
        } else {
            Map<String, List<String>> classesByKind = classesByKind(o.classesDir, ".class");
            Selection sel = select(o, classesByKind, readLines(new File(resources, "screen-tests.txt")));
            leftOut.addAll(sel.leftOut);
            Map<String, Double> timings = readTimings(new File(regression, "timings.txt"));
            Map<String, Double> weights = new LinkedHashMap<>();
            for (TestRunner.Planned p : sel.byKind.getOrDefault("gui", Collections.emptyList())) {
                Double seconds = timings.get("gui:" + simpleName(p.className));
                weights.put(p.className, seconds != null ? seconds : SECONDS_PER_TEST * countTests(p));
            }
            units = split(sel, o.jobs, weights);
        }

        Set<String> shared = classesInSeveralUnits(units);
        // What each unit is to report: the same enumeration as TestRunner, in the orchestrator's JVM (classes are not initialized).
        Map<String, String> expected = new LinkedHashMap<>(); // kind:id -> unit name
        List<String> loadFailures = new ArrayList<>();
        for (Unit u : units) {
            long timeouts = 0;
            for (TestRunner.Planned p : u.classes) {
                try {
                    Class<?> type = Class.forName(p.className, false, Regress.class.getClassLoader());
                    for (Method m : TestRunner.testMethods(type, p.excluded)) {
                        String key = key(u, TestRunner.id(type, m), shared);
                        u.expected.add(key);
                        expected.put(key, u.name);
                        timeouts += m.getAnnotation(Test.class).timeout();
                    }
                } catch (Throwable t) {
                    loadFailures.add(u.kind + ":" + p.className + " (does not load: " + t + ")");
                }
            }
            u.limitMs = timeouts + UNIT_MARGIN_MS;
        }
        if (expected.isEmpty() && loadFailures.isEmpty()) throw new UsageException("the selectors pick no test");
        writeUnits(new File(o.runDir, "units.txt"), units);

        OUT.println("[regress] run " + o.runDir.getName() + ": " + expected.size() + " tests in " + units.size() + " units"
                + (leftOut.isEmpty() ? "" : ", " + leftOut.size() + " left out"));
        Map<String, Launch> launches = new LinkedHashMap<>();
        for (Unit u : units) {
            if (!launches.containsKey(u.kind)) launches.put(u.kind, Launch.read(new File(o.launchDir, "launch-" + u.kind + ".txt")));
        }

        // Lanes run side by side: every gui unit and the unit tests alone; smoke then dist in one lane (both show the
        // launcher's splash and both have child JVMs extract natives to %TEMP%\.rigflow).
        List<List<Unit>> lanes = new ArrayList<>();
        List<Unit> launcherLane = new ArrayList<>();
        for (Unit u : units) {
            if (u.kind.equals("smoke") || u.kind.equals("dist")) launcherLane.add(u);
            else lanes.add(Collections.singletonList(u));
        }
        if (!launcherLane.isEmpty()) lanes.add(launcherLane);
        ExecutorService pool = Executors.newFixedThreadPool(lanes.size());
        List<Future<?>> futures = new ArrayList<>();
        for (List<Unit> lane : lanes) {
            futures.add(pool.submit(() -> {
                for (Unit u : lane) runUnit(o, tempRoot, u, launches.get(u.kind));
                return null;
            }));
        }
        // Every lane is waited for, also after one failed: each ends its own unit's JVM (at its limit), so none is left running.
        Exception laneFailure = null;
        for (Future<?> f : futures) {
            try {
                f.get();
            } catch (java.util.concurrent.ExecutionException e) {
                if (laneFailure == null) laneFailure = e;
                else laneFailure.addSuppressed(e);
            }
        }
        pool.shutdown();
        if (laneFailure != null) throw laneFailure;

        Map<String, Result> results = new LinkedHashMap<>();
        for (Unit u : units) {
            for (Map.Entry<String, Result> e : readResults(new File(new File(o.runDir, u.name), "results.txt")).entrySet()) {
                results.put(key(u, e.getKey(), shared), e.getValue());
            }
        }
        Set<String> knownSkips = new HashSet<>(), knownFails = new HashSet<>();
        for (String line : readLines(new File(resources, "baseline.txt"))) {
            String[] parts = line.split("\\s+", 3);
            if (parts.length < 2) continue;
            if (parts[0].equals("SKIP")) knownSkips.add(parts[1]);
            else if (parts[0].equals("FAIL")) knownFails.add(parts[1]);
        }
        Verdict v = judge(expected, results, knownSkips, knownFails);
        v.newFailures.addAll(loadFailures);

        List<String> notDeleted = new ArrayList<>();
        for (Unit u : units) {
            File dir = new File(tempRoot, u.name);
            boolean unitPassed = u.expected.stream().allMatch(k -> v.outcome.get(k).equals("PASS") || v.outcome.get(k).equals("SKIP") || v.outcome.get(k).equals("KNOWN_FAIL"));
            deleteTree(new File(dir, "tmp"), notDeleted);
            if (unitPassed) deleteTree(dir, notDeleted);
            else u.keptHome = new File(dir, "home").getPath();
        }
        if (tempRoot.isDirectory() && tempRoot.list().length == 0) deleteTree(tempRoot, notDeleted);
        updateTimings(new File(regression, "timings.txt"), units, results);
        String rerun = rerunCommand(v, expected, units);
        long seconds = (System.nanoTime() - started) / 1000000000L;
        writeSummary(o, units, leftOut, v, results, rerun, notDeleted, seconds);
        Files.copy(new File(o.runDir, "summary.json").toPath(), new File(regression, "latest.json").toPath(), StandardCopyOption.REPLACE_EXISTING);
        pruneRuns(regression, o.runDir);
        pruneTemp(tempRoot.getParentFile(), regression);

        OUT.println("[regress] " + (v.passes() ? "PASS" : "FAIL") + ": " + v.passed + " passed, " + v.knownSkips + " known skips, "
                + v.newFailures.size() + " new failures, " + v.newSkips.size() + " new skips, " + seconds + " s");
        for (String f : v.newFailures) OUT.println("[regress]   new failure: " + f + " " + v.outcome.getOrDefault(f, ""));
        for (String s : v.newSkips) OUT.println("[regress]   new skip: " + s);
        if (!rerun.isEmpty()) OUT.println("[regress] not run: " + rerun);
        OUT.println("[regress] summary: " + new File(o.runDir, "summary.txt").getPath());
        return v.passes() ? 0 : 1;
    }

    private static int countTests(TestRunner.Planned p) {
        try {
            return Math.max(1, TestRunner.testMethods(Class.forName(p.className, false, Regress.class.getClassLoader()), p.excluded).size());
        } catch (Throwable t) {
            return 1;
        }
    }

    /** How build.sh starts a test JVM of one kind: java, environment, JVM arguments, class path. */
    static final class Launch {
        String java, classPath;
        final Map<String, String> env = new LinkedHashMap<>();
        final List<String> args = new ArrayList<>();

        static Launch read(File file) throws IOException {
            Launch l = new Launch();
            for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
                int eq = line.indexOf('=');
                if (eq < 0) continue;
                String key = line.substring(0, eq), value = line.substring(eq + 1);
                switch (key) {
                    case "java": l.java = value; break;
                    case "cp": l.classPath = value; break;
                    case "arg": l.args.add(value); break;
                    case "env": {
                        int e = value.indexOf('=');
                        l.env.put(value.substring(0, e), value.substring(e + 1));
                        break;
                    }
                    default: break;
                }
            }
            if (l.java == null || l.classPath == null) throw new IOException(file + " has no java= or cp= line");
            return l;
        }
    }

    private static void runUnit(Options o, File tempRoot, Unit u, Launch launch) throws Exception {
        File dir = new File(o.runDir, u.name);
        File tempDir = new File(tempRoot, u.name);
        File home = new File(tempDir, "home"), tmp = new File(tempDir, "tmp"), shots = new File(dir, "screenshots");
        for (File f : new File[]{home, tmp, shots}) Files.createDirectories(f.toPath());
        File list = new File(dir, "classes.txt");
        List<String> lines = new ArrayList<>();
        for (TestRunner.Planned p : u.classes) lines.add(plannedLine(p));
        Files.write(list.toPath(), lines, StandardCharsets.UTF_8);
        List<String> command = new ArrayList<>();
        command.add(launch.java);
        for (String a : launch.args) {
            if (a.startsWith("-Duser.home=") || a.startsWith("-Djava.io.tmpdir=") || a.startsWith("-Drigflow.screenshots=")) continue;
            command.add(a);
        }
        command.add("-Duser.home=" + home.getAbsolutePath());
        command.add("-Drigflow.test.throwawayHome=" + home.getAbsolutePath()); // what GuiProjectFixture.requireThrowawayUserData accepts
        command.add("-Djava.io.tmpdir=" + tmp.getAbsolutePath());
        command.add("-Drigflow.screenshots=" + shots.getAbsolutePath());
        command.add("-Drigflow.test.results=" + new File(dir, "results.txt").getAbsolutePath());
        command.add("-Drigflow.test.ownedTmp=true");
        command.add("-cp");
        command.add(o.classesDir.getAbsolutePath() + File.pathSeparator + launch.classPath);
        command.add(TestRunner.class.getName());
        command.add(o.classesDir.getAbsolutePath());
        command.add("--classes");
        command.add(list.getAbsolutePath());
        ProcessBuilder builder = new ProcessBuilder(command).directory(o.root).redirectErrorStream(true)
                .redirectOutput(new File(dir, "out.log"));
        builder.environment().putAll(launch.env);
        long start = System.nanoTime();
        Process process = builder.start();
        try {
            if (!process.waitFor(u.limitMs, TimeUnit.MILLISECONDS)) u.pastLimit = true;
        } catch (InterruptedException | RuntimeException e) {
            OwnedProcesses.endUnit(process.toHandle(), tempDir, OUT); // the run stops here: the unit's JVM must not outlive it
            throw e;
        }
        ByteArrayOutputStream ended = new ByteArrayOutputStream();
        try (PrintStream endedOut = new PrintStream(ended, true, "UTF-8")) {
            // Past the limit: the unit's JVM, its descendants and what runs from the unit's folder. After a normal end only the
            // latter: the descendants of an ended process could be processes that reuse its id.
            OwnedProcesses.endUnit(u.pastLimit ? process.toHandle() : null, tempDir, endedOut);
        }
        u.leftProcesses = ended.toString("UTF-8").trim();
        process.waitFor(10, TimeUnit.SECONDS);
        u.exitCode = process.isAlive() ? -1 : process.exitValue();
        u.seconds = (System.nanoTime() - start) / 1000000000L;
        Map<String, Result> results = readResults(new File(dir, "results.txt"));
        int passed = 0, failed = 0, skipped = 0;
        for (Result r : results.values()) {
            if (r.status.equals("PASS")) passed++;
            else if (r.status.equals("SKIP")) skipped++;
            else failed++;
        }
        synchronized (OUT) {
            OUT.println("[regress] " + u.name + " done in " + u.seconds + " s: " + passed + " passed, " + failed + " failed, " + skipped
                    + " skipped, " + (u.expected.size() - results.size() > 0 ? (u.expected.size() - results.size()) + " without a result, " : "")
                    + "exit " + u.exitCode + (u.pastLimit ? ", ended past its limit of " + u.limitMs / 1000 + " s" : ""));
            if (!u.leftProcesses.isEmpty()) OUT.println("[regress]   " + u.leftProcesses.replace("\n", "\n[regress]   "));
        }
    }

    static String plannedLine(TestRunner.Planned p) {
        StringBuilder b = new StringBuilder(p.className);
        for (String m : p.excluded) b.append("#-").append(m);
        return b.toString();
    }

    static void writeUnits(File file, List<Unit> units) throws IOException {
        List<String> lines = new ArrayList<>();
        for (Unit u : units) {
            lines.add("unit " + u.name + " " + u.kind);
            for (TestRunner.Planned p : u.classes) lines.add(plannedLine(p));
        }
        Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
    }

    /** units.txt: "unit &lt;name&gt; &lt;kind&gt;" lines, each followed by the unit's class lines (Class or Class#-method). */
    static List<Unit> readUnits(File file) throws IOException, UsageException {
        if (!file.isFile()) throw new UsageException("no units file " + file);
        List<Unit> units = new ArrayList<>();
        Unit current = null;
        for (String raw : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            if (line.startsWith("unit ")) {
                String[] parts = line.split("\\s+");
                if (parts.length != 3 || !KINDS.contains(parts[2])) throw new UsageException("bad unit line in " + file + ": " + line);
                current = new Unit(parts[1], parts[2]);
                units.add(current);
                continue;
            }
            if (current == null) throw new UsageException(file + " has a class before its first unit line");
            String[] parts = line.split("#-");
            current.classes.add(new TestRunner.Planned(parts[0].trim(), new LinkedHashSet<>(Arrays.asList(parts).subList(1, parts.length))));
        }
        return units;
    }

    static Map<String, Result> readResults(File file) throws IOException {
        Map<String, Result> results = new LinkedHashMap<>();
        if (!file.isFile()) return results;
        for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
            String[] parts = line.split(" ", 4);
            if (parts.length < 3) continue;
            long ms;
            try {
                ms = Long.parseLong(parts[2]);
            } catch (NumberFormatException e) {
                continue;
            }
            results.put(parts[1], new Result(parts[0], ms, parts.length > 3 ? parts[3] : null));
        }
        return results;
    }

    static List<String> readLines(File file) throws IOException {
        List<String> lines = new ArrayList<>();
        if (!file.isFile()) return lines;
        for (String raw : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
            String line = raw.trim();
            if (!line.isEmpty() && !line.startsWith("#")) lines.add(line);
        }
        return lines;
    }

    static Map<String, Double> readTimings(File file) throws IOException {
        Map<String, Double> timings = new TreeMap<>();
        for (String line : readLines(file)) {
            String[] parts = line.split("\\s+");
            if (parts.length == 2) timings.put(parts[0], Double.parseDouble(parts[1]));
        }
        return timings;
    }

    /** Records the seconds of every class whose tests all have a result, for the next split. */
    private static void updateTimings(File file, List<Unit> units, Map<String, Result> results) throws IOException {
        Map<String, Double> timings = readTimings(file);
        for (Unit u : units) {
            Map<String, Double> sums = new LinkedHashMap<>();
            Set<String> incomplete = new HashSet<>();
            for (String key : u.expected) {
                String base = baseKey(key); // a unit name may have a dot
                String cls = base.substring(base.indexOf(':') + 1, base.lastIndexOf('.'));
                Result r = results.get(key);
                if (r == null || r.status.equals("NOT_RUN")) incomplete.add(cls);
                else sums.merge(cls, r.ms / 1000.0, Double::sum);
            }
            for (Map.Entry<String, Double> e : sums.entrySet()) {
                if (!incomplete.contains(e.getKey())) timings.put(u.kind + ":" + e.getKey(), e.getValue());
            }
        }
        List<String> lines = new ArrayList<>();
        lines.add("# seconds per class of the last regression run that finished it (kind:SimpleName); used to split the GUI tests");
        for (Map.Entry<String, Double> e : timings.entrySet()) lines.add(e.getKey() + " " + String.format(Locale.ROOT, "%.1f", e.getValue()));
        Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
    }

    /** The command that runs the classes with a test that did not run (NOT_RUN or no result), per kind. */
    static String rerunCommand(Verdict v, Map<String, String> expected, List<Unit> units) {
        Map<String, Set<String>> byKind = new LinkedHashMap<>();
        for (String key : expected.keySet()) {
            String outcome = v.outcome.get(key);
            if (!"NOT_RUN".equals(outcome) && !"MISSING".equals(outcome)) continue;
            String kind = key.substring(0, key.indexOf(':'));
            String base = baseKey(key); // a unit name may have a dot
            String cls = base.substring(base.indexOf(':') + 1, base.lastIndexOf('.'));
            // --class matches part of the full name: the leading dot starts the match at the package separator, so
            // PathGuiTest does not also pick SaveAsAudioPathGuiTest.
            byKind.computeIfAbsent(kind, k -> new LinkedHashSet<>()).add("." + cls);
        }
        List<String> commands = new ArrayList<>();
        for (Map.Entry<String, Set<String>> e : byKind.entrySet()) {
            commands.add("./build.sh regress --kind " + e.getKey() + " --class " + String.join(",", e.getValue()));
        }
        return String.join(" ; ", commands);
    }

    private static void deleteTree(File file, List<String> notDeleted) {
        File[] children = file.listFiles();
        if (children != null) for (File c : children) deleteTree(c, notDeleted);
        if (file.exists() && !file.delete()) notDeleted.add(file.getPath());
    }

    /**
     * Keeps the KEEP_RUNS newest run folders (their names sort by time). An older one is deleted only when it has ended:
     * no run holds its lock file (one that finished or died), or it has no lock file but has its summary (a run from
     * before the lock file) or build.sh's not-run.txt (its test sources did not compile). A folder with none of these
     * is still being compiled by build.sh and is left alone.
     */
    private static void pruneRuns(File regression, File current) {
        File[] runs = regression.listFiles(f -> f.isDirectory() && f.getName().matches("\\d{8}-\\d{6}.*"));
        if (runs == null) return;
        Arrays.sort(runs, Comparator.comparing(File::getName));
        List<String> ignored = new ArrayList<>();
        for (int i = 0; i < runs.length - KEEP_RUNS; i++) {
            if (!runs[i].equals(current) && ended(runs[i])) deleteTree(runs[i], ignored);
        }
    }

    private static boolean ended(File run) {
        File lock = new File(run, RUNNING_LOCK);
        if (!lock.isFile()) return new File(run, "summary.json").isFile() || new File(run, NOT_RUN_MARK).isFile();
        try (java.nio.channels.FileChannel channel = java.nio.channels.FileChannel.open(lock.toPath(), java.nio.file.StandardOpenOption.WRITE);
             java.nio.channels.FileLock held = channel.tryLock()) {
            return held != null;
        } catch (IOException | java.nio.channels.OverlappingFileLockException inUse) {
            return false;
        }
    }

    /** Deletes this checkout's temporary run folders whose run folder (in this checkout's build/regression) is gone. */
    private static void pruneTemp(File tempRoots, File regression) {
        File[] runs = tempRoots.listFiles(File::isDirectory);
        if (runs == null) return;
        List<String> ignored = new ArrayList<>();
        for (File run : runs) {
            if (!new File(regression, run.getName()).isDirectory()) deleteTree(run, ignored);
        }
    }

    private static void writeSummary(Options o, List<Unit> units, List<String> leftOut, Verdict v, Map<String, Result> results,
                                     String rerun, List<String> notDeleted, long seconds) throws IOException {
        String commandLine = "./build.sh regress" + (o.userArgs.isEmpty() ? "" : " " + String.join(" ", o.userArgs));
        String note = "Windows may list files the tests opened in its recent documents (not prevented: it is a system setting).";
        StringBuilder j = new StringBuilder();
        j.append("{\n");
        j.append("  \"run\": ").append(q(o.runDir.getName())).append(",\n");
        j.append("  \"started\": ").append(q(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date(System.currentTimeMillis() - seconds * 1000)))).append(",\n");
        j.append("  \"command\": ").append(q(commandLine)).append(",\n");
        j.append("  \"verdict\": ").append(q(v.passes() ? "PASS" : "FAIL")).append(",\n");
        j.append("  \"seconds\": ").append(seconds).append(",\n");
        j.append("  \"counts\": {\"passed\": ").append(v.passed).append(", \"knownSkips\": ").append(v.knownSkips)
                .append(", \"newFailures\": ").append(v.newFailures.size()).append(", \"newSkips\": ").append(v.newSkips.size()).append("},\n");
        j.append("  \"newFailures\": ").append(array(v.newFailures)).append(",\n");
        j.append("  \"newSkips\": ").append(array(v.newSkips)).append(",\n");
        j.append("  \"leftOut\": ").append(array(leftOut)).append(",\n");
        j.append("  \"rerun\": ").append(q(rerun)).append(",\n");
        j.append("  \"notDeleted\": ").append(array(notDeleted)).append(",\n");
        j.append("  \"note\": ").append(q(note)).append(",\n");
        j.append("  \"units\": [\n");
        for (int i = 0; i < units.size(); i++) {
            Unit u = units.get(i);
            List<String> classes = new ArrayList<>();
            for (TestRunner.Planned p : u.classes) classes.add(plannedLine(p));
            j.append("    {\"name\": ").append(q(u.name)).append(", \"kind\": ").append(q(u.kind)).append(", \"seconds\": ").append(u.seconds)
                    .append(", \"exit\": ").append(u.exitCode).append(", \"pastLimit\": ").append(u.pastLimit).append(", \"limitSeconds\": ").append(u.limitMs / 1000)
                    .append(", \"leftProcesses\": ").append(q(u.leftProcesses)).append(", \"keptHome\": ").append(q(u.keptHome)).append(", \"classes\": ").append(array(classes)).append("}")
                    .append(i < units.size() - 1 ? ",\n" : "\n");
        }
        j.append("  ],\n");
        j.append("  \"tests\": {\n");
        int i = 0;
        for (Map.Entry<String, String> e : v.outcome.entrySet()) {
            Result r = results.get(e.getKey());
            j.append("    ").append(q(e.getKey())).append(": {\"outcome\": ").append(q(e.getValue())).append(", \"ms\": ").append(r == null ? -1 : r.ms);
            if (r != null && r.reason != null) j.append(", \"reason\": ").append(q(r.reason));
            j.append("}").append(++i < v.outcome.size() ? ",\n" : "\n");
        }
        j.append("  }\n}\n");
        Files.write(new File(o.runDir, "summary.json").toPath(), j.toString().getBytes(StandardCharsets.UTF_8));

        List<String> t = new ArrayList<>();
        t.add("command: " + commandLine);
        t.add("verdict: " + (v.passes() ? "PASS" : "FAIL") + " (" + v.passed + " passed, " + v.knownSkips + " known skips, "
                + v.newFailures.size() + " new failures, " + v.newSkips.size() + " new skips) in " + seconds + " s");
        for (String f : v.newFailures) t.add("  new failure: " + f + " " + v.outcome.getOrDefault(f, ""));
        for (String s : v.newSkips) t.add("  new skip: " + s);
        if (!rerun.isEmpty()) t.add("not run, run them with: " + rerun);
        t.add("units:");
        for (Unit u : units) {
            t.add("  " + u.name + " (" + u.kind + "): " + u.seconds + " s, exit " + u.exitCode + (u.pastLimit ? ", ended past its limit" : "")
                    + ", " + u.classes.size() + " classes, log " + new File(new File(o.runDir, u.name), "out.log").getPath()
                    + (u.keptHome.isEmpty() ? "" : ", user.home kept at " + u.keptHome));
            if (!u.leftProcesses.isEmpty()) t.add("    " + u.leftProcesses.replace("\n", "\n    "));
        }
        if (!leftOut.isEmpty()) {
            t.add("left out:");
            for (String l : leftOut) t.add("  " + l);
        }
        if (!notDeleted.isEmpty()) {
            t.add("could not delete:");
            for (String d : notDeleted) t.add("  " + d);
        }
        t.add("note: " + note);
        Files.write(new File(o.runDir, "summary.txt").toPath(), t, StandardCharsets.UTF_8);
    }

    private static String array(List<String> values) {
        StringBuilder b = new StringBuilder("[");
        for (int i = 0; i < values.size(); i++) b.append(i > 0 ? ", " : "").append(q(values.get(i)));
        return b.append("]").toString();
    }

    static String q(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) b.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    else b.append(c);
            }
        }
        return b.append('"').toString();
    }
}
