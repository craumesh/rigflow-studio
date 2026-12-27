package org.rigflow.editor.plugin;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import org.rigflow.editor.agent.AgentSession;
import org.rigflow.editor.agent.AgentTool;
import org.rigflow.editor.agent.AgentToolRegistry;
import org.rigflow.editor.agent.AgentToolResult;
import org.rigflow.editor.autorig.AutoRigTemplateEngine;
import org.rigflow.editor.autorig.DrivenKeyEngine;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.hotkey.HotkeyCategory;
import org.rigflow.editor.live.AnimationStateMachine;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.nla.NlaClip;
import org.rigflow.editor.nla.NlaTrack;
import org.rigflow.editor.physics.SpringPhysicsConfig;
import org.rigflow.editor.physics.SpringPhysicsManager;
import org.rigflow.editor.puppet.PuppetRigManager;
import org.rigflow.editor.ui.command.CommandRegistry;
import org.rigflow.editor.ui.command.StudioCommand;
import org.rigflow.editor.ui.pane.ViewRegistry;
import org.rigflow.editor.ui.pane.WorkspaceViewDescriptor;
import org.rigflow.test.TestFixtures;
import org.rigflow.runtime.RigFlowRuntimeFacade;
import org.rigflow.test.Test;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.rigflow.test.Assert.*;

public class PluginRuntimeSdkAndI18nTest {

    @Test
    public void pluginLifecycleRegistersAndUnloadsViewsCommandsAndAgentTools() {
        String pluginId = "test.sample_plugin.lifecycle";
        String viewId = "test.sample_plugin.view";
        String cmdId = "test.sample_plugin.cmd";
        String toolName = "test.sample_plugin_tool";
        AtomicBoolean unloaded = new AtomicBoolean(false);

        RigFlowPlugin plugin = new RigFlowPlugin() {
            @Override public String id() { return pluginId; }
            @Override public String displayName() { return "Sample Test Plugin"; }
            @Override public String version() { return "1.0.0"; }

            @Override
            public void onLoad(PluginContext context) {
                context.registerView(new WorkspaceViewDescriptor(
                        viewId, "Test View", "setup", HotkeyCategory.editor, () -> null));
                context.registerCommand(new StudioCommand(
                        cmdId, StudioCommand.CAT_PLUGIN, "Test Cmd", "Plugin", "", "test cmd", () -> {}));
                context.registerAgentTool(new AgentTool() {
                    @Override public String name() { return toolName; }
                    @Override public String category() { return "plugin"; }
                    @Override public String description() { return "Test plugin tool"; }
                    @Override public String inputSchemaJson() { return "{\"type\":\"object\",\"properties\":{}}"; }
                    @Override public boolean readOnly() { return true; }
                    @Override public AgentToolResult execute(AgentSession session, JsonValue args) {
                        return AgentToolResult.success("{\"ok\":true}");
                    }
                });
            }

            @Override
            public void onUnload() {
                unloaded.set(true);
            }
        };

        try {
            assertTrue("registerBuiltIn", PluginManager.registerBuiltIn(plugin));
            assertNotNull("loaded plugin", PluginManager.find(pluginId));
            assertNotNull("dynamic view registered", ViewRegistry.findDynamicView(viewId));
            assertNotNull("agent tool registered", AgentToolRegistry.find(toolName));
            assertTrue("command registered", CommandRegistry.getCustomCommands().stream()
                    .anyMatch(c -> cmdId.equals(c.id())));

            assertTrue("unloadPlugin", PluginManager.unloadPlugin(pluginId));
            assertTrue("onUnload invoked", unloaded.get());
            assertTrue("plugin removed", PluginManager.find(pluginId) == null);
            assertTrue("dynamic view removed", ViewRegistry.findDynamicView(viewId) == null);
            assertTrue("agent tool removed", AgentToolRegistry.find(toolName) == null);
            assertFalse("command removed", CommandRegistry.getCustomCommands().stream()
                    .anyMatch(c -> cmdId.equals(c.id())));
        } finally {
            PluginManager.unloadPlugin(pluginId);
        }
    }

