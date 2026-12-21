package org.rigflow.editor.agent;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import org.rigflow.editor.autorig.AutoRigTemplateEngine;
import org.rigflow.editor.autorig.AutoWeightEngine;
import org.rigflow.editor.autorig.SmartMeshRemesher;
import org.rigflow.editor.compositing.ExtendedBlendMode;
import org.rigflow.editor.compositing.SlotCompositingManager;
import org.rigflow.editor.compositing.SlotCompositingProfile;
import org.rigflow.editor.deform.SoaDeformBatch;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.importer.layered.LayerNode;
import org.rigflow.editor.importer.layered.PsdBinaryReader;
import org.rigflow.editor.live.StagePostProcessConfig;
import org.rigflow.editor.model.BoneModel;
import org.rigflow.editor.model.MeshAttachmentModel;
import org.rigflow.editor.model.RegionAttachmentModel;
import org.rigflow.editor.model.SkeletonModel;
import org.rigflow.editor.model.SlotModel;
import org.rigflow.editor.nla.MotionStudioPanel;
import org.rigflow.editor.physics.SpringPhysicsConfig;
import org.rigflow.editor.physics.SpringPhysicsManager;
import org.rigflow.editor.pipeline.ModernMediaExportBridge;
import org.rigflow.editor.pose.PoseLibraryManager;
import org.rigflow.editor.project.io.ProjectSidecarStore;
import org.rigflow.editor.puppet.PuppetRigManager;
import org.rigflow.editor.runtime.animation.RotateTimeline;
import org.rigflow.test.Test;
import org.rigflow.test.TestFixtures;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import javax.imageio.ImageIO;

import static org.rigflow.test.Assert.*;

public class AutonomousE2ePipelineAndPerfTest {

    @Test
    public void full24LayerCharacterPsdAutonomousMcpPipeline() throws Exception {
        TestFixtures.headless(() -> {
            Path ws = Files.createTempDirectory("rigflow-e2e");
            PoseLibraryManager.clear();
            MotionStudioPanel.clearAll();
            WarpDeformerManager.clear();
            PuppetRigManager.clear();
            try {
                // Build a realistic 24-layer colored RGBA Korean+English character PSD
                String[] names = {
                        "머리", "눈_L", "눈_R", "눈썹_L", "눈썹_R", "입",
                        "앞머리", "옆머리_L", "옆머리_R", "뒷머리", "리본", "목",
                        "몸통", "상의", "왼팔", "오른팔", "왼손", "오른손",
                        "하의", "왼다리", "오른다리", "그림자", "하이라이트", "망토"
                };
                int[] colors = {
                        0xFFFFDCC8, 0xFF3366FF, 0xFF3366FF, 0xFF443322, 0xFF443322, 0xFFDD5577,
                        0xFF222244, 0xFF2A2A55, 0xFF2A2A55, 0xFF1A1A3A, 0xFFEE4488, 0xFFF2C8B0,
                        0xFFEEEEF8, 0xFF4488CC, 0xFFFFDCC8, 0xFFFFDCC8, 0xFFF5D0B8, 0xFFF5D0B8,
                        0xFF334466, 0xFF334466, 0xFF334466, 0x88332244, 0xAAFFFFFF, 0xFF8833AA
                };
                List<LayerNode> layers = new ArrayList<>(24);
                for (int i = 0; i < names.length; i++) {
                    int w = 24, h = 24;
                    byte[] rgba = new byte[w * h * 4];
                    int c = colors[i];
                    byte a = (byte) ((c >>> 24) & 0xFF);
                    byte r = (byte) ((c >>> 16) & 0xFF);
                    byte g = (byte) ((c >>> 8) & 0xFF);
                    byte b = (byte) (c & 0xFF);
                    for (int p = 0; p < w * h; p++) {
                        rgba[p * 4] = r;
                        rgba[p * 4 + 1] = g;
                        rgba[p * 4 + 2] = b;
                        rgba[p * 4 + 3] = a;
                    }
                    int left = 80 + (i % 6) * 26;
                    int top = 60 + (i / 6) * 32;
                    boolean clipping = "그림자".equals(names[i]) || "하이라이트".equals(names[i]);
                    layers.add(new LayerNode(names[i], "", left, top, w, h, 255, true, "norm", clipping, false, rgba));
                }
                Path psdPath = ws.resolve("character_24.psd");
                Files.write(psdPath, PsdBinaryReader.writeMinimalPsd(320, 320, layers, false));

                // Build a 16-bit PCM WAV speech pulse
                int sr = 16000;
                short[] pcm = new short[sr];
                for (int i = sr / 5; i < (sr * 3) / 4; i++) {
                    pcm[i] = (short) (Math.sin(2.0 * Math.PI * 240.0 * i / sr) * 16000);
                }
                Files.write(ws.resolve("speech.wav"), buildPcm16Wav(sr, pcm));

                AgentSession session = new AgentSession(ws);
                McpJsonRpcServer mcp = new McpJsonRpcServer(session);

                String initResp = mcp.handleMessage("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{\"protocolVersion\":\"2024-11-05\"}}");
                assertTrue("MCP init ok", initResp.contains("rigflow"));

                String listResp = mcp.handleMessage("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\",\"params\":{}}");
                JsonValue listJson = new JsonReader().parse(listResp);
                assertEquals("MCP lists all 42 tools", 42, listJson.get("result").get("tools").size);

                callToolOk(mcp, 3, "project.create", "{\"name\":\"Rehearsal24\",\"fps\":60}");
                callToolOk(mcp, 4, "import.psd_or_kra", "{\"path\":\"character_24.psd\",\"imagesDir\":\"layers\"}");
                callToolOk(mcp, 5, "rig.apply_template", "{\"template\":\"VTUBER_BUST_25D\",\"bindSlots\":true,\"attachPhysics\":true}");
                callToolOk(mcp, 6, "deform.create_warp", "{\"id\":\"head_warp\",\"slot\":\"머리\",\"cols\":3,\"rows\":3}");
                callToolOk(mcp, 7, "physics.add_spring_chain", "{\"id\":\"hair_phys\",\"bones\":[\"앞머리\",\"뒷머리\"],\"preset\":\"HAIR_SILKY\"}");
                callToolOk(mcp, 8, "puppet.bind_keyforms", "{\"param\":\"ParamAngleX\",\"targetBone\":\"head\"}");
                callToolOk(mcp, 9, "animation.upsert", "{\"name\":\"idle\"}");
                callToolOk(mcp, 10, "animation.set_keyframes", "{\"animation\":\"idle\",\"bone\":\"head\",\"times\":[0,0.5,1],\"values\":[0,5,10]}");
                callToolOk(mcp, 11, "animation.simplify_curves", "{\"animation\":\"idle\",\"epsilon\":0.1}");
                callToolOk(mcp, 12, "lipsync.import_or_analyze", "{\"wavPath\":\"speech.wav\",\"playheadSec\":0.4}");
                callToolOk(mcp, 13, "pose.save_or_apply", "{\"action\":\"save\",\"name\":\"rest\"}");
                callToolOk(mcp, 14, "pose.save_or_apply", "{\"action\":\"mirror_apply\",\"name\":\"rest\",\"blend\":0.5}");
                callToolOk(mcp, 15, "rig.validate_and_autofix", "{\"autoFix\":true}");
                callToolOk(mcp, 16, "render.preview_snapshot", "{\"outputPath\":\"preview.png\",\"imagesDir\":\"layers\",\"showWarpGrid\":true,\"width\":256,\"height\":256}");
                callToolOk(mcp, 17, "export.asset", "{\"format\":\"glb\",\"outputPath\":\"hero.glb\"}");
                callToolOk(mcp, 18, "export.asset", "{\"format\":\"inochi2d_inp\",\"outputPath\":\"hero.inp\"}");
                callToolOk(mcp, 19, "export.asset", "{\"format\":\"webp_anim\",\"outputPath\":\"hero.webp\",\"width\":64,\"height\":64,\"frameCount\":4,\"durationMs\":80}");
                callToolOk(mcp, 20, "runtime.export_player", "{\"target\":\"all\",\"outputDir\":\"runtimes\"}");
                String pluginsResp = callToolOk(mcp, 21, "plugin.list", "{}");
                assertTrue("plugin.list includes builtin lipsync provider", pluginsResp.contains("builtin.heuristic_lipsync"));

                // Verify preview.png is non-blank with multi-color variance
                BufferedImage preview = ImageIO.read(ws.resolve("preview.png").toFile());
                assertNotNull("preview.png readable", preview);
                Set<Integer> distinctColors = new HashSet<>();
                for (int y = 0; y < preview.getHeight(); y += 4) {
                    for (int x = 0; x < preview.getWidth(); x += 4) {
                        distinctColors.add(preview.getRGB(x, y));
                    }
                }
                assertTrue("preview has rich color variance (" + distinctColors.size() + ")", distinctColors.size() >= 6);

                // Verify GLB magic "glTF"
                byte[] glb = Files.readAllBytes(ws.resolve("hero.glb"));
                assertEquals("GLB magic", "glTF", new String(glb, 0, 4, StandardCharsets.US_ASCII));

                // Verify Inochi2D INP magic "TRNSRTS\0"
                byte[] inp = Files.readAllBytes(ws.resolve("hero.inp"));
                assertEquals("INP magic", "TRNSRTS\0", new String(inp, 0, 8, StandardCharsets.US_ASCII));

                // Verify animated WebP decodes >= 4 frames
                byte[] webp = Files.readAllBytes(ws.resolve("hero.webp"));
                var hdr = ModernMediaExportBridge.decodeAnimatedWebpHeader(webp);
                assertEquals("animated webp frames", 4, hdr.frameCount());

                // Verify Unity / Godot / Web starter packages
                assertTrue("Unity cs exported", Files.isRegularFile(ws.resolve("runtimes/unity/RigFlowRuntimePlayer.cs")));
                assertTrue("Godot gd exported", Files.isRegularFile(ws.resolve("runtimes/godot/rigflow_runtime_player.gd")));
                assertTrue("Web ts exported", Files.isRegularFile(ws.resolve("runtimes/web/rigflow-web-player.ts")));
                assertTrue("Web html exported", Files.isRegularFile(ws.resolve("runtimes/web/index.html")));
            } finally {
                PoseLibraryManager.clear();
                MotionStudioPanel.clearAll();
                WarpDeformerManager.clear();
                PuppetRigManager.clear();
                ProjectSidecarStore.activateProject(null);
                ProjectSidecarStore.clearAllManagers();
                TestFixtures.deleteRecursively(ws.toFile());
            }
            return null;
        });
    }

