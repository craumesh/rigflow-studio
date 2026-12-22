package org.rigflow.editor.agent;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import org.rigflow.editor.app.StudioAsync;
import org.rigflow.editor.validation.RigIssue;
import org.rigflow.editor.validation.RigValidator;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Pure-Java Model Context Protocol (MCP) JSON-RPC 2.0 server (java.base only — zero jdk.httpserver).
 * Supports both stdio transport (newline-delimited or Content-Length framed) and an optional
 * loopback-only HTTP/1.1 server bound strictly to 127.0.0.1 (stopped by default).
 */
public final class McpJsonRpcServer {
    public static final String PROTOCOL_VERSION = "2025-03-26";
    public static final String SERVER_NAME = "rigflow-mcp";
    public static final String SERVER_VERSION = "1.0.0";

    private final AgentSession session;
    private final AtomicBoolean httpRunning = new AtomicBoolean(false);
    private volatile ServerSocket httpSocket;
    private volatile int httpPort;

    public McpJsonRpcServer(AgentSession session) {
        this.session = session != null ? session : new AgentSession(null);
    }

    public AgentSession session() {
        return this.session;
    }

    public boolean isHttpRunning() {
        return this.httpRunning.get();
    }

    public int httpPort() {
        return this.httpPort;
    }

    /** Handles a single JSON-RPC 2.0 request string; returns null for notifications with no id. */
    public String handleMessage(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            return null;
        }
        JsonValue req;
        try {
            req = new JsonReader().parse(rawJson);
        } catch (Throwable ex) {
            return errorResponse("null", -32700, "Parse error: " + ex.getMessage());
        }
        if (req == null || !req.isObject()) {
            return errorResponse("null", -32600, "Invalid Request");
        }
        String method = req.getString("method", "");
        String idJson = req.has("id") ? formatId(req.get("id")) : null;
        JsonValue params = req.get("params");

        // Notifications carry no response
        if (idJson == null || method.startsWith("notifications/")) {
            return null;
        }

