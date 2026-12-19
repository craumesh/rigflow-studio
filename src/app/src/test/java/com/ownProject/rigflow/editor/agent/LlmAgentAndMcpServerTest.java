package com.ownProject.rigflow.editor.agent;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.importer.layered.LayerNode;
import com.ownProject.rigflow.editor.importer.layered.PsdBinaryReader;
import com.ownProject.rigflow.editor.project.io.ProjectSidecarStore;
import com.ownProject.rigflow.test.Test;
import com.ownProject.rigflow.test.TestFixtures;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static com.ownProject.rigflow.test.Assert.assertEquals;
import static com.ownProject.rigflow.test.Assert.assertFalse;
import static com.ownProject.rigflow.test.Assert.assertTrue;

/**
 * Headless verification suite for the LLM agent and MCP server:
 * 39-tool catalog + OpenAI/Gemini/MCP schema export, full end-to-end autonomous LLM workflow
 * over MCP stdio (PSD -> template -> smart mesh -> auto-weight -> physics -> puppet -> keyframes ->
 * lip-sync -> validate -> Java2D preview PNG -> GLB/INP/bundle), loopback HTTP /mcp + /health,
 * WorkflowRecipeRunner, sandbox path-traversal rejection + undo/redo, and MCP resources/read.
 */
public final class LlmAgentAndMcpServerTest {

    @Test(timeout = 120000)
    public void toolCatalogExposesAll39ToolsAndExportsMcpOpenAiGeminiSchemas() throws Exception {
        List<AgentTool> tools = AgentToolRegistry.all();
        assertTrue("at least 38 tools registered (got " + tools.size() + ")", tools.size() >= 38);
        assertEquals("exact 42 built-in tools", 42, tools.size());

        Path tmp = Files.createTempDirectory("rigflow-schemas-test");
        try {
            AgentToolRegistry.exportSchemaBundle(tmp);
            JsonValue mcp = new JsonReader().parse(Files.readString(tmp.resolve("mcp-tools.json"), StandardCharsets.UTF_8));
            assertEquals("MCP tools/list matches registry", 42, mcp.get("tools").size);
            JsonValue openai = new JsonReader().parse(Files.readString(tmp.resolve("openai-tools.json"), StandardCharsets.UTF_8));
            assertEquals("OpenAI tool array matches registry", 42, openai.size);
            JsonValue gemini = new JsonReader().parse(Files.readString(tmp.resolve("gemini-tools.json"), StandardCharsets.UTF_8));
            assertEquals("Gemini functionDeclarations matches registry", 42, gemini.get(0).get("functionDeclarations").size);
            assertTrue("MCP client config references --mcp",
                    Files.readString(tmp.resolve("mcp-client-config.json"), StandardCharsets.UTF_8).contains("--mcp"));
        } finally {
            TestFixtures.deleteRecursively(tmp.toFile());
        }
    }

