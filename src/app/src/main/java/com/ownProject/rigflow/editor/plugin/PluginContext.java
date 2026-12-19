package com.ownProject.rigflow.editor.plugin;

import com.ownProject.rigflow.editor.agent.AgentTool;
import com.ownProject.rigflow.editor.agent.AgentToolRegistry;
import com.ownProject.rigflow.editor.ui.command.CommandRegistry;
import com.ownProject.rigflow.editor.ui.command.StudioCommand;
import com.ownProject.rigflow.editor.ui.inspector.InspectorSection;
import com.ownProject.rigflow.editor.ui.inspector.InspectorSectionRegistry;
import com.ownProject.rigflow.editor.ui.pane.ViewRegistry;
import com.ownProject.rigflow.editor.ui.pane.WorkspaceViewDescriptor;
import com.ownProject.rigflow.editor.ui.studio.StudioEvent;
import com.ownProject.rigflow.editor.ui.studio.StudioEventBus;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Scoped registration facade passed to {@link RigFlowPlugin#onLoad(PluginContext)}.
 * Tracks every registered contribution so unloading a plugin cleanly removes
 * all views, inspector sections, commands, agent tools, and event subscriptions.
 */
public final class PluginContext {
    private final String pluginId;
    private final List<Runnable> cleanupTasks = new ArrayList<>();

    public PluginContext(String pluginId) {
        this.pluginId = Objects.requireNonNull(pluginId, "pluginId");
    }

    public String pluginId() {
        return this.pluginId;
    }

    public void registerView(WorkspaceViewDescriptor descriptor) {
        Objects.requireNonNull(descriptor, "descriptor");
        ViewRegistry.registerDynamicView(descriptor);
        this.cleanupTasks.add(() -> ViewRegistry.unregisterDynamicView(descriptor.id()));
    }

    public void registerInspectorSection(InspectorSection section) {
        Objects.requireNonNull(section, "section");
        InspectorSectionRegistry.register(section);
        this.cleanupTasks.add(() -> InspectorSectionRegistry.unregister(section.id()));
    }

    public void registerCommand(StudioCommand command) {
        Objects.requireNonNull(command, "command");
        CommandRegistry.register(command);
        this.cleanupTasks.add(() -> CommandRegistry.unregister(command.id()));
    }

    public void registerAgentTool(AgentTool tool) {
        Objects.requireNonNull(tool, "tool");
        AgentToolRegistry.register(tool);
        this.cleanupTasks.add(() -> AgentToolRegistry.unregister(tool.name()));
    }

    public void registerAiProvider(com.ownProject.rigflow.editor.live.AiInferenceProvider provider) {
        Objects.requireNonNull(provider, "provider");
        com.ownProject.rigflow.editor.live.AiInferenceRegistry.register(provider);
        this.cleanupTasks.add(() -> com.ownProject.rigflow.editor.live.AiInferenceRegistry.unregister(provider.id()));
    }

    public <T extends StudioEvent> StudioEventBus.Subscription subscribeEvent(
            Class<T> eventType, Consumer<T> listener) {
        StudioEventBus.Subscription sub = StudioEventBus.subscribe(eventType, listener);
        this.cleanupTasks.add(sub::close);
        return sub;
    }

    /** Removes every contribution registered through this context in reverse order. */
    void disposeAll() {
        for (int i = this.cleanupTasks.size() - 1; i >= 0; i--) {
            try {
                this.cleanupTasks.get(i).run();
            } catch (Throwable ignored) {
                // Keep cleanup resilient across faulty plugins.
            }
        }
        this.cleanupTasks.clear();
    }
}
