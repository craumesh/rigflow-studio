package com.ownProject.rigflow.editor.agent;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.app.cli.ExtendedCliCommand;
import java.nio.file.Path;
import java.util.Map;

/**
 * Headless CLI dispatcher invoked by HeadlessCommandRunner for --mcp, --mcp-http,
 * --run-tool, --run-workflow, and --export-tool-schemas.
 */
public final class AgentCliDispatcher {
    private AgentCliDispatcher() {}

    public static void dispatch(ExtendedCliCommand cmd) throws Exception {
        AgentSession session = new AgentSession(Path.of("."));
        if (EditorGlobals.editor != null && EditorGlobals.editor.project != null) {
            session.setProject(EditorGlobals.editor.project);
        }
        switch (cmd.kind) {
            case MCP_STDIO -> {
                McpJsonRpcServer server = new McpJsonRpcServer(session);
                server.serveStdio(System.in, System.out);
            }
            case MCP_HTTP -> {
                int port = (cmd.targetPath == null || cmd.targetPath.isBlank()) ? 8765 : Integer.parseInt(cmd.targetPath);
                McpJsonRpcServer server = new McpJsonRpcServer(session);
                int bound = server.startLoopbackHttp(port);
                EditorGlobals.logInfo("RigFlow MCP HTTP server listening on http://127.0.0.1:" + bound + "/mcp");
                Thread.currentThread().join();
            }
            case RUN_TOOL -> {
                JsonValue args = (cmd.extraArg != null && !cmd.extraArg.isBlank())
                        ? new JsonReader().parse(cmd.extraArg)
                        : null;
                AgentToolResult res = AgentToolRegistry.invoke(session, cmd.targetPath, args);
                System.out.println(res.toJson());
                if (!res.ok()) {
                    throw new IllegalStateException("Tool failed: " + res.error());
                }
            }
            case RUN_WORKFLOW -> {
                var rep = WorkflowRecipeRunner.runFile(session, Path.of(cmd.targetPath), Map.of());
                System.out.println(rep.toJson());
                if (!rep.ok()) {
                    throw new IllegalStateException("Workflow failed: " + rep.name());
                }
            }
            case EXPORT_TOOL_SCHEMAS -> {
                Path dir = Path.of(cmd.targetPath == null || cmd.targetPath.isBlank() ? "rigflow-schemas" : cmd.targetPath);
                AgentToolRegistry.exportSchemaBundle(dir);
                EditorGlobals.logInfo("Exported LLM/MCP schemas (" + AgentToolRegistry.all().size() + " tools) to: " + dir);
            }
            default -> throw new IllegalArgumentException("Not an agent CLI command: " + cmd.kind);
        }
    }
}
