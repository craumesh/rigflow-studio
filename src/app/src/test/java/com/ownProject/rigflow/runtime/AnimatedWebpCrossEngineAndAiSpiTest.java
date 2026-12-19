package com.ownProject.rigflow.runtime;

import com.ownProject.rigflow.editor.lipsync.MouthCue;
import com.ownProject.rigflow.editor.live.AiInferenceProvider;
import com.ownProject.rigflow.editor.live.AiInferenceRegistry;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.pipeline.ModernMediaExportBridge;
import com.ownProject.rigflow.editor.plugin.PluginContext;
import com.ownProject.rigflow.editor.plugin.PluginManager;
import com.ownProject.rigflow.editor.plugin.RigFlowPlugin;
import com.ownProject.rigflow.editor.project.Project;
import com.ownProject.rigflow.editor.puppet.PuppetRigManager;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static com.ownProject.rigflow.test.Assert.*;

public class AnimatedWebpCrossEngineAndAiSpiTest {

    @Test
    public void animatedWebpEncodesAndDecodesMultiFrameVp8xAnimAnmfVp8lContainer() {
        int[] red = { 0xFFFF0000, 0xFFFF0000, 0xFFFF0000, 0xFFFF0000 };
        int[] grn = { 0xFF00FF00, 0xFF00FF00, 0xFF00FF00, 0xFF00FF00 };
        int[] blu = { 0xFF0000FF, 0xFF0000FF, 0x00000000, 0xFFFFFFFF };
        byte[] bytes = ModernMediaExportBridge.encodeAnimatedWebp(2, 2, List.of(
                new ModernMediaExportBridge.AnimationFrame(red, 80),
                new ModernMediaExportBridge.AnimationFrame(grn, 120),
                new ModernMediaExportBridge.AnimationFrame(blu, 100)), 3, 0x00000000);

        ModernMediaExportBridge.AnimatedWebpHeader hdr = ModernMediaExportBridge.decodeAnimatedWebpHeader(bytes);
        assertEquals("width", 2, hdr.width());
        assertEquals("height", 2, hdr.height());
        assertTrue("hasAlpha", hdr.hasAlpha());
        assertEquals("loopCount", 3, hdr.loopCount());
        assertEquals("frameCount", 3, hdr.frameCount());
        assertEquals("totalDurationMs", 300, hdr.totalDurationMs());
    }

    @Test
    public void crossEngineExporterGeneratesValidUnityCSharpPackage() throws Exception {
        TestFixtures.headless(() -> {
            Path dir = Files.createTempDirectory("rigflow-wb3-unity");
            try {
                Project proj = makeSampleProject();
                var sum = CrossEngineRuntimeExporter.exportUnity(proj, dir);
                assertEquals("unity file count", 4, sum.fileCount());
                String player = Files.readString(dir.resolve("RigFlowRuntimePlayer.cs"), StandardCharsets.UTF_8);
                assertTrue("MonoBehaviour present", player.contains("MonoBehaviour"));
                assertTrue("LateUpdate present", player.contains("void LateUpdate()"));
                assertTrue("sidecar.json exists", Files.isRegularFile(dir.resolve("sidecar.json")));
                assertTrue("data cs exists", Files.isRegularFile(dir.resolve("RigFlowSidecarData.cs")));
            } finally {
                TestFixtures.deleteRecursively(dir.toFile());
            }
            return null;
        });
    }

    @Test
    public void crossEngineExporterGeneratesValidGodot4GdScriptPackage() throws Exception {
        TestFixtures.headless(() -> {
            Path dir = Files.createTempDirectory("rigflow-wb3-godot");
            try {
                Project proj = makeSampleProject();
                var sum = CrossEngineRuntimeExporter.exportGodot(proj, dir);
                assertEquals("godot file count", 3, sum.fileCount());
                String gd = Files.readString(dir.resolve("rigflow_runtime_player.gd"), StandardCharsets.UTF_8);
                assertTrue("GDScript class_name", gd.contains("class_name RigFlowRuntimePlayer"));
                assertTrue("Skeleton2D reference", gd.contains("Skeleton2D"));
                assertTrue("sidecar.json exists", Files.isRegularFile(dir.resolve("sidecar.json")));
            } finally {
                TestFixtures.deleteRecursively(dir.toFile());
            }
            return null;
        });
    }

