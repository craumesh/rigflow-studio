package org.rigflow.editor.agent;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import org.rigflow.editor.autorig.AutoRigTemplateEngine;
import org.rigflow.editor.deform.SoaDeformBatch;
import org.rigflow.editor.deform.WarpDeformer;
import org.rigflow.editor.deform.WarpDeformerManager;
import org.rigflow.editor.importer.layered.LayerNode;
import org.rigflow.editor.importer.layered.PsdBinaryReader;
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