        return switch (method) {
            case "initialize" -> okResponse(idJson,
                    "{\"protocolVersion\":\"" + PROTOCOL_VERSION + "\""
                            + ",\"capabilities\":{\"tools\":{\"listChanged\":false},\"resources\":{\"subscribe\":false,\"listChanged\":false}}"
                            + ",\"serverInfo\":{\"name\":\"" + SERVER_NAME + "\",\"version\":\"" + SERVER_VERSION + "\"}}");
            case "ping" -> okResponse(idJson, "{}");
            case "tools/list" -> okResponse(idJson, AgentToolRegistry.exportMcpToolsListJson());
            case "tools/call" -> handleToolCall(idJson, params);
            case "resources/list" -> okResponse(idJson,
                    "{\"resources\":["
                            + "{\"uri\":\"rigflow://project/state\",\"name\":\"Active Project State\",\"mimeType\":\"application/json\"},"
                            + "{\"uri\":\"rigflow://rig/validation\",\"name\":\"Rig Validation Report\",\"mimeType\":\"application/json\"},"
                            + "{\"uri\":\"rigflow://tools/catalog\",\"name\":\"Tool Catalog\",\"mimeType\":\"application/json\"}"
                            + "]}");
            case "resources/read" -> handleResourceRead(idJson, params);
            default -> errorResponse(idJson, -32601, "Method not found: " + method);
        };
    }

    private String handleToolCall(String idJson, JsonValue params) {
        if (params == null || !params.has("name")) {
            return errorResponse(idJson, -32602, "Missing tool name");
        }
        String name = params.getString("name", "");
        JsonValue args = params.get("arguments");
        AgentToolResult res = AgentToolRegistry.invoke(this.session, name, args);
        String payload = "{\"content\":[{\"type\":\"text\",\"text\":\""
                + AgentToolResult.escape(res.toJson())
                + "\"}],\"isError\":" + (!res.ok()) + "}";
        return okResponse(idJson, payload);
    }

    private String handleResourceRead(String idJson, JsonValue params) {
        String uri = params != null ? params.getString("uri", "") : "";
        String content;
        try {
            content = AgentToolRegistry.onModelThread(() -> switch (uri) {
                case "rigflow://project/state" -> this.session.inspectStateJson();
                case "rigflow://rig/validation" -> {
                    List<RigIssue> issues = RigValidator.validate(this.session.ensureActiveSkeleton(null));
                    yield "{\"issueCount\":" + issues.size() + "}";
                }
                case "rigflow://tools/catalog" -> AgentToolRegistry.exportMcpToolsListJson();
                default -> null;
            });
        } catch (Exception ex) {
            return errorResponse(idJson, -32603, "Internal error: " + ex.getMessage());
        }
        if (content == null) {
            return errorResponse(idJson, -32002, "Resource not found: " + uri);
        }
        return okResponse(idJson,
                "{\"contents\":[{\"uri\":\"" + AgentToolResult.escape(uri)
                        + "\",\"mimeType\":\"application/json\",\"text\":\""
                        + AgentToolResult.escape(content) + "\"}]}");
    }

    /** Runs stdio MCP loop supporting BOTH newline-delimited JSON and Content-Length framed messages. */
    public void serveStdio(InputStream rawIn, OutputStream rawOut) throws IOException {
        BufferedInputStream in = new BufferedInputStream(rawIn);
        BufferedOutputStream out = new BufferedOutputStream(rawOut);
        while (true) {
            String firstLine = readLineAscii(in);
            if (firstLine == null) {
                break;
            }
            String trimmed = firstLine.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String jsonMessage;
            boolean framed;
            if (trimmed.toLowerCase().startsWith("content-length:")) {
                framed = true;
                int len = Integer.parseInt(trimmed.substring("content-length:".length()).trim());
                while (true) {
                    String hdr = readLineAscii(in);
                    if (hdr == null || hdr.trim().isEmpty()) break;
                }
                byte[] body = in.readNBytes(len);
                jsonMessage = new String(body, StandardCharsets.UTF_8);
            } else {
                framed = false;
                jsonMessage = trimmed;
            }
            String response = handleMessage(jsonMessage);
            if (response != null) {
                byte[] respBytes = response.getBytes(StandardCharsets.UTF_8);
                if (framed) {
                    String hdr = "Content-Length: " + respBytes.length + "\r\n\r\n";
                    out.write(hdr.getBytes(StandardCharsets.US_ASCII));
                    out.write(respBytes);
                } else {
                    out.write(respBytes);
                    out.write('\n');
                }
                out.flush();
            }
        }
    }

    /** Starts an optional loopback-only (127.0.0.1) HTTP/1.1 JSON-RPC endpoint (use port 0 for ephemeral). */
    public synchronized int startLoopbackHttp(int port) throws IOException {
        stopHttp();
        ServerSocket ss = new ServerSocket(Math.max(0, port), 16, InetAddress.getByName("127.0.0.1"));
        this.httpSocket = ss;
        this.httpPort = ss.getLocalPort();
        this.httpRunning.set(true);
        StudioAsync.runAsync(() -> acceptLoop(ss));
        return this.httpPort;
    }

    public synchronized void stopHttp() {
        this.httpRunning.set(false);
        ServerSocket ss = this.httpSocket;
        this.httpSocket = null;
        this.httpPort = 0;
        if (ss != null && !ss.isClosed()) {
            try {
                ss.close();
            } catch (IOException ignored) {
                // closing
            }
        }
    }

    private void acceptLoop(ServerSocket ss) {
        while (this.httpRunning.get() && !ss.isClosed()) {
            try (Socket client = ss.accept()) {
                handleHttpClient(client);
            } catch (IOException ignored) {
                if (!this.httpRunning.get() || ss.isClosed()) break;
            }
        }
    }

    private void handleHttpClient(Socket client) throws IOException {
        client.setSoTimeout(5000);
        BufferedInputStream in = new BufferedInputStream(client.getInputStream());
        OutputStream out = client.getOutputStream();
        String requestLine = readLineAscii(in);
        if (requestLine == null || requestLine.isBlank()) return;
        String[] parts = requestLine.trim().split(" ");
        String method = parts.length > 0 ? parts[0] : "GET";
        String path = parts.length > 1 ? parts[1] : "/";

        int contentLength = 0;
        while (true) {
            String line = readLineAscii(in);
            if (line == null || line.trim().isEmpty()) break;
            if (line.toLowerCase().startsWith("content-length:")) {
                contentLength = Integer.parseInt(line.substring("content-length:".length()).trim());
            }
        }

        if ("GET".equalsIgnoreCase(method) && "/health".equals(path)) {
            writeHttpResponse(out, 200, "{\"status\":\"ok\",\"server\":\"" + SERVER_NAME
                    + "\",\"tools\":" + AgentToolRegistry.all().size() + "}");
            return;
        }
        if ("POST".equalsIgnoreCase(method) && "/mcp".equals(path)) {
            byte[] body = contentLength > 0 ? in.readNBytes(contentLength) : new byte[0];
            String resp = handleMessage(new String(body, StandardCharsets.UTF_8));
            if (resp == null) {
                writeHttpResponse(out, 202, "{}");
            } else {
                writeHttpResponse(out, 200, resp);
            }
            return;
        }
        writeHttpResponse(out, 404, "{\"error\":\"Not found\"}");
    }

    private static void writeHttpResponse(OutputStream out, int code, String jsonBody) throws IOException {
        byte[] body = jsonBody.getBytes(StandardCharsets.UTF_8);
        String reason = switch (code) {
            case 200 -> "OK";
            case 202 -> "Accepted";
            case 404 -> "Not Found";
            default -> "Error";
        };
        String headers = "HTTP/1.1 " + code + " " + reason + "\r\n"
                + "Content-Type: application/json; charset=utf-8\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Connection: close\r\n\r\n";
        out.write(headers.getBytes(StandardCharsets.US_ASCII));
        out.write(body);
        out.flush();
    }

    private static String readLineAscii(InputStream in) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream(128);
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (b != '\r') buf.write(b);
        }
        if (b == -1 && buf.size() == 0) return null;
        return buf.toString(StandardCharsets.UTF_8);
    }

    private static String formatId(JsonValue id) {
        if (id.isNumber()) return id.asString();
        if (id.isString()) return "\"" + AgentToolResult.escape(id.asString()) + "\"";
        return id.toJson(JsonWriter.OutputType.json);
    }

    private static String okResponse(String idJson, String resultJson) {
        return "{\"jsonrpc\":\"2.0\",\"id\":" + idJson + ",\"result\":" + resultJson + "}";
    }

    private static String errorResponse(String idJson, int code, String msg) {
        return "{\"jsonrpc\":\"2.0\",\"id\":" + idJson + ",\"error\":{\"code\":" + code
                + ",\"message\":\"" + AgentToolResult.escape(msg) + "\"}}";
    }
}