    @Test
    public void crossEngineExporterGeneratesValidWebTypeScriptAndInteractiveHtml() throws Exception {
        TestFixtures.headless(() -> {
            Path dir = Files.createTempDirectory("rigflow-wb3-web");
            try {
                Project proj = makeSampleProject();
                var sum = CrossEngineRuntimeExporter.exportWeb(proj, dir);
                assertEquals("web file count", 3, sum.fileCount());
                String ts = Files.readString(dir.resolve("rigflow-web-player.ts"), StandardCharsets.UTF_8);
                String html = Files.readString(dir.resolve("index.html"), StandardCharsets.UTF_8);
                assertTrue("TypeScript class", ts.contains("export class RigFlowWebPlayer"));
                assertTrue("HTML canvas", html.contains("<canvas id=\"stage\""));
                assertTrue("HTML slider ParamAngleX", html.contains("ParamAngleX"));
                assertTrue("HTML embeds bones", html.contains("\"head\""));
            } finally {
                TestFixtures.deleteRecursively(dir.toFile());
            }
            return null;
        });
    }

    @Test
    public void aiInferenceRegistryPrioritizesPluginProvidersAndCleansUpOnPluginUnload() {
        String pluginId = "test.sample.ai";
        String aiId = "test.sample.onnx_mock";
        PuppetRigManager.clear();
        try {
            PuppetRigManager.initializeStandardVtuberRig();
            assertEquals("builtin audio provider present", "builtin.heuristic_lipsync",
                    AiInferenceRegistry.bestAudioProvider().id());

            PluginManager.registerBuiltIn(new RigFlowPlugin() {
                @Override public String id() { return pluginId; }
                @Override public String displayName() { return "Mock ONNX AI"; }
                @Override public String version() { return "1.0.0"; }

                @Override
                public void onLoad(PluginContext context) {
                    context.registerAiProvider(new AiInferenceProvider() {
                        @Override public String id() { return aiId; }
                        @Override public String displayName() { return "Mock High-Priority AI"; }
                        @Override public int priority() { return 100; }
                        @Override public boolean supportsFaceTracking() { return true; }
                        @Override public boolean supportsAudioPhonemes() { return true; }
                        @Override public Map<String, Float> inferFaceParameters(byte[] rgb24, int w, int h) {
                            return Map.of("ParamAngleX", 18.5f);
                        }
                        @Override public List<MouthCue> inferPhonemes(short[] pcm16, int sampleRate) {
                            return List.of(new MouthCue(0.0f, 0.5f, "D"));
                        }
                    });
                }
            });

            assertEquals("high-priority face provider wins", aiId, AiInferenceRegistry.bestFaceProvider().id());
            assertEquals("high-priority audio provider wins", aiId, AiInferenceRegistry.bestAudioProvider().id());
            int applied = AiInferenceRegistry.inferAndApplyFace(new byte[12], 2, 2);
            assertEquals("applied face param count", 1, applied);
            assertTrue("ParamAngleX updated", Math.abs(PuppetRigManager.getParameterValue("ParamAngleX") - 18.5f) < 1e-3f);
            assertEquals("plugin phoneme cue used", "D", AiInferenceRegistry.inferPhonemes(new short[160], 16000).get(0).viseme());

            assertTrue("unload removes AI provider", PluginManager.unloadPlugin(pluginId));
            assertNull("no face provider after unload", AiInferenceRegistry.bestFaceProvider());
            assertEquals("falls back to builtin audio provider", "builtin.heuristic_lipsync",
                    AiInferenceRegistry.bestAudioProvider().id());
        } finally {
            PluginManager.unloadPlugin(pluginId);
            AiInferenceRegistry.unregister(aiId);
            PuppetRigManager.clear();
        }
    }

    private static Project makeSampleProject() {
        Project proj = new Project();
        SkeletonModel sk = new SkeletonModel();
        sk.project = proj;
        sk.name = "VtuberHero";
        BoneModel root = new BoneModel();
        root.skeleton = sk; root.name = "root"; root.length = 20f;
        BoneModel head = new BoneModel();
        head.skeleton = sk; head.name = "head"; head.parent = root; head.setupY = 80f; head.length = 35f;
        sk.bones.add(root, head);
        proj.skeletons.add(sk);
        return proj;
    }
}