    @Test
    public void faultyPluginIsIsolatedWithoutAffectingHealthyPlugins() throws Exception {
        String badId = "test.sample_plugin.faulty";
        String goodId = "test.sample_plugin.healthy";
        String leakedTool = "test.sample_plugin_leaked";

        RigFlowPlugin faulty = new RigFlowPlugin() {
            @Override public String id() { return badId; }
            @Override public String displayName() { return "Faulty"; }
            @Override public String version() { return "0.1.0"; }
            @Override public void onLoad(PluginContext context) {
                context.registerAgentTool(new AgentTool() {
                    @Override public String name() { return leakedTool; }
                    @Override public String category() { return "plugin"; }
                    @Override public String description() { return "Should roll back"; }
                    @Override public String inputSchemaJson() { return "{\"type\":\"object\",\"properties\":{}}"; }
                    @Override public boolean readOnly() { return true; }
                    @Override public AgentToolResult execute(AgentSession session, JsonValue args) {
                        return AgentToolResult.success("{}");
                    }
                });
                throw new IllegalStateException("boom");
            }
        };

        RigFlowPlugin healthy = new RigFlowPlugin() {
            @Override public String id() { return goodId; }
            @Override public String displayName() { return "Healthy"; }
            @Override public String version() { return "1.0.0"; }
            @Override public void onLoad(PluginContext context) {}
        };

        Path tempEmpty = Files.createTempDirectory("rigflow-plugins-empty");
        try {
            assertFalse("faulty plugin rejected", PluginManager.registerBuiltIn(faulty));
            assertTrue("faulty tool rolled back", AgentToolRegistry.find(leakedTool) == null);
            assertTrue("healthy plugin loads", PluginManager.registerBuiltIn(healthy));
            assertNotNull("healthy plugin present", PluginManager.find(goodId));

            PluginManager.PluginLoadReport emptyReport = PluginManager.loadJarPlugins(tempEmpty);
            assertEquals("empty dir loaded", 0, emptyReport.loadedCount());
            assertEquals("empty dir errors", 0, emptyReport.errors().size());

            PluginManager.PluginLoadReport missingReport = PluginManager.loadJarPlugins(tempEmpty.resolve("missing"));
            assertEquals("missing dir loaded", 0, missingReport.loadedCount());
            assertEquals("missing dir errors", 0, missingReport.errors().size());
        } finally {
            PluginManager.unloadPlugin(badId);
            PluginManager.unloadPlugin(goodId);
            Files.deleteIfExists(tempEmpty);
        }
    }

