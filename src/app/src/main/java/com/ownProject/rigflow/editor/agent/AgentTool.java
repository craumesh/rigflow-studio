package com.ownProject.rigflow.editor.agent;

import com.badlogic.gdx.utils.JsonValue;

/**
 * Contract for a single LLM / MCP automation tool exposed by RigFlow.
 */
public interface AgentTool {
    String name();

    String category();

    String description();

    String inputSchemaJson();

    boolean readOnly();

    AgentToolResult execute(AgentSession session, JsonValue args) throws Exception;
}
