package com.ownProject.rigflow.editor.plugin;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.agent.AgentSession;
import com.ownProject.rigflow.editor.agent.AgentTool;
import com.ownProject.rigflow.editor.agent.AgentToolRegistry;
import com.ownProject.rigflow.editor.agent.AgentToolResult;
import com.ownProject.rigflow.editor.autorig.DrivenKeyEngine;
import com.ownProject.rigflow.editor.hotkey.HotkeyCategory;
import com.ownProject.rigflow.editor.live.AnimationStateMachine;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.nla.NlaClip;
import com.ownProject.rigflow.editor.nla.NlaTrack;
import com.ownProject.rigflow.editor.physics.SpringPhysicsConfig;
import com.ownProject.rigflow.editor.physics.SpringPhysicsManager;
import com.ownProject.rigflow.editor.puppet.PuppetRigManager;
import com.ownProject.rigflow.editor.ui.command.CommandRegistry;
import com.ownProject.rigflow.editor.ui.command.StudioCommand;
import com.ownProject.rigflow.editor.ui.pane.ViewRegistry;
import com.ownProject.rigflow.editor.ui.pane.WorkspaceViewDescriptor;
import com.ownProject.rigflow.test.TestFixtures;
import com.ownProject.rigflow.runtime.RigFlowRuntimeFacade;
import com.ownProject.rigflow.test.Test;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static com.ownProject.rigflow.test.Assert.*;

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