    @Test
    public void soaDeformBatchTenThousandVertexPerformanceAndParity() {
        int n = 10_000;
        int bones = 8;
        Random rng = new Random(1234L);
        float[] rx = new float[n], ry = new float[n], ox = new float[n], oy = new float[n];
        int[] b0 = new int[n], b1 = new int[n], b2 = new int[n], b3 = new int[n];
        float[] w0 = new float[n], w1 = new float[n], w2 = new float[n], w3 = new float[n];
        float[] a = new float[bones], b = new float[bones], c = new float[bones], d = new float[bones];
        float[] wx = new float[bones], wy = new float[bones];
        for (int k = 0; k < bones; k++) {
            float rad = k * 0.2f;
            a[k] = (float) Math.cos(rad); b[k] = (float) -Math.sin(rad);
            c[k] = (float) Math.sin(rad); d[k] = (float) Math.cos(rad);
            wx[k] = k * 5f; wy[k] = k * 2f;
        }
        for (int i = 0; i < n; i++) {
            rx[i] = (rng.nextFloat() - 0.5f) * 200f;
            ry[i] = (rng.nextFloat() - 0.5f) * 200f;
            b0[i] = i % bones; b1[i] = (i + 1) % bones; b2[i] = (i + 2) % bones; b3[i] = (i + 3) % bones;
            w0[i] = 0.4f; w1[i] = 0.3f; w2[i] = 0.2f; w3[i] = 0.1f;
        }

        WarpDeformer warp = WarpDeformer.createUniform("bench", "B", "S", 4, 4, -100f, -100f, 200f, 200f, List.of());
        warp.setControlPoint(1, 1, warp.getControlPointX(1, 1) + 15f, warp.getControlPointY(1, 1) - 10f);
        float[] wox = new float[n], woy = new float[n];

        long t0 = System.nanoTime();
        SoaDeformBatch.evaluateLbs4(n, rx, ry, b0, b1, b2, b3, w0, w1, w2, w3, a, b, c, d, wx, wy, ox, oy);
        SoaDeformBatch.evaluateWarpBatch(warp, ox, oy, wox, woy, n);
        long ms = (System.nanoTime() - t0) / 1_000_000L;
        System.out.println("SoA 10K LBS4+Bicubic elapsed: " + ms + " ms");
        assertTrue("10K SoA LBS+Warp within generous budget (<2000ms, got " + ms + "ms)", ms < 2000L);

        // Spot-check parity on first 64 vertices
        float[] scalarInterleaved = new float[64 * 2];
        for (int i = 0; i < 64; i++) {
            float sx = 0f, sy = 0f;
            int[] idx = { b0[i], b1[i], b2[i], b3[i] };
            float[] wt = { w0[i], w1[i], w2[i], w3[i] };
            for (int k = 0; k < 4; k++) {
                int bi = idx[k];
                sx += (a[bi] * rx[i] + b[bi] * ry[i] + wx[bi]) * wt[k];
                sy += (c[bi] * rx[i] + d[bi] * ry[i] + wy[bi]) * wt[k];
            }
            scalarInterleaved[i * 2] = sx;
            scalarInterleaved[i * 2 + 1] = sy;
        }
        warp.deformVertices(scalarInterleaved, 0, 64, 2);
        for (int i = 0; i < 64; i++) {
            assertTrue("10K parity X[" + i + "]", Math.abs(wox[i] - scalarInterleaved[i * 2]) < 1.0E-4f);
            assertTrue("10K parity Y[" + i + "]", Math.abs(woy[i] - scalarInterleaved[i * 2 + 1]) < 1.0E-4f);
        }
    }

    @Test
    public void buildScriptSupportsHeadlessUnixAndRuntimeSdkIncludesCrossEngineExporter() throws Exception {
        String sh = Files.readString(Path.of("build.sh"), StandardCharsets.UTF_8);
        assertTrue("RigFlow-headless.sh generated", sh.contains("RigFlow-headless.sh"));
        assertTrue("linux native check", sh.contains("libs/lwjgl-linux"));
        assertTrue("macos native check", sh.contains("libs/lwjgl-macos"));
        assertTrue("runtime_sdk packages org/rigflow/runtime", sh.contains("org/rigflow/runtime"));
        assertTrue("CrossEngineRuntimeExporter inside runtime package",
                Files.isRegularFile(Path.of("src/app/src/main/java/org/rigflow/runtime/CrossEngineRuntimeExporter.java")));
    }

    @Test
    public void llmGuideCoversAll42ToolsAndExportCapabilities() throws Exception {
        String doc = Files.readString(Path.of("docs/LLM-AUTOMATION-GUIDE.md"), StandardCharsets.UTF_8);
        var tools = AgentToolRegistry.all();
        assertEquals("42 registered tools", 42, tools.size());
        for (AgentTool t : tools) {
            assertTrue("guide missing tool: " + t.name(), doc.contains(t.name()));
        }
        for (String tok : List.of("webp_anim", "wavPath", "unity", "godot", "web", "RigFlow-headless.sh")) {
            assertTrue("guide missing export/runtime token: " + tok, doc.contains(tok));
        }
    }

    @Test
    public void studioSourcesMaintainDistModulesAndHygiene() throws Exception {
        List<Path> files = List.of(
                Path.of("src/app/src/main/java/org/rigflow/runtime/CrossEngineRuntimeExporter.java"),
                Path.of("src/app/src/main/java/org/rigflow/editor/live/AiInferenceProvider.java"),
                Path.of("src/app/src/main/java/org/rigflow/editor/live/AiInferenceRegistry.java"),
                Path.of("src/app/src/main/java/org/rigflow/editor/viewport/StagePostProcessPass.java"),
                Path.of("src/app/src/main/java/org/rigflow/editor/viewport/WarpCanvasOverlay.java"),
                Path.of("src/app/src/main/java/org/rigflow/editor/agent/HeadlessRigPreviewRenderer.java"),
                Path.of("src/app/src/main/java/org/rigflow/editor/agent/AgentToolRegistry.java"),
                Path.of("docs/LLM-AUTOMATION-GUIDE.md"));
        for (Path p : files) {
            String src = Files.readString(p, StandardCharsets.UTF_8);
            String lower = src.toLowerCase();
            assertFalse("forbidden brand token in " + p, lower.contains("eso" + "teric") || lower.contains("sp" + "ine"));
            if (p.toString().endsWith(".java")) {
                for (String bad : List.of("javax.xml.", "java.net.http.", "com.sun.net.httpserver.", "jdk.httpserver.", "java.sql.")) {
                    assertFalse("forbidden JDK module API " + bad + " in " + p, src.contains(bad));
                }
            }
        }
    }