    @Test(timeout = 120000)
    public void fullEndToEndAutonomousLlmWorkflowRunsOverMcpStdio() throws Exception {
        TestFixtures.headless(() -> {
            Path ws = Files.createTempDirectory("rigflow-mcp-e2e");
            try {
                byte[] rgba = new byte[16 * 16 * 4];
                for (int i = 0; i < 16 * 16; i++) {
                    rgba[i * 4] = 56;
                    rgba[i * 4 + 1] = (byte) 189;
                    rgba[i * 4 + 2] = (byte) 248;
                    rgba[i * 4 + 3] = (byte) 255;
                }
                byte[] psdBytes = PsdBinaryReader.writeMinimalPsd(16, 16, List.of(
                        new LayerNode("head", "", 0, 0, 16, 16, 1.0f, true, "norm", false, false, rgba),
                        new LayerNode("hair_front", "", 0, 0, 16, 16, 1.0f, true, "norm", false, false, rgba)), false);
                Files.write(ws.resolve("character.psd"), psdBytes);

                String[] requests = {
                    "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"initialize\",\"params\":{}}",
                    "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}",
                    "{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/call\",\"params\":{\"name\":\"project.create\",\"arguments\":{\"name\":\"LlmHero\",\"fps\":60}}}",
                    "{\"jsonrpc\":\"2.0\",\"id\":4,\"method\":\"tools/call\",\"params\":{\"name\":\"import.psd_or_kra\",\"arguments\":{\"path\":\"character.psd\",\"imagesDir\":\"layers\"}}}",
                    "{\"jsonrpc\":\"2.0\",\"id\":5,\"method\":\"tools/call\",\"params\":{\"name\":\"rig.apply_template\",\"arguments\":{\"template\":\"VTUBER_BUST_25D\",\"bindSlots\":true,\"attachPhysics\":true}}}",
                    "{\"jsonrpc\":\"2.0\",\"id\":6,\"method\":\"tools/call\",\"params\":{\"name\":\"mesh.generate_smart_mesh\",\"arguments\":{\"slot\":\"head\"}}}",
                    "{\"jsonrpc\":\"2.0\",\"id\":7,\"method\":\"tools/call\",\"params\":{\"name\":\"weights.auto_bind\",\"arguments\":{\"slot\":\"head\"}}}",
                    "{\"jsonrpc\":\"2.0\",\"id\":8,\"method\":\"tools/call\",\"params\":{\"name\":\"physics.add_spring_chain\",\"arguments\":{\"bone\":\"hair_front\",\"preset\":\"HAIR_SILKY\"}}}",
                    "{\"jsonrpc\":\"2.0\",\"id\":9,\"method\":\"tools/call\",\"params\":{\"name\":\"puppet.init_vtuber_params\",\"arguments\":{}}}",
                    "{\"jsonrpc\":\"2.0\",\"id\":10,\"method\":\"tools/call\",\"params\":{\"name\":\"puppet.bind_keyforms\",\"arguments\":{\"param\":\"ParamAngleX\",\"targetBone\":\"head\"}}}",
                    "{\"jsonrpc\":\"2.0\",\"id\":11,\"method\":\"tools/call\",\"params\":{\"name\":\"animation.set_keyframes\",\"arguments\":{\"animation\":\"nod\",\"bone\":\"head\",\"t0\":0,\"v0\":0,\"t1\":0.5,\"v1\":15}}}",
                    "{\"jsonrpc\":\"2.0\",\"id\":12,\"method\":\"tools/call\",\"params\":{\"name\":\"lipsync.import_or_analyze\",\"arguments\":{\"playheadSec\":0.4}}}",
                    "{\"jsonrpc\":\"2.0\",\"id\":13,\"method\":\"tools/call\",\"params\":{\"name\":\"rig.validate_and_autofix\",\"arguments\":{\"autoFix\":true}}}",
                    "{\"jsonrpc\":\"2.0\",\"id\":14,\"method\":\"tools/call\",\"params\":{\"name\":\"render.preview_snapshot\",\"arguments\":{\"outputPath\":\"preview.png\",\"width\":256,\"height\":256}}}",
                    "{\"jsonrpc\":\"2.0\",\"id\":15,\"method\":\"tools/call\",\"params\":{\"name\":\"export.asset\",\"arguments\":{\"format\":\"glb\",\"outputPath\":\"out.glb\"}}}",
                    "{\"jsonrpc\":\"2.0\",\"id\":16,\"method\":\"tools/call\",\"params\":{\"name\":\"export.asset\",\"arguments\":{\"format\":\"inochi2d_inp\",\"outputPath\":\"out.inp\"}}}",
                    "{\"jsonrpc\":\"2.0\",\"id\":17,\"method\":\"tools/call\",\"params\":{\"name\":\"export.asset\",\"arguments\":{\"format\":\"rigflow_bundle\",\"outputPath\":\"out.rigflow-proj\"}}}"
                };
                String input = String.join("\n", requests) + "\n";
                ByteArrayOutputStream outBuf = new ByteArrayOutputStream();
                McpJsonRpcServer server = new McpJsonRpcServer(new AgentSession(ws));
                server.serveStdio(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)), outBuf);

                String[] lines = outBuf.toString(StandardCharsets.UTF_8).trim().split("\\R");
                assertEquals("all 17 JSON-RPC responses emitted", 17, lines.length);
                for (int i = 0; i < lines.length; i++) {
                    assertFalse("step " + (i + 1) + " succeeded (got: " + lines[i] + ")", lines[i].contains("\"isError\":true"));
                }
                assertTrue("preview PNG rendered", Files.exists(ws.resolve("preview.png")) && Files.size(ws.resolve("preview.png")) > 200);
                assertTrue("GLB exported", Files.exists(ws.resolve("out.glb")) && Files.size(ws.resolve("out.glb")) > 100);
                assertTrue("INP exported", Files.exists(ws.resolve("out.inp")) && Files.size(ws.resolve("out.inp")) > 100);
                assertTrue("bundle exported", Files.exists(ws.resolve("out.rigflow-proj/manifest.json")));
            } finally {
                ProjectSidecarStore.activateProject(null);
                ProjectSidecarStore.clearAllManagers();
                TestFixtures.deleteRecursively(ws.toFile());
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void loopbackHttpMcpServerHandlesHealthAndJsonRpcThenStopsCleanly() throws Exception {
        McpJsonRpcServer server = new McpJsonRpcServer(new AgentSession(null));
        int port = server.startLoopbackHttp(0);
        assertTrue("server started on ephemeral loopback port", port > 0 && server.isHttpRunning());
        try {
            String health = sendRawHttp(port, "GET /health HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n");
            assertTrue("health returns 200 ok", health.contains("200 OK") && health.contains("\"status\":\"ok\""));

            String body = "{\"jsonrpc\":\"2.0\",\"id\":7,\"method\":\"ping\"}";
            String req = "POST /mcp HTTP/1.1\r\nHost: 127.0.0.1\r\nContent-Type: application/json\r\nContent-Length: "
                    + body.getBytes(StandardCharsets.UTF_8).length + "\r\n\r\n" + body;
            String resp = sendRawHttp(port, req);
            assertTrue("POST /mcp ping succeeds", resp.contains("200 OK") && resp.contains("\"result\":{}"));
        } finally {
            server.stopHttp();
        }
        assertFalse("HTTP server stopped cleanly", server.isHttpRunning());
    }

    @Test(timeout = 120000)
    public void workflowRecipeRunnerExecutesBuiltInRecipeWithVariableSubstitution() throws Exception {
        TestFixtures.headless(() -> {
            Path ws = Files.createTempDirectory("rigflow-recipe-test");
            try {
                AgentSession session = new AgentSession(ws);
                String recipe = WorkflowRecipeRunner.builtInRecipe("audio_to_lipsync_puppet");
                WorkflowRecipeRunner.RecipeReport rep = WorkflowRecipeRunner.runJson(
                        session, recipe, Map.of("outInp", "bot_talker.inp"));
                assertTrue("recipe completed successfully", rep.ok());
                assertEquals("4 steps executed", 4, rep.steps().size());
                assertTrue("output .inp created", Files.exists(ws.resolve("bot_talker.inp")));
            } finally {
                ProjectSidecarStore.activateProject(null);
                ProjectSidecarStore.clearAllManagers();
                TestFixtures.deleteRecursively(ws.toFile());
            }
            return null;
        });
    }

    @Test(timeout = 120000)
    public void agentSessionBlocksPathTraversalAndSupportsUndoRedo() throws Exception {
        Path ws = Files.createTempDirectory("rigflow-sandbox-test");
        try {
            AgentSession session = new AgentSession(ws);
            boolean blocked = false;
            try {
                session.resolveSafePath("../../etc/passwd");
            } catch (SecurityException expected) {
                blocked = true;
            }
            assertTrue("path traversal blocked by sandbox", blocked);

            ProjectSidecarStore.clearAllManagers();
            AgentToolResult r = AgentToolRegistry.invoke(session, "puppet.init_vtuber_params", null);
            assertTrue("init tool ok", r.ok());
            assertTrue("undo works", session.undo());
            assertTrue("redo works", session.redo());
            assertTrue("audit log recorded calls", session.auditLog().size() >= 1);
        } finally {
            ProjectSidecarStore.activateProject(null);
            ProjectSidecarStore.clearAllManagers();
            TestFixtures.deleteRecursively(ws.toFile());
        }
    }

    @Test(timeout = 120000)
    public void mcpResourcesListAndReadExposeLiveStateAndCatalog() throws Exception {
        TestFixtures.headless(() -> {
            McpJsonRpcServer server = new McpJsonRpcServer(new AgentSession(null));
            String listResp = server.handleMessage("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"resources/list\"}");
            assertTrue("lists rigflow://project/state", listResp.contains("rigflow://project/state"));
            String readState = server.handleMessage("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"resources/read\",\"params\":{\"uri\":\"rigflow://project/state\"}}");
            assertTrue("reads project state JSON", readState.contains("revision"));
            String readCat = server.handleMessage("{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"resources/read\",\"params\":{\"uri\":\"rigflow://tools/catalog\"}}");
            assertTrue("reads tool catalog", readCat.contains("export.asset"));
            return null;
        });
    }

    private static String sendRawHttp(int port, String rawReq) throws Exception {
        try (Socket sock = new Socket("127.0.0.1", port)) {
            sock.setSoTimeout(3000);
            OutputStream out = sock.getOutputStream();
            out.write(rawReq.getBytes(StandardCharsets.UTF_8));
            out.flush();
            InputStream in = sock.getInputStream();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