    @Test
    public void runtimeFacadeStepsHeadlessStateMachineNlaPuppetAndDrivenKeys() throws Exception {
        TestFixtures.headless(() -> {
            PuppetRigManager.clear();
            SpringPhysicsManager.clear();
            try {
                SkeletonModel sk = new SkeletonModel();
                sk.name = "Hero";
                BoneModel root = new BoneModel();
                root.skeleton = sk;
                root.name = "root";
                root.setupX = 0; root.setupY = 0; root.setupRotation = 0;
                BoneModel arm = new BoneModel();
                arm.skeleton = sk;
                arm.name = "arm";
                arm.parent = root;
                arm.setupX = 10; arm.setupY = 0; arm.setupRotation = 0;
                sk.bones.add(root, arm);

                PuppetRigManager.initializeStandardVtuberRig();
                PuppetRigManager.setParameterValue("ParamAngleX", 15.0f);

                SpringPhysicsConfig cfg = SpringPhysicsConfig.fromPreset(
                        "phys_arm", "Arm", sk.name, List.of("arm"), SpringPhysicsConfig.Preset.HAIR_SILKY);
                SpringPhysicsManager.addOrUpdate(cfg);

                RigFlowRuntimeFacade facade = new RigFlowRuntimeFacade();
                facade.setSkeleton(sk);
                facade.stateMachine().defineParam("speed", AnimationStateMachine.ParamType.FLOAT, 0.0f);
                facade.stateMachine().addState(new AnimationStateMachine.StateNode("idle", "idle", true, 1.0f, 1.0f));
                facade.stateMachine().addState(new AnimationStateMachine.StateNode("run", "run", true, 1.0f, 0.8f));
                facade.stateMachine().setEntryState("idle");
                facade.stateMachine().addTransition(new AnimationStateMachine.StateTransition(
                        "idle", "run", 0.1f, false, 1.0f,
                        List.of(new AnimationStateMachine.Condition("speed", AnimationStateMachine.CompareOp.GT, 0.5f))));

                NlaTrack track = new NlaTrack("base", "Base");
                track.addClip(new NlaClip("clip_idle", "idle", 0.0f, 2.0f, 1.0f, 0.0f, 0.0f, 1.0f, true, NlaClip.MixMode.OVERRIDE));
                facade.nlaSequencer().addTrack(track);
                facade.setSourceDuration("idle", 1.0f);

                facade.drivenKeys().addOrUpdate(new DrivenKeyEngine.DrivenKeyRule(
                        "dk_arm",
                        "ParamAngleX",
                        DrivenKeyEngine.Property.ROTATION,
                        true,
                        "arm",
                        DrivenKeyEngine.Property.ROTATION,
                        false,
                        false,
                        List.of(new DrivenKeyEngine.CurvePoint(-30f, -20f), new DrivenKeyEngine.CurvePoint(30f, 20f))));

                RigFlowRuntimeFacade.StepReport r1 = facade.step(1.0f / 60.0f);
                assertEquals("initial state", "idle", r1.activeStateId());
                assertEquals("active NLA clip", 1, r1.nlaActiveClips());
                assertTrue("puppet params initialized", r1.puppetParamCount() >= 16);
                assertEquals("physics configs", 1, r1.physicsConfigCount());
                assertEquals("driven keys count", 1, r1.drivenKeyRuleCount());
                assertTrue("driven key updated arm animateRotation: " + arm.animateRotation, Math.abs(arm.animateRotation - 10.0f) < 0.5f);

                facade.setParamFloat("speed", 1.0f);
                RigFlowRuntimeFacade.StepReport r2 = facade.step(1.0f / 60.0f);
                assertEquals("transitioned state", "run", r2.activeStateId());
                assertTrue("elapsed grew", r2.elapsedSec() > r1.elapsedSec());

                facade.resetClock();
                assertTrue("clock reset", Math.abs(facade.elapsedSec()) < 1e-6f);
                assertEquals("state reset", "idle", facade.stateMachine().activeStateId());
            } finally {
                PuppetRigManager.clear();
                SpringPhysicsManager.clear();
            }
            return null;
        });
    }

    @Test
    public void koreanLocaleStudioGroupParsesCleanlyWithUniqueBmpKeys() throws Exception {
        Path koPath = Path.of("src/app/src/main/resources/locales/ko.json");
        assertTrue("ko.json exists", Files.isRegularFile(koPath));
        String content = Files.readString(koPath, StandardCharsets.UTF_8);

        // BMP check (no supplementary code points / emojis that break bitmap fonts)
        for (int i = 0; i < content.length(); i++) {
            int cp = content.codePointAt(i);
            assertTrue("ko.json must stay inside BMP: U+" + Integer.toHexString(cp), cp <= 0xFFFF);
            if (cp > 0xFFFF) i++;
        }

        JsonValue root = new JsonReader().parse(content);
        assertNotNull("parsed root", root);
        JsonValue strings = root.get("strings");
        JsonValue tooltips = root.get("tooltips");
        assertNotNull("strings section", strings);
        assertNotNull("tooltips section", tooltips);

        JsonValue studio = strings.get("studio");
        assertNotNull("studio group added", studio);
        assertEquals("Puppet Studio ko", "퍼펫 스튜디오", studio.getString("Puppet Studio"));
        assertEquals("AI Agent / MCP Studio ko", "AI 에이전트 / MCP 스튜디오", studio.getString("AI Agent / MCP Studio"));
        assertEquals("Runtime SDK ko", "런타임 SDK", studio.getString("Runtime SDK"));

        Set<String> stringKeys = new HashSet<>();
        assertUniqueLeafKeys("strings", strings, stringKeys);
        Set<String> tooltipKeys = new HashSet<>();
        assertUniqueLeafKeys("tooltips", tooltips, tooltipKeys);
    }

    @Test
    public void buildScriptDefinesRuntimeSdkTarget() throws Exception {
        Path buildSh = Path.of("build.sh");
        assertTrue("build.sh exists", Files.isRegularFile(buildSh));
        String text = Files.readString(buildSh, StandardCharsets.UTF_8);
        assertTrue("runtime_sdk function defined", text.contains("runtime_sdk()"));
        assertTrue("rigflow-runtime.jar packaged", text.contains("rigflow-runtime.jar"));
        assertTrue("runtime-sdk case target present", text.contains("runtime-sdk)"));
    }