    @Test
    public void forwardKinematicsSlotRebindSmartMeshPuppetAndToolErgonomics() throws Exception {
        TestFixtures.headless(() -> {
            Path ws = Files.createTempDirectory("rigflow-proto-regress");
            PoseLibraryManager.clear();
            MotionStudioPanel.clearAll();
            WarpDeformerManager.clear();
            PuppetRigManager.clear();
            SpringPhysicsManager.clear();
            try {
                // Create 2 colored layers in a 512x512 PSD ("head" and "front_hair")
                byte[] headRgba = new byte[120 * 120 * 4];
                for (int i = 0; i < 120 * 120; i++) {
                    headRgba[i * 4] = (byte) 255;
                    headRgba[i * 4 + 1] = (byte) 220;
                    headRgba[i * 4 + 2] = (byte) 196;
                    headRgba[i * 4 + 3] = (byte) 255;
                }
                byte[] hairRgba = new byte[100 * 60 * 4];
                for (int i = 0; i < 100 * 60; i++) {
                    hairRgba[i * 4] = 40;
                    hairRgba[i * 4 + 1] = 80;
                    hairRgba[i * 4 + 2] = (byte) 180;
                    hairRgba[i * 4 + 3] = (byte) 255;
                }
                List<LayerNode> layers = List.of(
                        new LayerNode("head", "", 196, 80, 120, 120, 1.0f, true, "norm", false, false, headRgba),
                        new LayerNode("front_hair", "", 206, 60, 100, 60, 1.0f, true, "norm", false, false, hairRgba));
                Files.write(ws.resolve("char.psd"), PsdBinaryReader.writeMinimalPsd(512, 512, layers, false));

                AgentSession session = new AgentSession(ws);
                McpJsonRpcServer mcp = new McpJsonRpcServer(session);

                callToolOk(mcp, 1, "project.create", "{\"name\":\"ProtoCheck\",\"fps\":60}");
                callToolOk(mcp, 2, "import.psd_or_kra", "{\"path\":\"char.psd\",\"imagesDir\":\"layers\"}");

                SkeletonModel sk = session.ensureActiveSkeleton(null);
                SlotModel headSlot = sk.findSlot("head");
                RegionAttachmentModel headRegBefore = (RegionAttachmentModel) headSlot.activeAttachment;
                float origWorldX = headRegBefore.x;
                float origWorldY = headRegBefore.y;

                callToolOk(mcp, 3, "rig.apply_template", "{\"template\":\"VTUBER_BUST_25D\",\"height\":450,\"bindSlots\":true,\"attachPhysics\":true}");

                // 1) Verify 2D FK bone hierarchy stands upright (neck/head along +Y, not +X)
                BoneModel neck = sk.findBone("neck");
                BoneModel headBone = sk.findBone("head");
                BoneModel eyeL = sk.findBone("eye_L");
                BoneModel eyeR = sk.findBone("eye_R");
                var neckTf = AutoRigTemplateEngine.computeWorldTransform(neck, false);
                var headTf = AutoRigTemplateEngine.computeWorldTransform(headBone, false);
                var eyeLTf = AutoRigTemplateEngine.computeWorldTransform(eyeL, false);
                var eyeRTf = AutoRigTemplateEngine.computeWorldTransform(eyeR, false);
                assertTrue("neck worldX near 0 (" + neckTf.worldX() + ")", Math.abs(neckTf.worldX()) < 0.01f);
                assertTrue("neck worldY upright (" + neckTf.worldY() + ")", Math.abs(neckTf.worldY() - 247.5f) < 0.1f);
                assertTrue("head worldX near 0 (" + headTf.worldX() + ")", Math.abs(headTf.worldX()) < 0.01f);
                assertTrue("head worldY upright (" + headTf.worldY() + ")", Math.abs(headTf.worldY() - 283.5f) < 0.1f);
                assertTrue("eyes symmetric across X", Math.abs(eyeLTf.worldX() + eyeRTf.worldX()) < 0.01f && eyeLTf.worldX() < 0);

                // 2) Verify slot rebinding preserved world position & upright rotation, and front_hair matched hair_front
                assertEquals("head slot bound to head bone", "head", headSlot.bone.name);
                assertEquals("front_hair slot bound to hair_front bone", "hair_front", sk.findSlot("front_hair").bone.name);
                float reboundWX = headTf.localToWorldX(headRegBefore.x, headRegBefore.y);
                float reboundWY = headTf.localToWorldY(headRegBefore.x, headRegBefore.y);
                assertTrue("head slot worldX preserved", Math.abs(reboundWX - origWorldX) < 0.1f);
                assertTrue("head slot worldY preserved", Math.abs(reboundWY - origWorldY) < 0.1f);
                assertTrue("head slot world rotation preserved (0 deg)",
                        Math.abs(((headTf.worldRotation() + headRegBefore.rotation) % 360.0f)) < 0.1f);

                // 3) Verify mesh.generate_smart_mesh resolves PNG, keeps head bone binding, and stays aligned in world space
                callToolOk(mcp, 4, "mesh.generate_smart_mesh", "{\"slot\":\"head\",\"interiorStep\":20}");
                assertEquals("smart mesh keeps head bone", "head", headSlot.bone.name);
                assertTrue("head is now MeshAttachmentModel", headSlot.activeAttachment instanceof MeshAttachmentModel);
                MeshAttachmentModel headMesh = (MeshAttachmentModel) headSlot.activeAttachment;
                assertEquals("smart mesh preserved imagePath", "head", headMesh.imagePath);
                assertTrue("smart mesh generated from 120x120 PNG (vertices=" + (headMesh.vertices.size / 2) + ")",
                        headMesh.vertices.size / 2 >= 10);
                float minWX = Float.POSITIVE_INFINITY, maxWX = Float.NEGATIVE_INFINITY;
                float minWY = Float.POSITIVE_INFINITY, maxWY = Float.NEGATIVE_INFINITY;
                int vc = headMesh.vertices.size / 2;
                for (int i = 0; i < vc; i++) {
                    float wx = headTf.localToWorldX(headMesh.vertices.get(i * 2), headMesh.vertices.get(i * 2 + 1));
                    float wy = headTf.localToWorldY(headMesh.vertices.get(i * 2), headMesh.vertices.get(i * 2 + 1));
                    minWX = Math.min(minWX, wx);
                    maxWX = Math.max(maxWX, wx);
                    minWY = Math.min(minWY, wy);
                    maxWY = Math.max(maxWY, wy);
                }
                float centerWX = (minWX + maxWX) * 0.5f;
                float centerWY = (minWY + maxWY) * 0.5f;
                assertTrue("smart mesh bbox center worldX aligned (" + centerWX + " vs " + origWorldX + ")",
                        Math.abs(centerWX - origWorldX) < 1.0f);
                assertTrue("smart mesh bbox center worldY aligned (" + centerWY + " vs " + origWorldY + ")",
                        Math.abs(centerWY - origWorldY) < 1.0f);

                // 4) Verify puppet.bind_keyforms creates unique IDs, composes multiple bindings on same bone, and plural params work
                callToolOk(mcp, 5, "puppet.bind_keyforms", "{\"param\":\"ParamAngleX\",\"targetBone\":\"head\",\"minDx\":-12,\"maxDx\":12,\"minRot\":-10,\"maxRot\":10}");
                callToolOk(mcp, 6, "puppet.bind_keyforms", "{\"param\":\"ParamAngleY\",\"targetBone\":\"head\",\"minDy\":-8,\"maxDy\":8,\"minRot\":-4,\"maxRot\":4}");
                callToolOk(mcp, 7, "puppet.bind_keyforms", "{\"param\":\"ParamMouthOpenY\",\"targetBone\":\"mouth\",\"maxDy\":-6}");
                assertEquals("all 3 distinct puppet bindings preserved", 3, PuppetRigManager.allBindings().size());

                callToolOk(mcp, 8, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamAngleX\":30,\"ParamAngleY\":30,\"ParamMouthOpenY\":1.0},\"apply\":true}");
                assertTrue("ParamAngleX applied", Math.abs(PuppetRigManager.getParameterValue("ParamAngleX") - 30.0f) < 0.01f);
                assertTrue("head animateX composed (+12)", Math.abs((headBone.animateX - headBone.setupX) - 12.0f) < 0.1f);
                assertTrue("head animateY composed (+8)", Math.abs((headBone.animateY - headBone.setupY) - 8.0f) < 0.1f);
                assertTrue("head animateRot composed (+14)", Math.abs((headBone.animateRotation - headBone.setupRotation) - 14.0f) < 0.1f);
                BoneModel mouthBone = sk.findBone("mouth");
                assertTrue("mouth unipolar ParamMouthOpenY applied (-6)", Math.abs((mouthBone.animateY - mouthBone.setupY) + 6.0f) < 0.1f);

                // 5) Verify deform.create_warp, physics.add_spring_chain, nla.configure_sequence, animation.set_keyframes ergonomics
                callToolOk(mcp, 9, "deform.create_warp", "{\"id\":\"head_lattice\",\"slot\":\"head\",\"cols\":4,\"rows\":4}");
                WarpDeformer warp = WarpDeformerManager.get("head_lattice");
                assertNotNull("warp created", warp);
                assertTrue("warp records target slot", warp.targetSlotNames.contains("head"));
                assertTrue("warp auto-positioned near head worldY (" + warp.restY + ")", warp.restY > 250.0f);

                callToolOk(mcp, 10, "physics.add_spring_chain", "{\"id\":\"side_hair\",\"bones\":[\"hair_side_L\",\"hair_side_R\"],\"preset\":\"HAIR_SILKY\"}");
                SpringPhysicsConfig physCfg = SpringPhysicsManager.forSkeleton(sk.name).stream()
                        .filter(c -> "side_hair".equals(c.id())).findFirst().orElse(null);
                assertNotNull("spring chain created", physCfg);
                assertEquals("both bones registered in spring chain", List.of("hair_side_L", "hair_side_R"), physCfg.boneNames());

                callToolOk(mcp, 11, "animation.set_keyframes",
                        "{\"animation\":\"nod\",\"bone\":\"head\",\"times\":[0,0.5,1.0,1.5,2.0],\"values\":[0,4,0,-4,0]}");
                RotateTimeline nodRt = (RotateTimeline) sk.animations.first().animation.timelines.first();
                assertEquals("5 keyframes written from times/values", 5, nodRt.frames.length / 2);

                callToolOk(mcp, 12, "nla.configure_sequence", "{\"track\":\"base\",\"clip\":\"nod\",\"start\":0,\"duration\":2}");
                assertEquals("NLA track alias applied", "base", MotionStudioPanel.sequencer().tracks().get(0).id);
                assertEquals("NLA clip alias applied", "nod", MotionStudioPanel.sequencer().tracks().get(0).clips.get(0).animationName());

                // 5b) Verify FABRIK IK + mirror_apply pose keeps vertical spine upright, physics bake writes keys, and state machine persists
                callToolOk(mcp, 14, "ik.create_fabrik", "{\"name\":\"spine_ik\",\"startBone\":\"torso\",\"chainLength\":3,\"targetBone\":\"ik_tgt\"}");
                callToolOk(mcp, 15, "pose.save_or_apply", "{\"action\":\"save\",\"name\":\"rest\"}");
                callToolOk(mcp, 16, "pose.save_or_apply", "{\"action\":\"mirror_apply\",\"name\":\"rest\",\"blend\":0.5}");
                assertTrue("torso stays upright after mirror_apply (" + sk.findBone("torso").setupRotation + ")",
                        Math.abs(sk.findBone("torso").setupRotation - 90.0f) < 0.1f);
                String bakeResp = callToolOk(mcp, 17, "physics.bake_to_animation", "{\"animation\":\"phys_bake\",\"durationSec\":0.5,\"fps\":20}");
                assertFalse("physics bake wrote real keyframes: " + bakeResp, bakeResp.contains("\"bakedKeys\":0"));
                String smResp = callToolOk(mcp, 18, "state_machine.configure",
                        "{\"json\":\"{\\\"states\\\":[{\\\"id\\\":\\\"idle\\\",\\\"animation\\\":\\\"nod\\\"},{\\\"id\\\":\\\"talk\\\",\\\"animation\\\":\\\"nod\\\"}],\\\"transitions\\\":[{\\\"from\\\":\\\"idle\\\",\\\"to\\\":\\\"talk\\\",\\\"param\\\":\\\"talking\\\",\\\"value\\\":true}]}\"}");
                assertTrue("state_machine activeState applied: " + smResp,
                        smResp.contains("activeState") && smResp.contains("idle"));

                // 6) Verify chroma render draws textured smart mesh on pure green with no wireframe clutter
                callToolOk(mcp, 13, "render.preview_snapshot",
                        "{\"outputPath\":\"chroma.png\",\"imagesDir\":\"layers\",\"backgroundMode\":\"CHROMA_GREEN\",\"drawBones\":false,\"drawGrid\":false,\"showWarpGrid\":false,\"width\":512,\"height\":512}");
                BufferedImage chroma = ImageIO.read(ws.resolve("chroma.png").toFile());
                assertNotNull("chroma.png readable", chroma);
                int skinPixels = 0;
                for (int y = 0; y < chroma.getHeight(); y += 2) {
                    for (int x = 0; x < chroma.getWidth(); x += 2) {
                        int rgb = chroma.getRGB(x, y);
                        int r = (rgb >>> 16) & 0xFF, g = (rgb >>> 8) & 0xFF, b = rgb & 0xFF;
                        if (r > 230 && g > 200 && b > 170) skinPixels++;
                    }
                }
                assertTrue("textured smart mesh head visible in chroma render (skinPixels=" + skinPixels + ")", skinPixels > 200);
            } finally {
                PoseLibraryManager.clear();
                MotionStudioPanel.clearAll();
                WarpDeformerManager.clear();
                PuppetRigManager.clear();
                SpringPhysicsManager.clear();
                ProjectSidecarStore.activateProject(null);
                ProjectSidecarStore.clearAllManagers();
                TestFixtures.deleteRecursively(ws.toFile());
            }
            return null;
        });
    }

