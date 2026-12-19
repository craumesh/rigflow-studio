package com.ownProject.rigflow.editor.agent;

import java.util.List;

/**
 * Structured deterministic outcome returned by every RigFlow LLM/MCP automation tool.
 */
public record AgentToolResult(
        boolean ok,
        String dataJson,
        List<String> warnings,
        List<String> artifacts,
        String error) {

    public AgentToolResult {
        dataJson = (dataJson == null || dataJson.isBlank()) ? "{}" : dataJson;
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
        artifacts = artifacts == null ? List.of() : List.copyOf(artifacts);
        error = error == null ? "" : error;
    }

    public static AgentToolResult success(String dataJson) {
        return new AgentToolResult(true, dataJson, List.of(), List.of(), "");
    }

    public static AgentToolResult success(String dataJson, List<String> warnings, List<String> artifacts) {
        return new AgentToolResult(true, dataJson, warnings, artifacts, "");
    }

    public static AgentToolResult failure(String error) {
        return new AgentToolResult(false, "{}", List.of(), List.of(), error == null ? "Unknown error" : error);
    }

    public String toJson() {
        StringBuilder sb = new StringBuilder(256);
        sb.append("{\"ok\":").append(this.ok)
                .append(",\"data\":").append(this.dataJson)
                .append(",\"warnings\":[");
        for (int i = 0; i < this.warnings.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append('"').append(escape(this.warnings.get(i))).append('"');
        }
        sb.append("],\"artifacts\":[");
        for (int i = 0; i < this.artifacts.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append('"').append(escape(this.artifacts.get(i))).append('"');
        }
        sb.append("],\"error\":\"").append(escape(this.error)).append("\"}");
        return sb.toString();
    }

    public static String escape(String s) {
        if (s == null) return "";
        StringBuilder out = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\' -> out.append("\\\\");
                case '"' -> out.append("\\\"");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.toString();
    }
}