    @Test(timeout = 60000)
    public void theRuntimeSdkWorksWithoutTheEditor() throws Exception {
        try (RuntimeSdkLoader sdk = new RuntimeSdkLoader()) {
            assertThrows("the runtime SDK has no EditorGlobals", ClassNotFoundException.class,
                    () -> sdk.loadClass("org.rigflow.editor.app.EditorGlobals"));
            Class<?> calls = sdk.loadClass(RuntimeSdkCalls.class.getName());
            assertTrue("the calls are made inside the runtime SDK", calls != RuntimeSdkCalls.class && calls.getClassLoader() == sdk);
            List<?> problems = (List<?>) calls.getMethod("problems").invoke(null);
            assertTrue("in the runtime SDK: " + problems, problems.isEmpty());
        }
    }

    /**
     * Sees the JDK, the libGDX core, and the classes that runtime_sdk() in build.sh puts into rigflow-runtime.jar,
     * taken from the class path of the tests. {@link RuntimeSdkCalls} is the only other class.
     */
    private static final class RuntimeSdkLoader extends URLClassLoader {
        private final List<String> packages;
        private final List<String> classes;

        RuntimeSdkLoader() throws IOException {
            super(new URL[] { gdxCore().toUri().toURL() }, ClassLoader.getPlatformClassLoader());
            String script = Files.readString(Path.of("build.sh"), StandardCharsets.UTF_8);
            String body = script.substring(script.indexOf("\nruntime_sdk() {"));
            this.packages = listed(body, "pkg");
            this.classes = listed(body, "extra_cls");
        }

        private static Path gdxCore() throws IOException {
            try (Stream<Path> jars = Files.list(Path.of("libs/gdx"))) {
                return jars.filter(p -> p.getFileName().toString().matches("gdx-[0-9][0-9.]*\\.jar")).sorted().findFirst()
                        .orElseThrow(() -> new AssertionError("no libGDX core in libs/gdx"));
            }
        }