    @Test
    public void commercialQualityLbsSkinningWarpClippingConcaveMeshAndRealAnimWebp() throws Exception {
        TestFixtures.headless(() -> {
            Path ws = Files.createTempDirectory("rigflow-commercial-qa");
            WarpDeformerManager.clear();
            SlotCompositingManager.clear();
            try {
                // 1) Concave U-shaped PNG: left lobe x=[10..35], right lobe x=[65..90], bottom bridge y=[75..92],
                //    empty transparent canyon x=[42..58], y=[10..68] — must generate ZERO bridging triangles!
                int imgW = 100, imgH = 100;
                BufferedImage uImg = new BufferedImage(imgW, imgH, BufferedImage.TYPE_INT_ARGB);
                for (int y = 10; y <= 92; y++) {
                    for (int x = 10; x <= 90; x++) {
                        boolean inU = (x <= 34) || (x >= 66) || (y >= 76);
                        if (inU) uImg.setRGB(x, y, 0xFF38BDF8);
                    }
                }
                SmartMeshRemesher.MeshGeometry uGeom = SmartMeshRemesher.generateFromImage(uImg, 128, 1.5f, 12);
                assertTrue("concave U-mesh generated triangles", uGeom.triangles().length >= 18);
                int canyonBridges = 0;
                float[] uxy = uGeom.verticesXY();
                short[] utris = uGeom.triangles();
                for (int ti = 0; ti + 2 < utris.length; ti += 3) {
                    int a = utris[ti] * 2, b = utris[ti + 1] * 2, c = utris[ti + 2] * 2;
                    float cx = (uxy[a] + uxy[b] + uxy[c]) / 3.0f + (imgW - 1) * 0.5f;
                    float cy = (imgH - 1) - ((uxy[a + 1] + uxy[b + 1] + uxy[c + 1]) / 3.0f + (imgH - 1) * 0.5f);
                    if (cx > 40.0f && cx < 60.0f && cy > 15.0f && cy < 65.0f) {
                        canyonBridges++;
                    }
                }
                assertEquals("concave U-shape has zero triangles bridging transparent canyon", 0, canyonBridges);

                // 2) Two-bone limb Multi-Bone LBS Skinning + Active WarpDeformer displacement
                AgentSession session = new AgentSession(ws);
                McpJsonRpcServer mcp = new McpJsonRpcServer(session);
                callToolOk(mcp, 1, "project.create", "{\"name\":\"GameHeroQA\",\"fps\":60}");
                callToolOk(mcp, 2, "bone.upsert", "{\"name\":\"upper_arm\",\"parent\":\"root\",\"x\":0,\"y\":100,\"rotation\":0,\"length\":100}");
                callToolOk(mcp, 3, "bone.upsert", "{\"name\":\"lower_arm\",\"parent\":\"upper_arm\",\"x\":100,\"y\":0,\"rotation\":0,\"length\":100}");

                SkeletonModel sk = session.ensureActiveSkeleton(null);
                BoneModel upper = sk.findBone("upper_arm");
                BoneModel lower = sk.findBone("lower_arm");
                SlotModel limbSlot = new SlotModel();
                limbSlot.skeleton = sk;
                limbSlot.name = "limb";
                limbSlot.bone = upper;
                MeshAttachmentModel limbMesh = new MeshAttachmentModel();
                limbMesh.slot = limbSlot;
                limbMesh.name = "limb_mesh";
                // 3 vertices along the limb in upper_arm local space: shoulder (0,0), elbow (100,0), wrist (200,0)
                limbMesh.vertices.addAll(0f, 0f, 100f, 0f, 200f, 0f);
                limbMesh.triangles.addAll((short) 0, (short) 1, (short) 2);
                limbSlot.activeAttachment = limbMesh;
                sk.slots.add(limbSlot);

                // Selective bone weighting via weights.auto_bind
                String wResp = callToolOk(mcp, 4, "weights.auto_bind",
                        "{\"slot\":\"limb\",\"bones\":[\"upper_arm\",\"lower_arm\"],\"falloffPower\":3.0}");
                assertTrue("selective bonesUsed=2: " + wResp, wResp.contains("bonesUsed") && wResp.contains("2"));

                // Rest pose LBS must have zero drift
                float[] restWorld = HeadlessRigPreviewRenderer.computeDeformedMeshWorldVertices(limbSlot, limbMesh, List.of());
                assertTrue("rest wrist X=200 (" + restWorld[4] + ")", Math.abs(restWorld[4] - 200.0f) < 0.05f);
                assertTrue("rest wrist Y=100 (" + restWorld[5] + ")", Math.abs(restWorld[5] - 100.0f) < 0.05f);

                // Bend lower_arm by +90 deg -> shoulder stays at (0,100), wrist swings upward near (100, 200)!
                lower.animateRotation = 90.0f;
                float[] bentWorld = HeadlessRigPreviewRenderer.computeDeformedMeshWorldVertices(limbSlot, limbMesh, List.of());
                assertTrue("shoulder stays anchored near (0,100)", Math.abs(bentWorld[0]) < 2.0f && Math.abs(bentWorld[1] - 100.0f) < 2.0f);
                assertTrue("wrist bends upward via LBS (Y=" + bentWorld[5] + ")", bentWorld[5] > 180.0f);

                // Displace a WarpDeformer targeting "limb" and verify vertices deform further
                WarpDeformer warp = WarpDeformer.createUniform("limb_warp", "LimbWarp", sk.name,
                        3, 3, -20f, 60f, 240f, 180f, List.of("limb"));
                for (int r = 0; r < warp.rows; r++) {
                    for (int c = 0; c < warp.cols; c++) {
                        warp.setControlPoint(r, c, warp.getControlPointX(r, c), warp.getControlPointY(r, c) + 25.0f);
                    }
                }
                WarpDeformerManager.addOrUpdate(warp);
                float[] warpedWorld = HeadlessRigPreviewRenderer.computeDeformedMeshWorldVertices(limbSlot, limbMesh, List.of(warp));
                assertTrue("warp deformer shifts vertex Y by +25 (" + warpedWorld[1] + " vs " + bentWorld[1] + ")",
                        Math.abs((warpedWorld[1] - bentWorld[1]) - 25.0f) < 1.0f);
                WarpDeformerManager.clear();

                // 3) Clipping Mask + MULTIPLY Blend Mode verification in HeadlessRigPreviewRenderer
                SkeletonModel maskSk = new SkeletonModel();
                maskSk.name = "MaskQA";
                BoneModel rootB = new BoneModel();
                rootB.skeleton = maskSk; rootB.name = "root";
                maskSk.bones.add(rootB);

                // Base white 60x60 square at (0, 200)
                BufferedImage whiteImg = new BufferedImage(60, 60, BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < 60; y++) for (int x = 0; x < 60; x++) whiteImg.setRGB(x, y, 0xFFFFFFFF);
                ImageIO.write(whiteImg, "PNG", ws.resolve("base.png").toFile());
                // Oversized red 120x120 multiply layer clipped to "base"
                BufferedImage redImg = new BufferedImage(120, 120, BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < 120; y++) for (int x = 0; x < 120; x++) redImg.setRGB(x, y, 0xFFFF0000);
                ImageIO.write(redImg, "PNG", ws.resolve("clip_red.png").toFile());

                SlotModel baseSl = new SlotModel();
                baseSl.skeleton = maskSk; baseSl.name = "base"; baseSl.bone = rootB;
                RegionAttachmentModel baseReg = new RegionAttachmentModel();
                baseReg.name = "base"; baseReg.imagePath = "base"; baseReg.x = 0; baseReg.y = 200; baseReg.width = 60; baseReg.height = 60;
                baseSl.activeAttachment = baseReg;
                SlotModel clipSl = new SlotModel();
                clipSl.skeleton = maskSk; clipSl.name = "clip_red"; clipSl.bone = rootB;
                RegionAttachmentModel clipReg = new RegionAttachmentModel();
                clipReg.name = "clip_red"; clipReg.imagePath = "clip_red"; clipReg.x = 0; clipReg.y = 200; clipReg.width = 120; clipReg.height = 120;
                clipSl.activeAttachment = clipReg;
                maskSk.slots.add(baseSl, clipSl);

                SlotCompositingManager.setProfile(new SlotCompositingProfile(
                        "MaskQA", "clip_red", ExtendedBlendMode.MULTIPLY, List.of("base"), false, "", 0f, "", 0f));
                BufferedImage compImg = HeadlessRigPreviewRenderer.renderRichToImage(maskSk,
                        new HeadlessRigPreviewRenderer.RichRenderOptions(
                                new HeadlessRigPreviewRenderer.RenderOptions(256, 256, true, false, false, false, 1.0f),
                                ws, true, false, false, StagePostProcessConfig.OutputMode.TRANSPARENT_ALPHA));
                // Count opaque red pixels: must be <= 60*60 + small tolerance (clipped to base, NOT 120*120 = 14400!)
                int opaqueRed = 0;
                for (int y = 0; y < compImg.getHeight(); y++) {
                    for (int x = 0; x < compImg.getWidth(); x++) {
                        int argb = compImg.getRGB(x, y);
                        int a = (argb >>> 24) & 0xFF, r = (argb >>> 16) & 0xFF, g = (argb >>> 8) & 0xFF;
                        if (a > 200 && r > 220 && g < 30) opaqueRed++;
                    }
                }
                assertTrue("clipping mask constrained 120x120 multiply layer to ~60x60 base (" + opaqueRed + " px)",
                        opaqueRed >= 3000 && opaqueRed <= 4200);

                // 4) Real animation playback in webp_anim (plays authored keyframes, not root rocking)
                lower.animateRotation = 0.0f;
                callToolOk(mcp, 5, "animation.upsert", "{\"name\":\"slash\",\"loop\":true}");
                callToolOk(mcp, 6, "animation.set_keyframes",
                        "{\"animation\":\"slash\",\"bone\":\"lower_arm\",\"channel\":\"rotate\",\"times\":[0,0.5,1.0],\"values\":[0,60,0]}");
                callToolOk(mcp, 7, "animation.set_keyframes",
                        "{\"animation\":\"slash\",\"bone\":\"upper_arm\",\"channel\":\"translate_y\",\"times\":[0,0.5,1.0],\"values\":[0,-20,0]}");
                callToolOk(mcp, 8, "export.asset",
                        "{\"format\":\"webp_anim\",\"animation\":\"slash\",\"outputPath\":\"slash.webp\",\"width\":128,\"height\":128,\"frameCount\":6,\"durationMs\":80,\"drawBones\":false}");
                var webpHdr = ModernMediaExportBridge.decodeAnimatedWebpHeader(Files.readAllBytes(ws.resolve("slash.webp")));
                assertEquals("real anim webp 6 frames", 6, webpHdr.frameCount());
                assertEquals("real anim webp 128px", 128, webpHdr.width());
                assertEquals("root rotation untouched after export", 0.0f, sk.bones.first().animateRotation);

                // 5) Multi-axis 2.5D WarpDeformer accumulation (ParamAngleX Yaw + ParamAngleY Pitch simultaneously!)
                callToolOk(mcp, 9, "deform.create_warp",
                        "{\"id\":\"limb_warp\",\"name\":\"Limb25DWarp\",\"slot\":\"limb\",\"cols\":4,\"rows\":4,\"x\":-20,\"y\":60,\"width\":240,\"height\":180}");
                callToolOk(mcp, 10, "puppet.init_vtuber_params", "{}");
                callToolOk(mcp, 11, "puppet.bind_keyforms",
                        "{\"param\":\"ParamAngleX\",\"targetWarp\":\"limb_warp\",\"warpMode\":\"yaw_25d\",\"strength\":1.0}");
                callToolOk(mcp, 12, "puppet.bind_keyforms",
                        "{\"param\":\"ParamAngleY\",\"targetWarp\":\"limb_warp\",\"warpMode\":\"pitch_25d\",\"strength\":1.0}");
                callToolOk(mcp, 13, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamAngleX\":30,\"ParamAngleY\":30},\"apply\":true}");
                WarpDeformer wdAccum = WarpDeformerManager.get("limb_warp");
                assertNotNull("limb_warp active", wdAccum);
                float midXBefore = wdAccum.restX + wdAccum.restWidth * 0.5f;
                float midYBefore = wdAccum.restY + wdAccum.restHeight * 0.5f;
                com.badlogic.gdx.math.Vector2 midEval = new com.badlogic.gdx.math.Vector2();
                wdAccum.evaluate(0.5f, 0.5f, midEval);
                assertTrue("2.5D Yaw+Pitch accumulated X shift (" + (midEval.x - midXBefore) + ")",
                        Math.abs(midEval.x - midXBefore) > 3.0f);
                assertTrue("2.5D Yaw+Pitch accumulated Y shift (" + (midEval.y - midYBefore) + ")",
                        Math.abs(midEval.y - midYBefore) > 2.0f);
                callToolOk(mcp, 14, "export.asset",
                        "{\"format\":\"webp_anim\",\"outputPath\":\"tracking.webp\",\"width\":128,\"height\":128,\"frameCount\":6,\"durationMs\":50,\"puppetTrack\":[{\"t\":0,\"params\":{\"ParamAngleX\":0,\"ParamAngleY\":0}},{\"t\":0.15,\"params\":{\"ParamAngleX\":-30,\"ParamAngleY\":20}},{\"t\":0.30,\"params\":{\"ParamAngleX\":0,\"ParamAngleY\":0}}]}");
                var trackHdr = ModernMediaExportBridge.decodeAnimatedWebpHeader(Files.readAllBytes(ws.resolve("tracking.webp")));
                assertEquals("puppetTrack 2.5D tracking webp 6 frames", 6, trackHdr.frameCount());
                // Headless animated GIF from the same puppet track, framed by viewBounds (world units).
                callToolOk(mcp, 15, "export.asset",
                        "{\"format\":\"gif\",\"outputPath\":\"tracking.gif\",\"width\":96,\"height\":80,\"frameCount\":6,\"durationMs\":50,\"backgroundMode\":\"NORMAL\",\"viewBounds\":[200,240,-40,40],\"puppetTrack\":[{\"t\":0,\"params\":{\"ParamAngleX\":0}},{\"t\":0.15,\"params\":{\"ParamAngleX\":-30}},{\"t\":0.30,\"params\":{\"ParamAngleX\":0}}]}");
                try (var gifIn = ImageIO.createImageInputStream(ws.resolve("tracking.gif").toFile())) {
                    var gifReader = ImageIO.getImageReadersByFormatName("gif").next();
                    gifReader.setInput(gifIn, false);
                    assertEquals("puppetTrack gif 6 frames", 6, gifReader.getNumImages(true));
                    assertEquals("gif width", 96, gifReader.getWidth(0));
                    assertEquals("gif height", 80, gifReader.getHeight(0));
                    gifReader.dispose();
                }
                assertFalse("no partial gif left behind", Files.exists(ws.resolve("tracking.gif.part")));
                // viewBounds really frames the shot: bounds far from the puppet give an empty (one-colour) frame
                String clampResp = callToolOk(mcp, 16, "export.asset",
                        "{\"format\":\"gif\",\"outputPath\":\"empty.gif\",\"width\":5000,\"height\":80,\"frameCount\":2,\"durationMs\":50,\"backgroundMode\":\"NORMAL\",\"viewBounds\":[5000,5000,5100,5100]}");
                assertTrue("oversize width reported as a warning: " + clampResp, clampResp.contains("clamped to 1024x80"));
                java.util.function.Function<String, Integer> colours = name -> {
                    try {
                        java.awt.image.BufferedImage f = ImageIO.read(ws.resolve(name).toFile());
                        java.util.Set<Integer> set = new java.util.HashSet<>();
                        for (int y = 0; y < f.getHeight(); y++) {
                            for (int x = 0; x < f.getWidth(); x++) set.add(f.getRGB(x, y));
                        }
                        return set.size();
                    } catch (java.io.IOException e) {
                        throw new RuntimeException(e);
                    }
                };
                assertEquals("far-away viewBounds show only background", 1, (long) colours.apply("empty.gif"));
                assertTrue("viewBounds on the puppet show it", colours.apply("tracking.gif") > 1);

                // 6) Exact affine region scaling on 90-deg rotated bone (blink = vertical squish, zero 8px mouth inflation!)
                //    + upper-anchored unipolar ParamEyeLOpen (min=0, default=1, max=1) + live 2-bone IK evaluation!
                SkeletonModel affSk = new SkeletonModel();
                affSk.name = "AffineQA";
                BoneModel affRoot = new BoneModel(); affRoot.skeleton = affSk; affRoot.name = "root"; affSk.bones.add(affRoot);
                BoneModel eyeBone = new BoneModel();
                eyeBone.skeleton = affSk; eyeBone.name = "eye_test"; eyeBone.parent = affRoot;
                eyeBone.setupX = 0; eyeBone.setupY = 100; eyeBone.setupRotation = 90.0f;
                eyeBone.animateX = 0; eyeBone.animateY = 100; eyeBone.animateRotation = 90.0f;
                eyeBone.animateScaleX = 0.10f; eyeBone.animateScaleY = 1.0f; // 90-deg bone local X = world VERTICAL!
                affSk.bones.add(eyeBone);
                BufferedImage eyePng = new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB);
                for (int y = 0; y < 40; y++) for (int x = 0; x < 40; x++) eyePng.setRGB(x, y, 0xFF00AAFF);
                ImageIO.write(eyePng, "PNG", ws.resolve("eye_test.png").toFile());
                SlotModel eyeSlot = new SlotModel(); eyeSlot.skeleton = affSk; eyeSlot.name = "eye_test"; eyeSlot.bone = eyeBone;
                RegionAttachmentModel eyeReg = new RegionAttachmentModel();
                eyeReg.name = "eye_test"; eyeReg.imagePath = "eye_test.png";
                eyeReg.width = 40; eyeReg.height = 40; eyeReg.rotation = -90.0f; // counter-rotated to appear upright
                eyeSlot.activeAttachment = eyeReg;
                affSk.slots.add(eyeSlot);
                BufferedImage blinkRender = HeadlessRigPreviewRenderer.renderRichToImage(affSk,
                        new HeadlessRigPreviewRenderer.RichRenderOptions(
                                new HeadlessRigPreviewRenderer.RenderOptions(200, 200, true, false, false, false, 1.0f),
                                ws, true, false, false, StagePostProcessConfig.OutputMode.TRANSPARENT_ALPHA),
                        new float[] { 100f, 150f, 1.0f });
                int bMinX = 200, bMaxX = -1, bMinY = 200, bMaxY = -1;
                for (int y = 0; y < 200; y++) for (int x = 0; x < 200; x++) {
                    if (((blinkRender.getRGB(x, y) >>> 24) & 0xFF) > 128) {
                        if (x < bMinX) bMinX = x; if (x > bMaxX) bMaxX = x;
                        if (y < bMinY) bMinY = y; if (y > bMaxY) bMaxY = y;
                    }
                }
                int blinkW = bMaxX - bMinX + 1;
                int blinkH = bMaxY - bMinY + 1;
                assertTrue("90-deg bone scaleX=0.10 squishes eye VERTICALLY (w=" + blinkW + ", h=" + blinkH + ")",
                        blinkW >= 34 && blinkH <= 6);

                // Upper-anchored unipolar ParamEyeLOpen (0=closed -> 1=open)
                callToolOk(mcp, 15, "puppet.bind_keyforms",
                        "{\"param\":\"ParamEyeLOpen\",\"targetBone\":\"upper_arm\",\"minScaleX\":-0.85}");
                callToolOk(mcp, 16, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamEyeLOpen\":1.0},\"apply\":true}");
                assertTrue("ParamEyeLOpen=1.0 is identity scaleX=1.0", Math.abs(upper.animateScaleX - 1.0f) < 1.0e-3f);
                callToolOk(mcp, 17, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamEyeLOpen\":0.0},\"apply\":true}");
                assertTrue("ParamEyeLOpen=0.0 applies minScaleX=-0.85 -> 0.15 (" + upper.animateScaleX + ")",
                        Math.abs(upper.animateScaleX - 0.15f) < 1.0e-3f);
                // Restore open eye scale (1.0) before running 2-bone IK test on upper_arm -> lower_arm
                callToolOk(mcp, 18, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamEyeLOpen\":1.0},\"apply\":true}");

                // Live 2-bone analytic IK evaluation
                callToolOk(mcp, 19, "ik.create_fabrik",
                        "{\"name\":\"arm_ik\",\"startBone\":\"upper_arm\",\"chainLength\":2,\"targetBone\":\"arm_ik_t\",\"bendPositive\":true}");
                BoneModel ikTarget = sk.findBone("arm_ik_t");
                assertNotNull("auto-created IK target exists", ikTarget);
                ikTarget.animateX = 120.0f;
                ikTarget.animateY = 180.0f;
                HeadlessRigPreviewRenderer.solveActiveIkConstraints(sk);
                AutoRigTemplateEngine.BoneWorldTransform tipTf = AutoRigTemplateEngine.computeWorldTransform(lower, true);
                float tipX = tipTf.localToWorldX(lower.length, 0.0f);
                float tipY = tipTf.localToWorldY(lower.length, 0.0f);
                assertTrue("2-bone IK reaches target within 2px (err=" + Math.hypot(tipX - 120f, tipY - 180f) + ")",
                        Math.hypot(tipX - 120.0f, tipY - 180.0f) < 2.0f);

                // Slot opacity crossfade (blink closed lash) & slot_alpha animation timeline
                callToolOk(mcp, 20, "slot.upsert",
                        "{\"name\":\"lash_closed\",\"bone\":\"upper_arm\",\"visible\":true,\"opacity\":0.0,\"blendMode\":\"NORMAL\"}");
                SlotModel lashSlot = sk.findSlot("lash_closed");
                assertNotNull("lash_closed slot created", lashSlot);
                assertTrue("lash_closed starts transparent", Math.abs(lashSlot.setupColor.a) < 1.0e-3f);
                callToolOk(mcp, 21, "puppet.bind_keyforms",
                        "{\"param\":\"ParamEyeLOpen\",\"targetSlot\":\"lash_closed\",\"stops\":[0.0,0.25,1.0],\"minOpacity\":1.0,\"midOpacity\":0.0,\"maxOpacity\":0.0}");
                callToolOk(mcp, 22, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamEyeLOpen\":0.0},\"apply\":true}");
                assertTrue("lash_closed crossfades to 1.0 at ParamEyeLOpen=0.0 (" + lashSlot.animateColor.a + ")",
                        Math.abs(lashSlot.animateColor.a - 1.0f) < 1.0e-3f);
                callToolOk(mcp, 23, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamEyeLOpen\":1.0},\"apply\":true}");
                assertTrue("lash_closed returns to 0.0 at ParamEyeLOpen=1.0 (" + lashSlot.animateColor.a + ")",
                        Math.abs(lashSlot.animateColor.a) < 1.0e-3f);
                callToolOk(mcp, 24, "animation.set_keyframes",
                        "{\"animation\":\"attack\",\"slot\":\"lash_closed\",\"channel\":\"slot_alpha\",\"times\":[0.0,0.5,1.0],\"values\":[0.0,0.9,0.0]}");

                // 2D coupled (ParamAngleX x ParamAngleY) 3D Ellipsoidal Head Projection (sphere_head_25d):
                // guarantees 0.000px rest error, coupled diagonal 3D rotation, and strict monotonic ordering
                // so far eye & brow can NEVER cross/collide with outer hair or star clip!
                callToolOk(mcp, 25, "deform.create_warp",
                        "{\"id\":\"head_sphere_3d\",\"slots\":[\"arm_mesh\",\"lash_closed\"],\"anchorBone\":\"upper_arm\",\"cols\":7,\"rows\":7,\"x\":-100,\"y\":-100,\"width\":200,\"height\":200}");
                callToolOk(mcp, 26, "puppet.bind_keyforms",
                        "{\"paramX\":\"ParamAngleX\",\"paramY\":\"ParamAngleY\",\"targetWarp\":\"head_sphere_3d\",\"warpMode\":\"sphere_head_25d\",\"maxYawDeg\":24,\"maxPitchDeg\":18,\"depthScale\":0.85}");
                WarpDeformer spW = WarpDeformerManager.get("head_sphere_3d");
                assertNotNull("head_sphere_3d warp created", spW);
                assertEquals("deform.create_warp populates targetSlotNames from slots alias", 2, spW.targetSlotNames.size());
                assertEquals("anchorBoneName preserved", "upper_arm", spW.anchorBoneName);
                callToolOk(mcp, 27, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamAngleX\":0,\"ParamAngleY\":0},\"apply\":true}");
                float[] probeRest = { 0f, 0f, 35f, 10f, 75f, 10f };
                spW.deformVertices(probeRest, 0, 3, 2);
                assertTrue("sphere_head_25d rest (0,0) has 0px drift",
                        Math.hypot(probeRest[0], probeRest[1]) < 1.0e-3f);
                callToolOk(mcp, 28, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamAngleX\":30,\"ParamAngleY\":20},\"apply\":true}");
                float[] probeTurn = { 0f, 0f, 35f, 10f, 75f, 10f };
                spW.deformVertices(probeTurn, 0, 3, 2);
                assertTrue("sphere_head_25d (+30,+20) rotates center right & up (" + probeTurn[0] + "," + probeTurn[1] + ")",
                        probeTurn[0] > 10.0f && probeTurn[1] > 4.0f);
                assertTrue("sphere_head_25d preserves strict monotonic order farEye < farHair ("
                        + probeTurn[2] + " < " + probeTurn[4] + ")", probeTurn[2] + 12.0f < probeTurn[4]);

                // Multi-depth 2.5D parallax: front bangs (zOffset=+0.8) MUST slide strictly ahead of face_contour_25d (zOffset=0.0),
                // while back hair (zOffset=-0.8) shifts in the OPPOSITE direction (-X) under identical +yaw!
                callToolOk(mcp, 29, "deform.create_warp",
                        "{\"id\":\"face_contour_w\",\"targetSlots\":[\"arm_mesh\"],\"anchorBone\":\"upper_arm\",\"cols\":7,\"rows\":7,\"x\":-100,\"y\":-100,\"width\":200,\"height\":200}");
                callToolOk(mcp, 30, "puppet.bind_keyforms",
                        "{\"paramX\":\"ParamAngleX\",\"paramY\":\"ParamAngleY\",\"targetWarp\":\"face_contour_w\",\"warpMode\":\"face_contour_25d\",\"maxYawDeg\":24,\"maxPitchDeg\":18,\"depthScale\":0.45,\"zOffset\":0.0}");
                callToolOk(mcp, 31, "deform.create_warp",
                        "{\"id\":\"bangs_front_w\",\"targetSlots\":[\"lash_closed\"],\"anchorBone\":\"upper_arm\",\"cols\":7,\"rows\":7,\"x\":-100,\"y\":-100,\"width\":200,\"height\":200}");
                callToolOk(mcp, 32, "puppet.bind_keyforms",
                        "{\"paramX\":\"ParamAngleX\",\"paramY\":\"ParamAngleY\",\"targetWarp\":\"bangs_front_w\",\"warpMode\":\"hair_layer_25d\",\"maxYawDeg\":24,\"maxPitchDeg\":18,\"depthScale\":0.65,\"zOffset\":0.85,\"rootZScale\":0.25}");
                callToolOk(mcp, 33, "deform.create_warp",
                        "{\"id\":\"hair_back_w\",\"targetSlots\":[\"arm_mesh\"],\"anchorBone\":\"upper_arm\",\"cols\":7,\"rows\":7,\"x\":-100,\"y\":-100,\"width\":200,\"height\":200}");
                callToolOk(mcp, 34, "puppet.bind_keyforms",
                        "{\"paramX\":\"ParamAngleX\",\"paramY\":\"ParamAngleY\",\"targetWarp\":\"hair_back_w\",\"warpMode\":\"hair_layer_25d\",\"maxYawDeg\":24,\"maxPitchDeg\":18,\"depthScale\":0.0,\"zOffset\":-0.85,\"nearFill\":0.0}");
                callToolOk(mcp, 35, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamAngleX\":30,\"ParamAngleY\":0},\"apply\":true}");
                float[] pFace = { 0f, 10f };
                float[] pBangs = { 0f, 10f };
                float[] pBack = { 0f, 10f };
                WarpDeformerManager.get("face_contour_w").deformVertices(pFace, 0, 1, 2);
                WarpDeformerManager.get("bangs_front_w").deformVertices(pBangs, 0, 1, 2);
                WarpDeformerManager.get("hair_back_w").deformVertices(pBack, 0, 1, 2);
                assertTrue("front bangs slide strictly ahead of face_contour (" + pBangs[0] + " > " + pFace[0] + ")",
                        pBangs[0] > pFace[0] + 10.0f);
                assertTrue("negative-Z back hair shifts opposite (-X) under +yaw (" + pBack[0] + " < -10)",
                        pBack[0] < -10.0f);

                // Anatomical Loomis-plane 3D skull: chin tip (ny=-0.82) MUST swing in cohesive skeletal alignment
                // directly beneath mouth (ny=-0.45) instead of staying behind like a round balloon!
                callToolOk(mcp, 36, "deform.create_warp",
                        "{\"id\":\"loomis_face_w\",\"targetSlots\":[\"arm_mesh\"],\"anchorBone\":\"upper_arm\",\"cols\":7,\"rows\":7,\"x\":-100,\"y\":-100,\"width\":200,\"height\":200}");
                callToolOk(mcp, 37, "puppet.bind_keyforms",
                        "{\"paramX\":\"ParamAngleX\",\"paramY\":\"ParamAngleY\",\"targetWarp\":\"loomis_face_w\",\"warpMode\":\"loomis_face_25d\",\"maxYawDeg\":26,\"maxPitchDeg\":20,\"depthScale\":0.84,\"zOffset\":0.0}");
                callToolOk(mcp, 38, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamAngleX\":30,\"ParamAngleY\":0},\"apply\":true}");
                float[] pLoomis = { 0f, -45f, 0f, -82f, -55f, -20f, 55f, -20f }; // mouth, chin, left/right cheeks
                WarpDeformerManager.get("loomis_face_w").deformVertices(pLoomis, 0, 4, 2);
                assertTrue("loomis_face_25d swings chin tip cleanly with mouth (" + pLoomis[2] + " vs " + pLoomis[0] + ")",
                        pLoomis[2] > 14.0f && Math.abs(pLoomis[2] - pLoomis[0]) < 4.0f);
                float turnedFaceW = pLoomis[6] - pLoomis[4];
                assertTrue("loomis_face_25d preserves natural face width without squishing or ballooning (" + turnedFaceW + ")",
                        turnedFaceW >= 100.0f && turnedFaceW <= 112.0f);

                // Cylindrical High-ROM live25d_face: guarantees 0.000px rest error, genuine asymmetric 3/4 cheek ratio
                // (broad expansive near cheek >= 1.50x far cheek!), full solid face width, cohesive chin-mouth alignment,
                // true pitch-up crown foreshortening, and smooth convex pitch-down dome (zero 12:00 M-pinch dent!).
                callToolOk(mcp, 39, "deform.create_warp",
                        "{\"id\":\"live25d_face_w\",\"targetSlots\":[\"arm_mesh\"],\"anchorBone\":\"upper_arm\",\"cols\":9,\"rows\":9,\"x\":-100,\"y\":-100,\"width\":200,\"height\":200}");
                callToolOk(mcp, 40, "puppet.bind_keyforms",
                        "{\"paramX\":\"ParamAngleX\",\"paramY\":\"ParamAngleY\",\"targetWarp\":\"live25d_face_w\",\"warpMode\":\"live25d_face\",\"maxYawDeg\":32,\"maxPitchDeg\":20,\"depthScale\":1.0,\"zOffset\":0.0}");
                callToolOk(mcp, 41, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamAngleX\":0,\"ParamAngleY\":0},\"apply\":true}");
                float[] pL25Rest = { 0f, -45f, 0f, -82f, -55f, -20f, 55f, -20f };
                WarpDeformerManager.get("live25d_face_w").deformVertices(pL25Rest, 0, 4, 2);
                assertTrue("live25d_face rest (0,0) has 0px drift", Math.hypot(pL25Rest[0], pL25Rest[1] + 45f) < 1.0e-3f);
                callToolOk(mcp, 42, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamAngleX\":30,\"ParamAngleY\":0},\"apply\":true}");
                float[] pL25Turn = { 0f, -45f, 0f, -82f, -55f, -20f, 55f, -20f }; // mouth, chin, nearCheek(-55), farCheek(+55)
                WarpDeformerManager.get("live25d_face_w").deformVertices(pL25Turn, 0, 4, 2);
                float l25NearCheekW = pL25Turn[2] - pL25Turn[4];
                float l25FarCheekW = pL25Turn[6] - pL25Turn[2];
                float l25TotalW = pL25Turn[6] - pL25Turn[4];
                assertTrue("live25d_face produces true high-ROM 3/4 nearCheek > 1.50x farCheek ("
                        + l25NearCheekW + " vs " + l25FarCheekW + ")", l25NearCheekW > l25FarCheekW * 1.50f);
                assertTrue("live25d_face preserves solid face width >= 98 (" + l25TotalW + ")", l25TotalW >= 98.0f);
                assertTrue("live25d_face keeps chin & mouth aligned (" + pL25Turn[2] + " vs " + pL25Turn[0] + ")",
                        Math.abs(pL25Turn[2] - pL25Turn[0]) < 6.0f);
                // Pitch up: top crown (y=98) foreshortens downward instead of stretching upward into an egg!
                callToolOk(mcp, 43, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamAngleX\":0,\"ParamAngleY\":30},\"apply\":true}");
                float[] pL25Up = { 0f, 98f, 0f, 0f };
                WarpDeformerManager.get("live25d_face_w").deformVertices(pL25Up, 0, 2, 2);
                assertTrue("live25d_face foreshortens crown downward on look_up (" + pL25Up[1] + " < 94)",
                        pL25Up[1] < 94.0f);
                // Pitch down: smooth convex 12:00 dome (center crown >= side crown, zero M-shaped pinch dent!)
                callToolOk(mcp, 44, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamAngleX\":0,\"ParamAngleY\":-30},\"apply\":true}");
                float[] pL25Down = { 0f, 98f, 45f, 98f };
                WarpDeformerManager.get("live25d_face_w").deformVertices(pL25Down, 0, 2, 2);
                assertTrue("live25d_face keeps 12:00 crown dome convex on look_down (" + pL25Down[1] + " >= " + pL25Down[3] + ")",
                        pL25Down[1] >= pL25Down[3] - 0.5f);
                // Rigid 3D-anchored accessory mode (hairpins/clips): zero near-side pancake stretch, clean far-side foreshortening!
                callToolOk(mcp, 45, "deform.create_warp",
                        "{\"id\":\"live25d_acc_w\",\"targetSlots\":[\"arm_mesh\"],\"anchorBone\":\"upper_arm\",\"cols\":5,\"rows\":5,\"x\":-100,\"y\":-100,\"width\":200,\"height\":200}");
                callToolOk(mcp, 46, "puppet.bind_keyforms",
                        "{\"paramX\":\"ParamAngleX\",\"paramY\":\"ParamAngleY\",\"targetWarp\":\"live25d_acc_w\",\"warpMode\":\"live25d_accessory\",\"maxYawDeg\":31,\"maxPitchDeg\":20,\"depthScale\":0.94,\"zOffset\":0.06,\"anchorNx\":0.65,\"anchorNy\":0.34}");
                callToolOk(mcp, 47, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamAngleX\":-30,\"ParamAngleY\":0},\"apply\":true}");
                float[] pAccNear = { 50f, 34f, 80f, 34f }; // 30px wide hairpin on near side
                WarpDeformerManager.get("live25d_acc_w").deformVertices(pAccNear, 0, 2, 2);
                float accNearW = pAccNear[2] - pAccNear[0];
                assertTrue("live25d_accessory prevents near-side horizontal pancake stretch (" + accNearW + ")",
                        accNearW >= 29.0f && accNearW <= 33.0f);
                callToolOk(mcp, 48, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamAngleX\":30,\"ParamAngleY\":0},\"apply\":true}");
                float[] pAccFar = { 50f, 34f, 80f, 34f };
                WarpDeformerManager.get("live25d_acc_w").deformVertices(pAccFar, 0, 2, 2);
                float accFarW = pAccFar[2] - pAccFar[0];
                assertTrue("live25d_accessory foreshortens cleanly on far side (" + accFarW + ")",
                        accFarW >= 13.0f && accFarW <= 20.0f);

                // Commercial 35:65 High-ROM Architecture:
                // 1) Hierarchical parent-child WarpDeformer chaining (live25d_eye_child -> live25d_features_3565)
                // 2) Occiput back-of-head cranium expansion (live25d_occiput_3565)
                // 3) V-chin swinging cleanly past neck edge (live25d_face_3565)
                // 4) Per-vertex ArtMesh keyforms (MESH_VERTICES) + dynamic Z-order (SLOT_DRAW_ORDER)
                callToolOk(mcp, 49, "deform.create_warp",
                        "{\"id\":\"occiput_3565_w\",\"targetSlots\":[\"arm_mesh\"],\"anchorBone\":\"upper_arm\",\"cols\":9,\"rows\":9,\"x\":-140,\"y\":-140,\"width\":280,\"height\":280}");
                callToolOk(mcp, 50, "puppet.bind_keyforms",
                        "{\"paramX\":\"ParamAngleX\",\"paramY\":\"ParamAngleY\",\"targetWarp\":\"occiput_3565_w\",\"warpMode\":\"live25d_occiput_3565\",\"maxYawDeg\":34,\"maxPitchDeg\":20,\"depthScale\":1.0,\"zOffset\":-0.12}");
                callToolOk(mcp, 51, "deform.create_warp",
                        "{\"id\":\"face_3565_w\",\"targetSlots\":[\"arm_mesh\"],\"anchorBone\":\"upper_arm\",\"cols\":9,\"rows\":9,\"x\":-140,\"y\":-140,\"width\":280,\"height\":280}");
                callToolOk(mcp, 52, "puppet.bind_keyforms",
                        "{\"paramX\":\"ParamAngleX\",\"paramY\":\"ParamAngleY\",\"targetWarp\":\"face_3565_w\",\"warpMode\":\"live25d_face_3565\",\"maxYawDeg\":34,\"maxPitchDeg\":20,\"depthScale\":1.0,\"zOffset\":0.0}");
                callToolOk(mcp, 53, "deform.create_warp",
                        "{\"id\":\"feat_parent_w\",\"targetSlots\":[],\"anchorBone\":\"upper_arm\",\"cols\":9,\"rows\":9,\"x\":-140,\"y\":-140,\"width\":280,\"height\":280}");
                callToolOk(mcp, 54, "puppet.bind_keyforms",
                        "{\"paramX\":\"ParamAngleX\",\"paramY\":\"ParamAngleY\",\"targetWarp\":\"feat_parent_w\",\"warpMode\":\"live25d_features_3565\",\"maxYawDeg\":34,\"maxPitchDeg\":20,\"depthScale\":1.0,\"zOffset\":0.10}");
                callToolOk(mcp, 55, "deform.create_warp",
                        "{\"id\":\"eye_child_w\",\"parentDeformer\":\"feat_parent_w\",\"targetSlots\":[\"arm_mesh\"],\"cols\":5,\"rows\":5,\"x\":10,\"y\":-20,\"width\":50,\"height\":40}");
                callToolOk(mcp, 56, "puppet.bind_keyforms",
                        "{\"paramX\":\"ParamAngleX\",\"paramY\":\"ParamAngleY\",\"targetWarp\":\"eye_child_w\",\"warpMode\":\"live25d_eye_child\",\"maxYawDeg\":34,\"maxPitchDeg\":20,\"depthScale\":1.0,\"sideBias\":1.0}");
                callToolOk(mcp, 57, "puppet.bind_keyforms",
                        "{\"param\":\"ParamAngleX\",\"targetDrawOrderSlot\":\"limb\",\"minOrder\":-5,\"midOrder\":0,\"maxOrder\":5}");
                callToolOk(mcp, 58, "puppet.bind_keyforms",
                        "{\"param\":\"ParamAngleX\",\"targetMeshSlot\":\"limb\",\"meshMode\":\"face_jaw_3565\",\"strength\":1.0}");
                callToolOk(mcp, 59, "puppet.set_params_and_expression",
                        "{\"params\":{\"ParamAngleX\":-30,\"ParamAngleY\":0},\"apply\":true}");
                // Verify true 3D counter-parallax occiput blooms outward behind the near temple (prevents squashed 2D head!)
                float[] pOcc = { 90f, 35f, -90f, 35f };
                WarpDeformerManager.get("occiput_3565_w").deformVertices(pOcc, 0, 2, 2);
                assertTrue("occiput_3565 preserves full spherical 3D back-of-head volume without flat collapse or ponytail bulge (" + pOcc[0] + ")",
                        pOcc[0] > 90.0f && pOcc[0] < 128.0f);
                // Verify 4-Law 3/4 facial geometry: cohesive clockwise roll tilt (far eye UP, near eye DOWN ~7-12 deg),
                // eyes/mid-face proud ahead of receded chin along the tilted facial axis, and broad open near cheek!
                float[] pF3565 = { 0f, -100f, 66f, -20f, -66f, -20f }; // chin, nearCheek(+66), farCheek(-66)
                WarpDeformerManager.get("face_3565_w").deformVertices(pF3565, 0, 3, 2);
                float[] pFeatEyes = { 0f, 0f, -44f, 0f, 44f, 0f }; // center, farEye(-44), nearEye(+44)
                WarpDeformerManager.get("feat_parent_w").deformVertices(pFeatEyes, 0, 3, 2);
                float eyeDx = pFeatEyes[4] - pFeatEyes[2];
                float eyeDy = pFeatEyes[5] - pFeatEyes[3]; // Y-up: negative on left turn (far eye higher than near eye!)
                float eyeTiltDeg = (float) Math.toDegrees(Math.atan2(-eyeDy, eyeDx));
                assertTrue("Law 1 facial-plane yaw-coupled roll tilt lands in [6, 13] deg (" + eyeTiltDeg + ")",
                        eyeTiltDeg >= 6.0f && eyeTiltDeg <= 13.0f);
                float rollCos = (float) Math.cos(Math.toRadians(eyeTiltDeg));
                float rollSin = (float) Math.sin(Math.toRadians(eyeTiltDeg));
                // Project eye center & chin onto the rolled horizontal head axis (unrolls the rigid ~9.5 deg head tilt)
                float eyeAlongHead = pFeatEyes[0] * rollCos - pFeatEyes[1] * rollSin;
                float chinAlongHead = pF3565[0] * rollCos - pF3565[1] * rollSin;
                float near3565 = pF3565[2] - pFeatEyes[0];
                float far3565 = pFeatEyes[0] - pF3565[4];
                assertTrue("eyes/mid-face stay proud ahead of receded chin along tilted facial axis (eye="
                        + eyeAlongHead + " vs chin=" + chinAlongHead + ")", eyeAlongHead < chinAlongHead - 6.0f);
                assertTrue("chin swings compactly past neck front edge without jutting forward wedge (" + pF3565[0] + ")",
                        pF3565[0] < -22.0f && pF3565[0] > -68.0f);
                assertTrue("face_3565 achieves broad open near cheek 3/4 asymmetry (" + near3565 + " vs " + far3565 + ")",
                        near3565 > far3565 * 1.45f);
                // Verify parent-child hierarchy, dynamic draw-order, and MESH_VERTICES active deltas
                assertEquals("eye_child_w linked to parentDeformer", "feat_parent_w", WarpDeformerManager.get("eye_child_w").parentDeformerId);
                assertTrue("SLOT_DRAW_ORDER evaluated dynamically at -30", PuppetRigManager.getSlotDrawOrderOffset("limb") < -4.0f);
                assertNotNull("MESH_VERTICES evaluated active vertex deltas", PuppetRigManager.getMeshVertexDeltas("limb"));
            } finally {
                WarpDeformerManager.clear();
                SlotCompositingManager.clear();
                ProjectSidecarStore.activateProject(null);
                ProjectSidecarStore.clearAllManagers();
                TestFixtures.deleteRecursively(ws.toFile());
            }
            return null;
        });
    }

    private static String callToolOk(McpJsonRpcServer mcp, int id, String name, String argsJson) {
        String req = "{\"jsonrpc\":\"2.0\",\"id\":" + id + ",\"method\":\"tools/call\",\"params\":{\"name\":\""
                + name + "\",\"arguments\":" + argsJson + "}}";
        String resp = mcp.handleMessage(req);
        assertNotNull("null MCP response for " + name, resp);
        JsonValue root = new JsonReader().parse(resp);
        JsonValue res = root.get("result");
        assertNotNull("missing result for " + name + ": " + resp, res);
        assertFalse("tool returned isError for " + name + ": " + resp, res.getBoolean("isError", false));
        return resp;
    }

    private static byte[] buildPcm16Wav(int sampleRate, short[] samples) {
        int dataBytes = samples.length * 2;
        ByteBuffer buf = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN);
        buf.put(new byte[] { 'R', 'I', 'F', 'F' });
        buf.putInt(36 + dataBytes);
        buf.put(new byte[] { 'W', 'A', 'V', 'E', 'f', 'm', 't', ' ' });
        buf.putInt(16);
        buf.putShort((short) 1);
        buf.putShort((short) 1);
        buf.putInt(sampleRate);
        buf.putInt(sampleRate * 2);
        buf.putShort((short) 2);
        buf.putShort((short) 16);
        buf.put(new byte[] { 'd', 'a', 't', 'a' });
        buf.putInt(dataBytes);
        for (short s : samples) buf.putShort(s);
        return buf.array();
    }
}
