package com.ownProject.rigflow.editor.agent;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.deform.SoaDeformBatch;
import com.ownProject.rigflow.editor.deform.WarpDeformer;
import com.ownProject.rigflow.editor.deform.WarpDeformerManager;
import com.ownProject.rigflow.editor.importer.layered.LayerNode;
import com.ownProject.rigflow.editor.importer.layered.PsdBinaryReader;
import com.ownProject.rigflow.editor.nla.MotionStudioPanel;
import com.ownProject.rigflow.editor.pipeline.ModernMediaExportBridge;
import com.ownProject.rigflow.editor.pose.PoseLibraryManager;
import com.ownProject.rigflow.editor.project.io.ProjectSidecarStore;
import com.ownProject.rigflow.editor.puppet.PuppetRigManager;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;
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

import static com.ownProject.rigflow.test.Assert.*;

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
        assertTrue("runtime_sdk packages com/ownProject/rigflow/runtime", sh.contains("com/ownProject/rigflow/runtime"));
        assertTrue("CrossEngineRuntimeExporter inside runtime package",
                Files.isRegularFile(Path.of("src/app/src/main/java/com/ownProject/rigflow/runtime/CrossEngineRuntimeExporter.java")));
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
                Path.of("src/app/src/main/java/com/ownProject/rigflow/runtime/CrossEngineRuntimeExporter.java"),
                Path.of("src/app/src/main/java/com/ownProject/rigflow/editor/live/AiInferenceProvider.java"),
                Path.of("src/app/src/main/java/com/ownProject/rigflow/editor/live/AiInferenceRegistry.java"),
                Path.of("src/app/src/main/java/com/ownProject/rigflow/editor/viewport/StagePostProcessPass.java"),
                Path.of("src/app/src/main/java/com/ownProject/rigflow/editor/viewport/WarpCanvasOverlay.java"),
                Path.of("src/app/src/main/java/com/ownProject/rigflow/editor/agent/HeadlessRigPreviewRenderer.java"),
                Path.of("src/app/src/main/java/com/ownProject/rigflow/editor/agent/AgentToolRegistry.java"),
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
