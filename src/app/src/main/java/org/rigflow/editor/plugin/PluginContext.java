package org.rigflow.editor.plugin;

import org.rigflow.editor.agent.AgentTool;
import org.rigflow.editor.agent.AgentToolRegistry;
import org.rigflow.editor.ui.command.CommandRegistry;
import org.rigflow.editor.ui.command.StudioCommand;
import org.rigflow.editor.ui.inspector.InspectorSection;
import org.rigflow.editor.ui.inspector.InspectorSectionRegistry;
import org.rigflow.editor.ui.pane.ViewRegistry;
import org.rigflow.editor.ui.pane.WorkspaceViewDescriptor;
import org.rigflow.editor.ui.studio.StudioEvent;
import org.rigflow.editor.ui.studio.StudioEventBus;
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

    public void registerAiProvider(org.rigflow.editor.live.AiInferenceProvider provider) {
        Objects.requireNonNull(provider, "provider");
        org.rigflow.editor.live.AiInferenceRegistry.register(provider);
        this.cleanupTasks.add(() -> org.rigflow.editor.live.AiInferenceRegistry.unregister(provider.id()));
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