        /** The words of {@code for <variable> in ...; do}. */
        private static List<String> listed(String body, String variable) {
            Matcher loop = Pattern.compile("for " + variable + " in ([^;]*); do").matcher(body);
            assertTrue("runtime_sdk() has a list of " + variable, loop.find());
            List<String> words = Arrays.stream(loop.group(1).split("[\\s\\\\]+")).filter(w -> !w.isEmpty())
                    .map(w -> w.startsWith("'") && w.endsWith("'") ? w.substring(1, w.length() - 1) : w).toList();
            assertTrue("entries of " + variable + ": " + words, !words.isEmpty() && words.stream().allMatch(w -> w.startsWith("org/rigflow/")));
            return words;
        }

        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            if (!name.startsWith("org.rigflow.")) return super.findClass(name);
            String file = name.replace('.', '/') + ".class";
            if (!name.equals(RuntimeSdkCalls.class.getName()) && !this.classes.contains(file)
                    && this.packages.stream().noneMatch(p -> file.startsWith(p + "/"))) throw new ClassNotFoundException(name);
            try (InputStream in = PluginRuntimeSdkAndI18nTest.class.getClassLoader().getResourceAsStream(file)) {
                if (in == null) throw new ClassNotFoundException(name);
                byte[] bytes = in.readAllBytes();
                return this.defineClass(name, bytes, 0, bytes.length);
            } catch (IOException e) {
                throw new ClassNotFoundException(name, e);
            }
        }
    }

    /** What an app with only rigflow-runtime.jar calls. Loaded by {@link RuntimeSdkLoader}, so it must not use the tests. */
    public static final class RuntimeSdkCalls {
        public static List<String> problems() {
            List<String> problems = new ArrayList<>();
            Map<String, Integer> bones = Map.of("HUMANOID_GAME_2D", 18, "VTUBER_BUST_25D", 13, "VTUBER_FULL_BODY", 18,
                    "CHIBI_SPRITE", 7, "QUADRUPED", 10);
            try {
                for (AutoRigTemplateEngine.Template template : AutoRigTemplateEngine.Template.values()) {
                    try {
                        SkeletonModel sk = new SkeletonModel();
                        sk.name = "sdk";
                        AutoRigTemplateEngine.applyTemplate(sk, template, 450.0f, true, true);
                        if (!Integer.valueOf(sk.bones.size).equals(bones.get(template.name()))) {
                            problems.add(template + " has " + sk.bones.size + " bones, not " + bones.get(template.name()));
                        }
                    } catch (Throwable e) {
                        problems.add(template + ": " + e);
                    }
                }
            } catch (Throwable e) {
                problems.add("templates: " + e);
            }
            try {
                WarpDeformer warp = new WarpDeformer("sdk_warp", "warp", "sdk", 2, 2, 0, 0, 100, 100);
                warp.anchorBone = "gone";
                WarpDeformerManager.addOrUpdate(warp);
                float[] motion = WarpDeformerManager.anchorMotion(warp, name -> null);
                if (motion != null) problems.add("motion of a missing anchor bone: " + Arrays.toString(motion));
            } catch (Throwable e) {
                problems.add("missing anchor bone: " + e);
            }
            try {
                Path bundle = Files.createTempDirectory("rigflow-sdk-bundle");
                try {
                    write(bundle.resolve("project.json"), "{\"fps\":30,\"skeletons\":[\"sdk\"]}");
                    write(bundle.resolve("skeletons/sdk/skeleton.json"), "{\"name\":\"sdk\",\"bones\":[{\"name\":\"root\"},"
                            + "{\"name\":\"head\",\"parent\":\"root\",\"x\":3,\"y\":40}],\"slots\":[]}");
                    write(bundle.resolve("sidecars/warps.json"), "[" + oldWarp("from_bundle") + "]");
                    checkAnchor(problems, "bundle", RigFlowRuntimeFacade.loadFromBundle(bundle).skeleton(), "from_bundle");
                } finally {
                    try (Stream<Path> files = Files.walk(bundle)) {
                        for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
                    }
                }
            } catch (Throwable e) {
                problems.add("old anchor in a bundle: " + e);
            }
            try {
                RigFlowRuntimeFacade facade = RigFlowRuntimeFacade.loadFromSidecarJson("{\"warps\":[" + oldWarp("before_skeleton") + "]}");
                SkeletonModel sk = new SkeletonModel();
                sk.name = "sdk";
                BoneModel head = new BoneModel();
                head.skeleton = sk;
                head.name = "head";
                head.setupX = 3;
                head.setupY = 40;
                sk.bones.add(head);
                facade.setSkeleton(sk);
                checkAnchor(problems, "sidecar before the skeleton", sk, "before_skeleton");
            } catch (Throwable e) {
                problems.add("old anchor before the skeleton: " + e);
            }
            return problems;
        }

        /** A warp deformer as files of an earlier version have it. */
        private static String oldWarp(String id) {
            String json = new WarpDeformer(id, "warp", "sdk", 2, 2, 0, 0, 100, 100).toJson();
            return json.substring(0, json.length() - 1) + ",\"anchorBoneName\":\"head\"}";
        }

        private static void checkAnchor(List<String> problems, String what, SkeletonModel sk, String id) {
            WarpDeformer warp = WarpDeformerManager.get(id);
            if (sk == null || sk.findBone("head") == null) problems.add(what + ": no head bone");
            if (warp == null) {
                problems.add(what + ": no warp");
                return;
            }
            float[] rest = { 1, 0, 0, 1, 3, 40 };
            boolean inPlace = "head".equals(warp.anchorBone);
            for (int i = 0; inPlace && i < rest.length; i++) inPlace = Math.abs(rest[i] - warp.anchorRest[i]) <= 1.0E-4f;
            if (!inPlace) problems.add(what + ": anchor " + warp.anchorBone + " at " + Arrays.toString(warp.anchorRest));
        }

        private static void write(Path file, String text) throws IOException {
            Files.createDirectories(file.getParent());
            Files.writeString(file, text, StandardCharsets.UTF_8);
        }
    }

    private static void assertUniqueLeafKeys(String section, JsonValue node, Set<String> seen) {
        for (JsonValue child = node.child; child != null; child = child.next) {
            if (child.isObject()) {
                assertUniqueLeafKeys(section, child, seen);
            } else {
                assertTrue("duplicate key in " + section + ": " + child.name, seen.add(child.name));
            }
        }
    }
}
