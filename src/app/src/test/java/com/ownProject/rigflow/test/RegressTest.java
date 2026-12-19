package com.ownProject.rigflow.test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * The parts of the regression run behind {@code ./build.sh regress} that need no JVM of their own: the command line
 * ({@link Regress#parse}), the pick of the classes ({@link Regress#select}), the split into units ({@link Regress#split}), the
 * verdict ({@link Regress#judge}), the files it reads and writes, and the class list of {@link TestRunner#plan}. The
 * classes are fake names: nothing is loaded or started here.
 */
public class RegressTest {
    private static final String LEFT_OUT_SCREEN = "shows windows on the screen";

    // ------------------------------------------------------------------ parse

    private static Regress.Options opts(String... user) throws Exception {
        List<String> args = new ArrayList<>();
        args.add("--");
        args.addAll(Arrays.asList(user));
        return Regress.parse(args.toArray(new String[0]));
    }

    @Test(timeout = 30000)
    public void parseTakesTheInternalOptionsBeforeTheDoubleDash() throws Exception {
        Regress.Options o = Regress.parse(new String[]{"--run-dir", "run", "--classes-dir", "classes", "--launch-dir", "launch", "--root", "root",
                "--", "--kind", "gui", "--no-build"});
        assertEquals("run dir", new File("run"), o.runDir);
        assertEquals("classes dir", new File("classes"), o.classesDir);
        assertEquals("launch dir", new File("launch"), o.launchDir);
        assertEquals("root", new File("root"), o.root);
        assertEquals("the user's arguments are kept", Arrays.asList("--kind", "gui", "--no-build"), o.userArgs);
        assertEquals("kinds", new LinkedHashSet<>(Collections.singletonList("gui")), o.kinds);
    }

    @Test(timeout = 30000)
    public void parseRejectsAnUnknownInternalOptionAndAMissingValue() {
        assertThrows("unknown internal option", Regress.UsageException.class, () -> Regress.parse(new String[]{"--other", "x", "--"}));
        assertThrows("internal option without a value", Regress.UsageException.class, () -> Regress.parse(new String[]{"--run-dir"}));
        assertThrows("user option without a value", Regress.UsageException.class, () -> opts("--kind"));
        assertThrows("unknown user option", Regress.UsageException.class, () -> opts("--other", "x"));
    }

    @Test(timeout = 30000)
    public void parseWithoutAKindTakesAllFour() throws Exception {
        Regress.Options o = opts();
        assertEquals("all kinds in order", Arrays.asList("unit", "gui", "smoke", "dist"), new ArrayList<>(o.kinds));
        assertFalse("--no-screen is off", o.noScreen);
        assertEquals("jobs", Regress.DEFAULT_JOBS, o.jobs);
        assertTrue("no class filter", o.classes.isEmpty());
        assertNull("no units file", o.unitsFrom);
    }

    @Test(timeout = 30000)
    public void parseKindList() throws Exception {
        assertEquals("a list", Arrays.asList("unit", "smoke"), new ArrayList<>(opts("--kind", "unit,smoke").kinds));
        assertEquals("spaces and empty items are dropped", Arrays.asList("gui", "dist"), new ArrayList<>(opts("--kind", " gui, ,dist").kinds));
        Regress.UsageException e = assertThrows("unknown kind", Regress.UsageException.class, () -> opts("--kind", "unit,mystery"));
        assertTrue("the message names the kind: " + e.getMessage(), e.getMessage().contains("mystery"));
    }

    @Test(timeout = 30000)
    public void parseSelectors() throws Exception {
        Regress.Options o = opts("--class", "A,B", "--no-screen", "--jobs", "2");
        assertEquals("classes", Arrays.asList("A", "B"), o.classes);
        assertTrue("--no-screen", o.noScreen);
        assertEquals("jobs", 2, o.jobs);
    }

    @Test(timeout = 30000)
    public void parseJobs() throws Exception {
        assertEquals("jobs 1", 1, opts("--jobs", "1").jobs);
        assertThrows("--jobs 0", Regress.UsageException.class, () -> opts("--jobs", "0"));
        assertThrows("--jobs -2", Regress.UsageException.class, () -> opts("--jobs", "-2"));
        assertThrows("--jobs that is no number", Regress.UsageException.class, () -> opts("--jobs", "many"));
    }

    @Test(timeout = 30000)
    public void parseUnitsFromTakesNoOtherSelector() throws Exception {
        Regress.Options o = opts("--units-from", "some/units.txt", "--jobs", "2", "--no-build");
        assertEquals("units file", new File("some/units.txt"), o.unitsFrom);
        assertThrows("with --kind", Regress.UsageException.class, () -> opts("--units-from", "u.txt", "--kind", "gui"));
        assertThrows("with --class", Regress.UsageException.class, () -> opts("--class", "A", "--units-from", "u.txt"));
        assertThrows("with --no-screen", Regress.UsageException.class, () -> opts("--units-from", "u.txt", "--no-screen"));
    }

    // ------------------------------------------------------------------ select

    private static Map<String, List<String>> fakeClasses() {
        Map<String, List<String>> m = new LinkedHashMap<>();
        m.put("unit", Arrays.asList("com.t.KeyboardLayoutTest", "com.t.BrokenPrefsTest", "com.t.PlainTest"));
        m.put("gui", Arrays.asList("com.t.SkinDeleteMembershipGuiTest", "com.t.DuplicateSkinConstraintsGuiTest",
                "com.t.NativeFileDialogGuiTest", "com.t.PerfBaselineGuiTest", "com.t.OtherGuiTest"));
        m.put("smoke", Arrays.asList("com.t.DistSmokeTest", "com.t.LauncherSmokeTest"));
        m.put("dist", Arrays.asList("com.t.DistSmokeTest", "com.t.LauncherSmokeTest"));
        return m;
    }

    private static List<String> fakeScreen() {
        return Arrays.asList("NativeFileDialogGuiTest", "LauncherSmokeTest#i_editor", "DistSmokeTest#b_window");
    }

    private static Regress.Selection select(String... user) throws Exception {
        return Regress.select(opts(user), fakeClasses(), fakeScreen());
    }

    private static List<String> simpleNames(Regress.Selection sel, String kind) {
        List<String> names = new ArrayList<>();
        for (TestRunner.Planned p : sel.byKind.getOrDefault(kind, Collections.emptyList())) names.add(Regress.simpleName(p.className));
        return names;
    }

    private static boolean leftOutStartsWith(Regress.Selection sel, String prefix) {
        for (String s : sel.leftOut) if (s.startsWith(prefix)) return true;
        return false;
    }

    @Test(timeout = 30000)
    public void selectByKind() throws Exception {
        Regress.Selection gui = select("--kind", "gui");
        assertEquals("only gui", Collections.singletonList("gui"), new ArrayList<>(gui.byKind.keySet()));
        Regress.Selection two = select("--kind", "unit,smoke");
        assertEquals("unit and smoke", Arrays.asList("unit", "smoke"), new ArrayList<>(two.byKind.keySet()));
        assertEquals("every class of the kind", Arrays.asList("KeyboardLayoutTest", "BrokenPrefsTest", "PlainTest"), simpleNames(two, "unit"));
        Regress.Selection all = select();
        assertEquals("without selectors every kind is there", Arrays.asList("unit", "gui", "smoke", "dist"), new ArrayList<>(all.byKind.keySet()));
    }

    @Test(timeout = 30000)
    public void selectByClassTakesAPartOfTheName() throws Exception {
        Regress.Selection sel = select("--class", "SkinDelete,Plain");
        assertEquals("unit", Collections.singletonList("PlainTest"), simpleNames(sel, "unit"));
        assertEquals("gui", Collections.singletonList("SkinDeleteMembershipGuiTest"), simpleNames(sel, "gui"));
        assertTrue("no smoke class", !sel.byKind.containsKey("smoke"));
    }

    @Test(timeout = 30000)
    public void selectorsGiveTheIntersection() throws Exception {
        Regress.Selection sel = select("--kind", "gui", "--class", "Skin");
        assertEquals("gui with Skin in name", Arrays.asList("SkinDeleteMembershipGuiTest", "DuplicateSkinConstraintsGuiTest"), simpleNames(sel, "gui"));
        Regress.Selection narrower = select("--kind", "gui", "--class", "SkinDelete");
        assertEquals("narrowed gui class", Collections.singletonList("SkinDeleteMembershipGuiTest"), simpleNames(narrower, "gui"));
    }

    @Test(timeout = 30000)
    public void performanceMeasurementIsAlwaysLeftOut() throws Exception {
        Regress.Selection all = select();
        assertFalse("not picked", simpleNames(all, "gui").contains("PerfBaselineGuiTest"));
        assertTrue("recorded as left out: " + all.leftOut, leftOutStartsWith(all, "gui:PerfBaselineGuiTest"));
        Regress.Selection named = select("--class", "PerfBaseline");
        assertTrue("not picked even when named", named.byKind.isEmpty());
        assertTrue("recorded as left out when named: " + named.leftOut, leftOutStartsWith(named, "gui:PerfBaselineGuiTest"));
    }

    @Test(timeout = 30000)
    public void noScreenLeavesOutWholeClassesAndNamedMethods() throws Exception {
        Regress.Selection sel = select("--no-screen");
        assertFalse("the class that shows windows is not picked", simpleNames(sel, "gui").contains("NativeFileDialogGuiTest"));
        assertTrue("and recorded: " + sel.leftOut, leftOutStartsWith(sel, "gui:NativeFileDialogGuiTest"));
        assertTrue("with the reason: " + sel.leftOut, sel.leftOut.stream().anyMatch(s -> s.startsWith("gui:NativeFileDialogGuiTest") && s.contains(LEFT_OUT_SCREEN)));
        for (String kind : new String[]{"smoke", "dist"}) {
            TestRunner.Planned launcher = planned(sel, kind, "LauncherSmokeTest");
            assertEquals(kind + " LauncherSmokeTest leaves out the method only", Collections.singleton("i_editor"), launcher.excluded);
            TestRunner.Planned dist = planned(sel, kind, "DistSmokeTest");
            assertEquals(kind + " DistSmokeTest leaves out the method only", Collections.singleton("b_window"), dist.excluded);
            assertTrue(kind + " the method is recorded: " + sel.leftOut, leftOutStartsWith(sel, kind + ":LauncherSmokeTest.i_editor"));
            assertTrue(kind + " the other method is recorded: " + sel.leftOut, leftOutStartsWith(sel, kind + ":DistSmokeTest.b_window"));
        }
        assertTrue("a class with no screen entry leaves out nothing", planned(sel, "unit", "PlainTest").excluded.isEmpty());
    }

    @Test(timeout = 30000)
    public void withoutNoScreenNothingOfTheScreenListIsLeftOut() throws Exception {
        Regress.Selection sel = select();
        assertTrue("the class is picked", simpleNames(sel, "gui").contains("NativeFileDialogGuiTest"));
        assertTrue("no method is left out", planned(sel, "smoke", "LauncherSmokeTest").excluded.isEmpty());
        assertFalse("nothing about the screen is recorded: " + sel.leftOut, sel.leftOut.stream().anyMatch(s -> s.contains(LEFT_OUT_SCREEN)));
    }

    private static TestRunner.Planned planned(Regress.Selection sel, String kind, String simpleName) {
        for (TestRunner.Planned p : sel.byKind.getOrDefault(kind, Collections.emptyList())) {
            if (Regress.simpleName(p.className).equals(simpleName)) return p;
        }
        fail(simpleName + " is not picked for " + kind + ": " + sel.byKind.keySet());
        return null;
    }

    // ------------------------------------------------------------------ split

    private static Regress.Selection guiSelection(String... classNames) {
        Regress.Selection sel = new Regress.Selection();
        List<TestRunner.Planned> list = new ArrayList<>();
        for (String name : classNames) list.add(new TestRunner.Planned(name, new LinkedHashSet<>()));
        sel.byKind.put("gui", list);
        return sel;
    }

    private static List<String> classNames(Regress.Unit u) {
        List<String> names = new ArrayList<>();
        for (TestRunner.Planned p : u.classes) names.add(p.className);
        return names;
    }

    @Test(timeout = 30000)
    public void splitMakesAsManyGuiUnitsAsJobsOrClasses() {
        Regress.Selection five = guiSelection("t.AGuiTest", "t.BGuiTest", "t.CGuiTest", "t.DGuiTest", "t.EGuiTest");
        List<Regress.Unit> units = Regress.split(five, 3, new LinkedHashMap<>());
        assertEquals("jobs 3 with 5 classes", 3, units.size());
        assertEquals("names", Arrays.asList("gui-1", "gui-2", "gui-3"), Arrays.asList(units.get(0).name, units.get(1).name, units.get(2).name));
        for (Regress.Unit u : units) assertEquals(u.name + " kind", "gui", u.kind);

        Regress.Selection two = guiSelection("t.AGuiTest", "t.BGuiTest");
        assertEquals("jobs 10 with 2 classes", 2, Regress.split(two, 10, new LinkedHashMap<>()).size());
        assertEquals("jobs 1", 1, Regress.split(five, 1, new LinkedHashMap<>()).size());
    }

    @Test(timeout = 30000)
    public void splitPutsTheNativeDialogClassInTheFirstUnit() {
        Regress.Selection sel = guiSelection("t.HeavyGuiTest", "t.MidGuiTest", "t.LightGuiTest", "t." + Regress.PINNED_GUI_CLASS);
        Map<String, Double> weights = new LinkedHashMap<>();
        weights.put("t.HeavyGuiTest", 100.0);
        weights.put("t.MidGuiTest", 50.0);
        weights.put("t.LightGuiTest", 10.0);
        weights.put("t." + Regress.PINNED_GUI_CLASS, 1.0); // alone by weight it would go to the lightest unit, gui-2
        List<Regress.Unit> units = Regress.split(sel, 2, weights);
        assertEquals("gui-1", Arrays.asList("t.HeavyGuiTest", "t." + Regress.PINNED_GUI_CLASS), classNames(units.get(0)));
        assertEquals("gui-2", Arrays.asList("t.LightGuiTest", "t.MidGuiTest"), classNames(units.get(1)));

        Map<String, Double> heavyPinned = new LinkedHashMap<>(weights);
        heavyPinned.put("t." + Regress.PINNED_GUI_CLASS, 500.0);
        List<Regress.Unit> second = Regress.split(sel, 2, heavyPinned);
        assertTrue("first unit has the class: " + classNames(second.get(0)), classNames(second.get(0)).contains("t." + Regress.PINNED_GUI_CLASS));
        assertFalse("the other unit has not: " + classNames(second.get(1)), classNames(second.get(1)).contains("t." + Regress.PINNED_GUI_CLASS));
    }

    @Test(timeout = 30000)
    public void splitGivesTheLongestClassFirstToTheLightestUnitAndSortsByName() {
        Regress.Selection sel = guiSelection("t.VGuiTest", "t.WGuiTest", "t.XGuiTest", "t.YGuiTest", "t.ZGuiTest");
        Map<String, Double> weights = new LinkedHashMap<>();
        weights.put("t.ZGuiTest", 9.0);
        weights.put("t.YGuiTest", 8.0);
        weights.put("t.XGuiTest", 7.0);
        weights.put("t.WGuiTest", 6.0);
        weights.put("t.VGuiTest", 5.0);
        // Z to gui-1 (9), Y to gui-2 (8), X to gui-2 (15), W to gui-1 (15), V to gui-1 (20)
        List<Regress.Unit> units = Regress.split(sel, 2, weights);
        assertEquals("gui-1 by name", Arrays.asList("t.VGuiTest", "t.WGuiTest", "t.ZGuiTest"), classNames(units.get(0)));
        assertEquals("gui-2 by name", Arrays.asList("t.XGuiTest", "t.YGuiTest"), classNames(units.get(1)));
        assertEquals("weight of gui-1", 20L, Math.round(units.get(0).weight));
        assertEquals("weight of gui-2", 15L, Math.round(units.get(1).weight));
    }

    @Test(timeout = 30000)
    public void splitMakesOneUnitPerOtherKind() {
        Regress.Selection sel = new Regress.Selection();
        sel.byKind.put("unit", Arrays.asList(new TestRunner.Planned("t.BTest", new LinkedHashSet<>()), new TestRunner.Planned("t.ATest", new LinkedHashSet<>())));
        sel.byKind.put("smoke", Collections.singletonList(new TestRunner.Planned("t.ASmokeTest", new LinkedHashSet<>())));
        sel.byKind.put("dist", Arrays.asList(new TestRunner.Planned("t.ASmokeTest", new LinkedHashSet<>()), new TestRunner.Planned("t.BSmokeTest", new LinkedHashSet<>())));
        List<Regress.Unit> units = Regress.split(sel, 4, new LinkedHashMap<>());
        assertEquals("units", 3, units.size());
        assertEquals("unit name", "unit", units.get(0).name);
        assertEquals("unit kind", "unit", units.get(0).kind);
        assertEquals("unit classes keep their order", Arrays.asList("t.BTest", "t.ATest"), classNames(units.get(0)));
        assertEquals("smoke name", "smoke", units.get(1).name);
        assertEquals("dist name", "dist", units.get(2).name);
        assertEquals("dist classes", Arrays.asList("t.ASmokeTest", "t.BSmokeTest"), classNames(units.get(2)));
    }

    // ------------------------------------------------------------------ judge

    private static Regress.Result result(String status) {
        return new Regress.Result(status, 10, status.equals("PASS") ? null : "because");
    }

    private static Map<String, String> expected(String... keys) {
        Map<String, String> m = new LinkedHashMap<>();
        for (String k : keys) m.put(k, "unit");
        return m;
    }

    private static Map<String, Regress.Result> results(String... keyAndStatus) {
        Map<String, Regress.Result> m = new LinkedHashMap<>();
        for (int i = 0; i < keyAndStatus.length; i += 2) m.put(keyAndStatus[i], result(keyAndStatus[i + 1]));
        return m;
    }

    private static Set<String> set(String... values) {
        return new HashSet<>(Arrays.asList(values));
    }

    @Test(timeout = 30000)
    public void judgePassingTests() {
        Regress.Verdict v = Regress.judge(expected("unit:X.a", "unit:X.b"), results("unit:X.a", "PASS", "unit:X.b", "PASS"), set(), set());
        assertEquals("outcome a", "PASS", v.outcome.get("unit:X.a"));
        assertEquals("passed", 2, v.passed);
        assertTrue("no failures", v.newFailures.isEmpty() && v.newSkips.isEmpty());
        assertTrue("passes", v.passes());
    }

    @Test(timeout = 30000)
    public void judgeKnownAndNewSkips() {
        Regress.Verdict known = Regress.judge(expected("unit:X.a", "unit:X.b"), results("unit:X.a", "PASS", "unit:X.b", "SKIP"), set("unit:X.b"), set());
        assertEquals("known skip", "SKIP", known.outcome.get("unit:X.b"));
        assertEquals("known skips", 1, known.knownSkips);
        assertTrue("a known skip is no failure and no new skip", known.newFailures.isEmpty() && known.newSkips.isEmpty());
        assertTrue("passes", known.passes());

        Regress.Verdict fresh = Regress.judge(expected("unit:X.a", "unit:X.b"), results("unit:X.a", "PASS", "unit:X.b", "SKIP"), set(), set());
        assertEquals("new skip", "NEW_SKIP", fresh.outcome.get("unit:X.b"));
        assertEquals("listed", Collections.singletonList("unit:X.b"), fresh.newSkips);
        assertTrue("a new skip is no new failure", fresh.newFailures.isEmpty());
        assertFalse("does not pass", fresh.passes());
    }

    @Test(timeout = 30000)
    public void judgeFailuresAndKnownFailures() {
        Regress.Verdict failed = Regress.judge(expected("unit:X.a", "unit:X.b"), results("unit:X.a", "PASS", "unit:X.b", "FAIL"), set(), set());
        assertEquals("fail", "FAIL", failed.outcome.get("unit:X.b"));
        assertEquals("listed", Collections.singletonList("unit:X.b"), failed.newFailures);
        assertFalse("does not pass", failed.passes());

        Regress.Verdict known = Regress.judge(expected("unit:X.a", "unit:X.b"), results("unit:X.a", "PASS", "unit:X.b", "FAIL"), set(), set("unit:X.b"));
        assertEquals("known fail", "KNOWN_FAIL", known.outcome.get("unit:X.b"));
        assertTrue("a known failure is not a new failure", known.newFailures.isEmpty());
        assertTrue("passes with the other test passing", known.passes());
    }

    @Test(timeout = 30000)
    public void judgeTimeoutNotRunMissingAndUnexpected() {
        Regress.Verdict v = Regress.judge(expected("unit:X.a", "unit:X.b", "unit:X.c", "unit:X.d"),
                results("unit:X.a", "TIMEOUT", "unit:X.b", "NOT_RUN", "unit:X.c", "PASS", "unit:Y.extra", "PASS"), set(), set());
        assertEquals("timeout", "TIMEOUT", v.outcome.get("unit:X.a"));
        assertEquals("not run", "NOT_RUN", v.outcome.get("unit:X.b"));
        assertEquals("no result", "MISSING", v.outcome.get("unit:X.d"));
        assertTrue("a result nobody expected: " + v.outcome.get("unit:Y.extra"), v.outcome.get("unit:Y.extra").startsWith("UNEXPECTED"));
        assertEquals("new failures", new HashSet<>(Arrays.asList("unit:X.a", "unit:X.b", "unit:X.d", "unit:Y.extra")), new HashSet<>(v.newFailures));
        assertEquals("passed", 1, v.passed);
        assertFalse("does not pass", v.passes());
    }

    @Test(timeout = 30000)
    public void judgeKeepsKindsApart() {
        Map<String, String> expected = expected("smoke:X.a", "dist:X.a");
        Map<String, Regress.Result> results = results("smoke:X.a", "SKIP", "dist:X.a", "SKIP");
        Regress.Verdict v = Regress.judge(expected, results, set("smoke:X.a"), set());
        assertEquals("smoke is known", "SKIP", v.outcome.get("smoke:X.a"));
        assertEquals("dist is not covered by the smoke line", "NEW_SKIP", v.outcome.get("dist:X.a"));
        assertEquals("new skips", Collections.singletonList("dist:X.a"), v.newSkips);
        assertFalse("does not pass", v.passes());

        Regress.Verdict failed = Regress.judge(expected("unit:X.a", "gui:X.a"), results("unit:X.a", "FAIL", "gui:X.a", "FAIL"), set(), set("unit:X.a"));
        assertEquals("unit known", "KNOWN_FAIL", failed.outcome.get("unit:X.a"));
        assertEquals("gui is not", "FAIL", failed.outcome.get("gui:X.a"));
    }

    @Test(timeout = 30000)
    public void passesNeedsAPassOrAKnownSkipAndNoNewFailureOrSkip() {
        assertFalse("nothing at all", Regress.judge(expected(), results(), set(), set()).passes());
        assertTrue("known skip only", Regress.judge(expected("unit:X.a"), results("unit:X.a", "SKIP"), set("unit:X.a"), set()).passes());
        assertFalse("known failure only", Regress.judge(expected("unit:X.a"), results("unit:X.a", "FAIL"), set(), set("unit:X.a")).passes());
        assertFalse("new skip only", Regress.judge(expected("unit:X.a"), results("unit:X.a", "SKIP"), set(), set()).passes());
        assertTrue("pass and known skip", Regress.judge(expected("unit:X.a", "unit:X.b"), results("unit:X.a", "PASS", "unit:X.b", "SKIP"), set("unit:X.b"), set()).passes());
        assertFalse("pass and new skip", Regress.judge(expected("unit:X.a", "unit:X.b"), results("unit:X.a", "PASS", "unit:X.b", "SKIP"), set(), set()).passes());
    }

    // ------------------------------------------------------------------ classes in several units: key, baseKey

    private static Regress.Unit unitOf(String name, String kind, String... classNames) {
        Regress.Unit u = new Regress.Unit(name, kind);
        for (String c : classNames) u.classes.add(new TestRunner.Planned(c, new LinkedHashSet<>()));
        return u;
    }

    @Test(timeout = 30000)
    public void classesInSeveralUnitsFindsAClassThatTwoUnitsRun() {
        Regress.Unit first = unitOf("gui-1", "gui", "t.AGuiTest", "t.BGuiTest");
        Regress.Unit second = unitOf("gui-2", "gui", "t.AGuiTest", "t.CGuiTest");
        assertEquals("only the class in both units", Collections.singleton("gui:AGuiTest"), Regress.classesInSeveralUnits(Arrays.asList(first, second)));
        assertTrue("no unit shares nothing", Regress.classesInSeveralUnits(Arrays.asList(unitOf("gui-1", "gui", "t.AGuiTest"), unitOf("gui-2", "gui", "t.BGuiTest"))).isEmpty());
        assertTrue("no units", Regress.classesInSeveralUnits(new ArrayList<>()).isEmpty());
    }

    @Test(timeout = 30000)
    public void classesInSeveralUnitsCountsAClassTwiceInOneUnitOnce() {
        Regress.Unit twice = unitOf("gui-1", "gui", "t.AGuiTest", "t.AGuiTest");
        Regress.Unit other = unitOf("gui-2", "gui", "t.BGuiTest");
        assertTrue("two lines of one class in one unit", Regress.classesInSeveralUnits(Arrays.asList(twice, other)).isEmpty());
        assertTrue("alone", Regress.classesInSeveralUnits(Collections.singletonList(twice)).isEmpty());

        Regress.Unit third = unitOf("gui-3", "gui", "t.AGuiTest");
        assertEquals("a third unit with the class makes it shared", Collections.singleton("gui:AGuiTest"), Regress.classesInSeveralUnits(Arrays.asList(twice, other, third)));
    }

    @Test(timeout = 30000)
    public void classesInSeveralUnitsKeepsKindsApart() {
        Regress.Unit smoke = unitOf("smoke", "smoke", "t.DistSmokeTest", "t.LauncherSmokeTest");
        Regress.Unit dist = unitOf("dist", "dist", "t.DistSmokeTest");
        assertTrue("the same class in a smoke and a dist unit is no overlap", Regress.classesInSeveralUnits(Arrays.asList(smoke, dist)).isEmpty());

        Regress.Unit guiOne = unitOf("gui-1", "gui", "t.AGuiTest");
        Regress.Unit guiTwo = unitOf("gui-2", "gui", "t.AGuiTest");
        assertEquals("with a gui overlap beside them only the gui class is shared", Collections.singleton("gui:AGuiTest"),
                Regress.classesInSeveralUnits(Arrays.asList(smoke, guiOne, dist, guiTwo)));
    }

    @Test(timeout = 30000)
    public void classesInSeveralUnitsTakesTheSimpleClassName() {
        Regress.Unit first = unitOf("gui-1", "gui", "a.b.AGuiTest");
        Regress.Unit second = unitOf("gui-2", "gui", "c.AGuiTest");
        assertEquals("the kind and the simple name", Collections.singleton("gui:AGuiTest"), Regress.classesInSeveralUnits(Arrays.asList(first, second)));
    }

    @Test(timeout = 30000)
    public void keyAddsTheUnitOnlyToTheClassesInSeveralUnits() {
        Regress.Unit first = unitOf("gui-1", "gui", "t.AGuiTest", "t.BGuiTest");
        Regress.Unit second = unitOf("gui-2", "gui", "t.AGuiTest", "t.CGuiTest");
        Set<String> shared = Regress.classesInSeveralUnits(Arrays.asList(first, second));
        assertEquals("shared class in the first unit", "gui:AGuiTest.a@gui-1", Regress.key(first, "AGuiTest.a", shared));
        assertEquals("shared class in the second unit", "gui:AGuiTest.a@gui-2", Regress.key(second, "AGuiTest.a", shared));
        assertEquals("another method of it", "gui:AGuiTest.b@gui-2", Regress.key(second, "AGuiTest.b", shared));
        assertEquals("a class of one unit", "gui:BGuiTest.a", Regress.key(first, "BGuiTest.a", shared));
        assertEquals("another class of one unit", "gui:CGuiTest.a", Regress.key(second, "CGuiTest.a", shared));
        assertEquals("nothing shared", "gui:AGuiTest.a", Regress.key(first, "AGuiTest.a", new HashSet<>()));
    }

    @Test(timeout = 30000)
    public void keyOfASharedClassOfAnotherKindHasNoUnit() {
        Regress.Unit smoke = unitOf("smoke", "smoke", "t.DistSmokeTest");
        Regress.Unit dist = unitOf("dist", "dist", "t.DistSmokeTest");
        Regress.Unit guiOne = unitOf("gui-1", "gui", "t.AGuiTest");
        Regress.Unit guiTwo = unitOf("gui-2", "gui", "t.AGuiTest");
        Set<String> shared = Regress.classesInSeveralUnits(Arrays.asList(smoke, dist, guiOne, guiTwo));
        assertEquals("smoke", "smoke:DistSmokeTest.a", Regress.key(smoke, "DistSmokeTest.a", shared));
        assertEquals("dist", "dist:DistSmokeTest.a", Regress.key(dist, "DistSmokeTest.a", shared));
        assertEquals("gui", "gui:AGuiTest.a@gui-1", Regress.key(guiOne, "AGuiTest.a", shared));
    }

    @Test(timeout = 30000)
    public void baseKeyCutsTheUnitOff() {
        assertEquals("with a unit", "gui:AGuiTest.a", Regress.baseKey("gui:AGuiTest.a@gui-2"));
        assertEquals("without a unit", "gui:AGuiTest.a", Regress.baseKey("gui:AGuiTest.a"));
        assertEquals("a unit name with a dash and a digit", "smoke:X.a", Regress.baseKey("smoke:X.a@u-1"));
        assertEquals("a second @ goes with the rest", "unit:X.a", Regress.baseKey("unit:X.a@u@v"));
        assertEquals("a key made by key()", "gui:AGuiTest.a", Regress.baseKey(Regress.key(unitOf("gui-2", "gui"), "AGuiTest.a", set("gui:AGuiTest"))));
    }

    @Test(timeout = 30000)
    public void judgeFindsTheBaselineOfAKeyWithAUnitBySkipAndFail() {
        Regress.Verdict skipped = Regress.judge(expected("smoke:X.a@u1", "smoke:X.b@u1"), results("smoke:X.a@u1", "SKIP", "smoke:X.b@u1", "PASS"), set("smoke:X.a"), set());
        assertEquals("known skip", "SKIP", skipped.outcome.get("smoke:X.a@u1"));
        assertEquals("known skips", 1, skipped.knownSkips);
        assertTrue("no new skip and no failure", skipped.newSkips.isEmpty() && skipped.newFailures.isEmpty());
        assertTrue("passes", skipped.passes());

        Regress.Verdict unknown = Regress.judge(expected("smoke:X.a@u1", "smoke:X.b@u1"), results("smoke:X.a@u1", "SKIP", "smoke:X.b@u1", "PASS"), set("smoke:X.b"), set());
        assertEquals("a skip the baseline does not list", "NEW_SKIP", unknown.outcome.get("smoke:X.a@u1"));
        assertEquals("listed with its unit", Collections.singletonList("smoke:X.a@u1"), unknown.newSkips);

        Regress.Verdict failed = Regress.judge(expected("smoke:X.a@u1", "smoke:X.b@u1"), results("smoke:X.a@u1", "FAIL", "smoke:X.b@u1", "PASS"), set(), set("smoke:X.a"));
        assertEquals("known fail", "KNOWN_FAIL", failed.outcome.get("smoke:X.a@u1"));
        assertTrue("not a new failure", failed.newFailures.isEmpty());
        assertTrue("passes with the other test passing", failed.passes());

        Regress.Verdict newFailure = Regress.judge(expected("smoke:X.a@u1", "smoke:X.b@u1"), results("smoke:X.a@u1", "FAIL", "smoke:X.b@u1", "PASS"), set("smoke:X.a"), set());
        assertEquals("a known skip does not cover a failure", Collections.singletonList("smoke:X.a@u1"), newFailure.newFailures);
    }

    @Test(timeout = 30000)
    public void judgeKnownSkipCoversTheTestInEveryUnit() {
        Regress.Verdict v = Regress.judge(expected("smoke:X.a@u1", "smoke:X.a@u2"), results("smoke:X.a@u1", "SKIP", "smoke:X.a@u2", "SKIP"), set("smoke:X.a"), set());
        assertEquals("first unit", "SKIP", v.outcome.get("smoke:X.a@u1"));
        assertEquals("second unit", "SKIP", v.outcome.get("smoke:X.a@u2"));
        assertEquals("both are known skips", 2, v.knownSkips);
        assertTrue("passes", v.passes());
    }

    @Test(timeout = 30000)
    public void judgeTheSameTestInTwoUnitsWithDifferentResultsIsJudgedPerUnit() {
        Regress.Verdict v = Regress.judge(expected("gui:X.a@u1", "gui:X.a@u2"), results("gui:X.a@u1", "PASS", "gui:X.a@u2", "FAIL"), set(), set());
        assertEquals("the passing unit", "PASS", v.outcome.get("gui:X.a@u1"));
        assertEquals("the failing unit", "FAIL", v.outcome.get("gui:X.a@u2"));
        assertEquals("passed", 1, v.passed);
        assertEquals("one new failure, the unit that failed", Collections.singletonList("gui:X.a@u2"), v.newFailures);
        assertTrue("no new skip", v.newSkips.isEmpty());
        assertFalse("does not pass", v.passes());
    }

    @Test(timeout = 30000)
    public void judgeTheSameTestInTwoUnitsWithOneSkipAndOnePassIsOneNewSkipUnlessKnown() {
        Regress.Verdict v = Regress.judge(expected("gui:X.a@u1", "gui:X.a@u2"), results("gui:X.a@u1", "PASS", "gui:X.a@u2", "SKIP"), set(), set());
        assertEquals("one new skip", Collections.singletonList("gui:X.a@u2"), v.newSkips);
        assertTrue("no failure", v.newFailures.isEmpty());
        Regress.Verdict known = Regress.judge(expected("gui:X.a@u1", "gui:X.a@u2"), results("gui:X.a@u1", "PASS", "gui:X.a@u2", "SKIP"), set("gui:X.a"), set());
        assertEquals("known", 1, known.knownSkips);
        assertTrue("passes", known.passes());
    }

    @Test(timeout = 30000)
    public void rerunCommandTakesTheClassNameOfAKeyWithAUnit() {
        Map<String, String> expected = new LinkedHashMap<>();
        Regress.Verdict v = new Regress.Verdict();
        String[][] tests = {{"gui:Y.c@gui-2", "NOT_RUN"}, {"gui:Y.d@gui-2", "MISSING"}, {"gui:Y.c@gui-3", "NOT_RUN"}, {"gui:Z.e@gui-2", "PASS"},
                {"unit:X.a", "NOT_RUN"}, {"smoke:V.g@u1", "TIMEOUT"}};
        for (String[] t : tests) {
            expected.put(t[0], "u");
            v.outcome.put(t[0], t[1]);
        }
        assertEquals("the class without the method and the unit, once",
                "./build.sh regress --kind gui --class .Y ; ./build.sh regress --kind unit --class .X", Regress.rerunCommand(v, expected, new ArrayList<>()));
    }

    // ------------------------------------------------------------------ files

    @Test(timeout = 30000)
    public void writeUnitsAndReadUnitsRoundTrip() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-regress-test");
        try {
            Regress.Unit gui = new Regress.Unit("gui-1", "gui");
            gui.classes.add(new TestRunner.Planned("t.AGuiTest", new LinkedHashSet<>()));
            gui.classes.add(new TestRunner.Planned("t.BGuiTest", new LinkedHashSet<>(Arrays.asList("m1", "m2"))));
            Regress.Unit unit = new Regress.Unit("unit", "unit");
            unit.classes.add(new TestRunner.Planned("t.CTest", new LinkedHashSet<>(Collections.singletonList("only"))));
            File file = new File(dir, "units.txt");
            Regress.writeUnits(file, Arrays.asList(gui, unit));
            assertEquals("the file", Arrays.asList("unit gui-1 gui", "t.AGuiTest", "t.BGuiTest#-m1#-m2", "unit unit unit", "t.CTest#-only"),
                    Files.readAllLines(file.toPath(), StandardCharsets.UTF_8));

            List<Regress.Unit> read = Regress.readUnits(file);
            assertEquals("units", 2, read.size());
            assertEquals("first name", "gui-1", read.get(0).name);
            assertEquals("first kind", "gui", read.get(0).kind);
            assertEquals("first classes", Arrays.asList("t.AGuiTest", "t.BGuiTest"), classNames(read.get(0)));
            assertTrue("A leaves out nothing", read.get(0).classes.get(0).excluded.isEmpty());
            assertEquals("B leaves out two", new LinkedHashSet<>(Arrays.asList("m1", "m2")), read.get(0).classes.get(1).excluded);
            assertEquals("second name", "unit", read.get(1).name);
            assertEquals("C leaves out one", Collections.singleton("only"), read.get(1).classes.get(0).excluded);

        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    @Test(timeout = 30000)
    public void readUnitsRejectsWrongFiles() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-regress-test");
        try {
            assertThrows("no file", Regress.UsageException.class, () -> Regress.readUnits(new File(dir, "missing.txt")));
            File badKind = new File(dir, "bad-kind.txt");
            Files.write(badKind.toPath(), Collections.singletonList("unit u mystery"), StandardCharsets.UTF_8);
            assertThrows("unknown kind", Regress.UsageException.class, () -> Regress.readUnits(badKind));
            File early = new File(dir, "early.txt");
            Files.write(early.toPath(), Arrays.asList("t.ATest", "unit u unit"), StandardCharsets.UTF_8);
            assertThrows("a class before the first unit line", Regress.UsageException.class, () -> Regress.readUnits(early));
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    @Test(timeout = 30000)
    public void readResultsKeepsTheReasonWithSpaces() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-regress-test");
        try {
            File file = new File(dir, "results.txt");
            Files.write(file.toPath(), Arrays.asList(
                    "PASS A.a 12",
                    "SKIP A.b 3 the distribution folder is given only by dist-smoke",
                    "FAIL A.c 40 java.lang.AssertionError: x: expected <1> but was <2>",
                    "TIMEOUT A.d 3000 did not finish within 3000 ms",
                    "NOT_RUN A.e 0 after the timeout of A.d",
                    "not a result line",
                    "PASS A.f twelve"), StandardCharsets.UTF_8);
            Map<String, Regress.Result> r = Regress.readResults(file);
            assertEquals("lines read (the two that are no results are dropped)", 5, r.size());
            assertEquals("pass", "PASS", r.get("A.a").status);
            assertEquals("pass ms", 12, r.get("A.a").ms);
            assertNull("pass has no reason", r.get("A.a").reason);
            assertEquals("skip", "SKIP", r.get("A.b").status);
            assertEquals("skip reason", "the distribution folder is given only by dist-smoke", r.get("A.b").reason);
            assertEquals("fail reason", "java.lang.AssertionError: x: expected <1> but was <2>", r.get("A.c").reason);
            assertEquals("timeout ms", 3000, r.get("A.d").ms);
            assertEquals("not run", "NOT_RUN", r.get("A.e").status);
            assertEquals("not run reason", "after the timeout of A.d", r.get("A.e").reason);
            assertTrue("no result for a missing file", Regress.readResults(new File(dir, "none.txt")).isEmpty());
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    // ------------------------------------------------------------------ rerunCommand and q

    @Test(timeout = 30000)
    public void rerunCommandNamesTheClassesThatDidNotRunPerKind() {
        Map<String, String> expected = new LinkedHashMap<>();
        Regress.Verdict v = new Regress.Verdict();
        String[][] tests = {{"unit:X.a", "NOT_RUN"}, {"unit:X.b", "PASS"}, {"gui:Y.c", "MISSING"}, {"gui:Y.d", "MISSING"}, {"gui:Z.e", "FAIL"},
                {"gui:W.f", "NOT_RUN"}, {"smoke:V.g", "TIMEOUT"}};
        for (String[] t : tests) {
            expected.put(t[0], "u");
            v.outcome.put(t[0], t[1]);
        }
        assertEquals("only NOT_RUN and MISSING, once per class",
                "./build.sh regress --kind unit --class .X ; ./build.sh regress --kind gui --class .Y,.W", Regress.rerunCommand(v, expected, new ArrayList<>()));

        Regress.Verdict none = new Regress.Verdict();
        none.outcome.put("unit:X.a", "FAIL");
        none.outcome.put("unit:X.b", "TIMEOUT");
        assertEquals("nothing to run again", "", Regress.rerunCommand(none, expected("unit:X.a", "unit:X.b"), new ArrayList<>()));
    }

    @Test(timeout = 30000)
    public void quoteEscapesForJson() {
        assertEquals("plain", "\"abc\"", Regress.q("abc"));
        assertEquals("empty", "\"\"", Regress.q(""));
        assertEquals("quote", "\"a\\\"b\"", Regress.q("a\"b"));
        assertEquals("backslash", "\"C:\\\\x\"", Regress.q("C:\\x"));
        assertEquals("line feed", "\"a\\nb\"", Regress.q("a\nb"));
        assertEquals("carriage return and tab", "\"a\\r\\tb\"", Regress.q("a\r\tb"));
        assertEquals("another control character", "\"\\u0001\"", Regress.q("\u0001"));
        assertEquals("a Korean letter stays", "\"가\"", Regress.q("가"));
    }

    // ------------------------------------------------------------------ TestRunner.plan

    @Test(timeout = 30000)
    public void planReadsTheClassListAndLeavesOutMethods() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-regress-test");
        try {
            File list = new File(dir, "classes.txt");
            Files.write(list.toPath(), Arrays.asList("# a comment", "", "t.AlphaTest", "  t.BetaProbe#-b_hang#-c_after  ", "   ", "# t.Hidden", "t.GammaProbe"), StandardCharsets.UTF_8);
            List<TestRunner.Planned> plan = TestRunner.plan(dir, list, null);
            assertEquals("classes in the order of the list", Arrays.asList("t.AlphaTest", "t.BetaProbe", "t.GammaProbe"), planNames(plan));
            assertTrue("Alpha leaves out nothing", plan.get(0).excluded.isEmpty());
            assertEquals("Beta leaves out two methods", set("b_hang", "c_after"), new HashSet<>(plan.get(1).excluded));
            assertTrue("Gamma leaves out nothing", plan.get(2).excluded.isEmpty());
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    @Test(timeout = 30000)
    public void planFilterKeepsTheClassesWithAPartOfTheName() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-regress-test");
        try {
            File list = new File(dir, "classes.txt");
            Files.write(list.toPath(), Arrays.asList("t.AlphaTest", "t.BetaProbe#-b_hang", "t.GammaProbe"), StandardCharsets.UTF_8);
            assertEquals("one part", Collections.singletonList("t.BetaProbe"), planNames(TestRunner.plan(dir, list, "Beta")));
            assertEquals("a,b: any of them", Arrays.asList("t.AlphaTest", "t.GammaProbe"), planNames(TestRunner.plan(dir, list, "Alpha,Gamma")));
            assertTrue("none", TestRunner.plan(dir, list, "Nothing").isEmpty());
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    @Test(timeout = 30000)
    public void classesOfKindSeparatesUnitGuiAndSmokeClasses() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-regress-test");
        try {
            File pkg = new File(dir, "t/p");
            assertTrue("package folder", pkg.mkdirs());
            for (String name : new String[]{"BUnitTest.class", "AUnitTest.class", "XGuiTest.class", "YSmokeTest.class", "AUnitTest$1Test.class", "Helper.class"}) {
                assertTrue("file " + name, new File(pkg, name).createNewFile());
            }
            assertEquals("unit classes by name, no inner class", Arrays.asList("t.p.AUnitTest", "t.p.BUnitTest"), TestRunner.classesOfKind(dir, false, false));
            assertEquals("gui", Collections.singletonList("t.p.XGuiTest"), TestRunner.classesOfKind(dir, true, false));
            assertEquals("smoke", Collections.singletonList("t.p.YSmokeTest"), TestRunner.classesOfKind(dir, false, true));
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    // ------------------------------------------------------------------ checkoutTempFolder, usage errors

    @Test(timeout = 30000)
    public void checkoutTempFolderIsOneFolderPerCheckoutPath() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-regress-test");
        try {
            File tmp = new File(dir, "tmp");
            File repo = new File(dir, "Repo");
            File other = new File(dir, "Other");
            assertTrue("repo folder", repo.mkdirs());
            assertTrue("other folder", other.mkdirs());
            File first = Regress.checkoutTempFolder(tmp, repo);
            assertEquals("the same root twice", first, Regress.checkoutTempFolder(tmp, repo));
            File lower = new File(dir, "repo");
            assertEquals("the same path in other letter case", first, Regress.checkoutTempFolder(tmp, lower));
            assertFalse("another root", first.equals(Regress.checkoutTempFolder(tmp, other)));
            assertEquals("the parent", new File(tmp, Regress.TEMP_FOLDER), first.getParentFile());
            assertTrue("the name is 8 hex digits: " + first.getName(), first.getName().matches("[0-9a-f]{8}"));
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    @Test(timeout = 30000)
    public void usageErrorLeavesTheNotRunMarkInTheRunFolder() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-regress-test");
        try {
            File other = new File(dir, "other");
            assertTrue("other folder", other.mkdirs());
            String[][] scenes = {{"--kind", "bogus"}, {"--jobs", "0"}};
            for (int n = 0; n < scenes.length; n++) {
                File runDir = new File(dir, "run" + n);
                assertTrue("run folder " + n, runDir.mkdirs());
                List<String> args = new ArrayList<>(Arrays.asList("--run-dir", runDir.getPath(), "--classes-dir", other.getPath(),
                        "--launch-dir", other.getPath(), "--root", other.getPath(), "--"));
                args.addAll(Arrays.asList(scenes[n]));
                String[] argv = args.toArray(new String[0]);
                assertThrows("parse refuses " + Arrays.toString(scenes[n]), Regress.UsageException.class, () -> Regress.parse(argv));
                assertThrows("run refuses " + Arrays.toString(scenes[n]), Regress.UsageException.class, () -> Regress.run(argv));
                File mark = new File(runDir, Regress.NOT_RUN_MARK);
                assertTrue("the mark exists for " + Arrays.toString(scenes[n]), mark.isFile());
                String text = new String(Files.readAllBytes(mark.toPath()), StandardCharsets.UTF_8);
                assertTrue("the mark says usage error: " + text, text.contains("usage error"));
            }
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    // ------------------------------------------------------------------ --check, unknown options

    private static String[] checkArgs(File resources, String... user) {
        List<String> args = new ArrayList<>(Arrays.asList("--check", resources.getPath(), "--"));
        args.addAll(Arrays.asList(user));
        return args.toArray(new String[0]);
    }

    private static void assertMessageHas(String what, Regress.UsageException e, String part) {
        assertTrue(what + ": the message has \"" + part + "\": " + e.getMessage(), e.getMessage().contains(part));
    }

    @Test(timeout = 30000)
    public void checkModeAcceptsGoodArgumentsWithoutARunFolder() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-regress-test");
        try {
            assertEquals("exit code", 0, Regress.run(checkArgs(dir, "--kind", "unit")));
            assertEquals("no user arguments", 0, Regress.run(checkArgs(dir)));
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    @Test(timeout = 30000)
    public void checkModeRefusesWrongUnitsFiles() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-regress-test");
        try {

            File missing = new File(dir, "missing-units.txt");
            Regress.UsageException none = assertThrows("a units file that is not there", Regress.UsageException.class,
                    () -> Regress.run(checkArgs(dir, "--units-from", missing.getPath())));
            assertMessageHas("missing units file", none, "no units file");

            File early = new File(dir, "early-units.txt");
            Files.write(early.toPath(), Arrays.asList("com.x.A", "unit u1 unit"), StandardCharsets.UTF_8);
            Regress.UsageException bad = assertThrows("a units file that starts with a class", Regress.UsageException.class,
                    () -> Regress.run(checkArgs(dir, "--units-from", early.getPath())));
            assertMessageHas("units file with a class first", bad, "has a class before its first unit line");

            File good = new File(dir, "good-units.txt");
            Files.write(good.toPath(), Arrays.asList("unit u1 unit", "com.x.A"), StandardCharsets.UTF_8);
            assertEquals("a right units file", 0, Regress.run(checkArgs(dir, "--units-from", good.getPath())));

            assertFalse("no run folder is named, so no mark is written", new File(dir, Regress.NOT_RUN_MARK).exists());
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    private static final String[] SOURCE_NAMES = {"FooTest", "BarGuiTest", "BazSmokeTest", "IpcXyzTest", "PerfBaselineGuiTest", "Helper", "Foo$InnerTest"};

    private static void makeEmptyFiles(File root, String extension) throws Exception {
        File pkg = new File(root, "a/b");
        assertTrue("package folder", pkg.mkdirs());
        for (String name : SOURCE_NAMES) assertTrue("file " + name, new File(pkg, name + extension).createNewFile());
    }

    @Test(timeout = 30000)
    public void classesOfKindFromSourceFileNamesPicksTheSameAsFromClassFiles() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-regress-test");
        try {
            File src = new File(dir, "src");
            File classes = new File(dir, "classes");
            makeEmptyFiles(src, ".java");
            makeEmptyFiles(classes, ".class");
            List<String> unit = Arrays.asList("a.b.FooTest", "a.b.IpcXyzTest");
            List<String> gui = Arrays.asList("a.b.BarGuiTest", "a.b.PerfBaselineGuiTest");
            List<String> smoke = Collections.singletonList("a.b.BazSmokeTest");
            assertEquals("unit from .java", unit, TestRunner.classesOfKind(src, false, false, ".java"));
            assertEquals("gui from .java", gui, TestRunner.classesOfKind(src, true, false, ".java"));
            assertEquals("smoke from .java", smoke, TestRunner.classesOfKind(src, false, true, ".java"));
            assertEquals("unit from .class", unit, TestRunner.classesOfKind(classes, false, false));
            assertEquals("gui from .class", gui, TestRunner.classesOfKind(classes, true, false));
            assertEquals("smoke from .class", smoke, TestRunner.classesOfKind(classes, false, true));
            assertEquals("unit, the same pick", TestRunner.classesOfKind(classes, false, false), TestRunner.classesOfKind(src, false, false, ".java"));
            assertTrue("no .class file is found in the sources", TestRunner.classesOfKind(src, false, false).isEmpty());
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    @Test(timeout = 30000)
    public void checkModeJudgesTheSelectorsByTheTestSourceFileNames() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-regress-test");
        try {
            File src = new File(dir, "src");
            makeEmptyFiles(src, ".java");
            File res = new File(dir, "res");
            assertTrue("resources folder", res.mkdirs());
            Files.write(new File(res, "screen-tests.txt").toPath(), new byte[0]);
            String none = "the selectors pick no test";

            Regress.UsageException a = assertThrows("--class Fooo", Regress.UsageException.class, () -> Regress.run(checkArgsWithSources(res, src, "--class", "Fooo")));
            assertMessageHas("--class Fooo", a, none);
            assertEquals("--class Foo", 0, Regress.run(checkArgsWithSources(res, src, "--class", "Foo")));
            Regress.UsageException b = assertThrows("a gui class under --kind unit", Regress.UsageException.class,
                    () -> Regress.run(checkArgsWithSources(res, src, "--kind", "unit", "--class", "BarGui")));
            assertMessageHas("--kind unit --class BarGui", b, none);
            Regress.UsageException c = assertThrows("the performance measurement", Regress.UsageException.class,
                    () -> Regress.run(checkArgsWithSources(res, src, "--class", "PerfBaseline")));
            assertMessageHas("--class PerfBaseline", c, none);

            Files.write(new File(res, "screen-tests.txt").toPath(), "BarGuiTest\n".getBytes(StandardCharsets.UTF_8));
            Regress.UsageException f = assertThrows("a class of the screen list under --no-screen", Regress.UsageException.class,
                    () -> Regress.run(checkArgsWithSources(res, src, "--class", "BarGui", "--no-screen")));
            assertMessageHas("--class BarGui --no-screen", f, none);
            assertEquals("the same class without --no-screen", 0, Regress.run(checkArgsWithSources(res, src, "--class", "BarGui")));
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    @Test(timeout = 30000)
    public void checkModeLeavesTheSelectorsAloneWithoutSourcesOrWithAUnitsFile() throws Exception {
        File dir = TestFixtures.tempDir("rigflow-regress-test");
        try {
            File src = new File(dir, "src");
            makeEmptyFiles(src, ".java");
            File res = new File(dir, "res");
            assertTrue("resources folder", res.mkdirs());
            Files.write(new File(res, "screen-tests.txt").toPath(), new byte[0]);

            assertEquals("--class Fooo without --sources", 0, Regress.run(checkArgs(res, "--class", "Fooo")));
            File good = new File(dir, "good-units.txt");
            Files.write(good.toPath(), Arrays.asList("unit u1 unit", "com.x.A"), StandardCharsets.UTF_8);
            assertEquals("a units file with --sources", 0, Regress.run(checkArgsWithSources(res, src, "--units-from", good.getPath())));
        } finally {
            TestFixtures.deleteRecursively(dir);
        }
    }

    private static String[] checkArgsWithSources(File resources, File sources, String... user) {
        List<String> args = new ArrayList<>(Arrays.asList("--check", resources.getPath(), "--sources", sources.getPath(), "--"));
        args.addAll(Arrays.asList(user));
        return args.toArray(new String[0]);
    }

    @Test(timeout = 30000)
    public void parseNamesAnUnknownUserOptionBeforeAMissingValue() throws Exception {
        Regress.UsageException a = assertThrows("--nobuild", Regress.UsageException.class, () -> opts("--nobuild"));
        assertEquals("--nobuild", "unknown option --nobuild", a.getMessage());
        Regress.UsageException b = assertThrows("--kind=gui", Regress.UsageException.class, () -> opts("--kind=gui"));
        assertEquals("--kind=gui", "unknown option --kind=gui", b.getMessage());
        Regress.UsageException c = assertThrows("--kind at the end", Regress.UsageException.class, () -> opts("--kind"));
        assertEquals("--kind at the end", "missing value after --kind", c.getMessage());
    }

    private static List<String> planNames(List<TestRunner.Planned> plan) {
        List<String> names = new ArrayList<>();
        for (TestRunner.Planned p : plan) names.add(p.className);
        return names;
    }
}
