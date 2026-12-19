package com.ownProject.rigflow.editor.plugin;

/**
 * Service-provider contract for built-in and external RigFlow plugins.
 * Implementations can register custom workspace views, inspector sections,
 * command palette actions, LLM agent tools, and event bus listeners.
 */
public interface RigFlowPlugin {
    /** Stable unique identifier (for example, {@code com.example.myplugin}). */
    String id();

    /** Human-readable name displayed in Studio menus and diagnostics. */
    String displayName();

    /** Semantic version string. */
    String version();

    /** Called when the plugin is activated by {@link PluginManager}. */
    void onLoad(PluginContext context);

    /** Called when the plugin is deactivated or RigFlow shuts down. */
    default void onUnload() {
    }
}
