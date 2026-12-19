package com.ownProject.rigflow.editor.plugin;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ServiceLoader;
import java.util.stream.Stream;

/**
 * Discovers, loads, isolates, and unloads {@link RigFlowPlugin} instances.
 * Supports built-in registration, {@link ServiceLoader} discovery, and external
 * plugin JAR loading from a directory (for example {@code ~/.rigflow/plugins/*.jar})
 * with per-plugin error isolation and clean resource disposal.
 */
public final class PluginManager {
    public record LoadedPlugin(
            String id,
            String displayName,
            String version,
            String source,
            RigFlowPlugin instance,
            PluginContext context,
            URLClassLoader classLoader) {}

    public record PluginLoadReport(int loadedCount, int skippedCount, List<String> errors) {}

    private static final Map<String, LoadedPlugin> LOADED = new LinkedHashMap<>();

    private PluginManager() {
    }

    public static synchronized Path defaultPluginsDirectory() {
        String home = System.getProperty("user.home", ".");
        return Path.of(home, ".rigflow", "plugins");
    }

    /** Registers and loads an in-process or built-in plugin instance. */
    public static synchronized boolean registerBuiltIn(RigFlowPlugin plugin) {
        return loadSingle(Objects.requireNonNull(plugin, "plugin"), "built-in", null, null);
    }

    /** Discovers plugins via {@link ServiceLoader} on the provided class loader (or context loader). */
    public static synchronized PluginLoadReport discoverFromServiceLoader(ClassLoader loader) {
        ClassLoader effective = loader != null ? loader : Thread.currentThread().getContextClassLoader();
        int loaded = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();
        try {
            ServiceLoader<RigFlowPlugin> serviceLoader = ServiceLoader.load(RigFlowPlugin.class, effective);
            for (RigFlowPlugin plugin : serviceLoader) {
                if (plugin == null) {
                    skipped++;
                    continue;
                }
                if (loadSingle(plugin, "service-loader", null, errors)) {
                    loaded++;
                } else {
                    skipped++;
                }
            }
        } catch (Throwable ex) {
            errors.add("ServiceLoader discovery failed: " + ex.getMessage());
        }
        return new PluginLoadReport(loaded, skipped, Collections.unmodifiableList(errors));
    }

    /** Loads all {@code *.jar} plugins directly inside {@code pluginsDir} using isolated {@link URLClassLoader}s. */
    public static synchronized PluginLoadReport loadJarPlugins(Path pluginsDir) {
        if (pluginsDir == null || !Files.isDirectory(pluginsDir)) {
            return new PluginLoadReport(0, 0, List.of());
        }
        List<Path> jars = new ArrayList<>();
        try (Stream<Path> stream = Files.list(pluginsDir)) {
            stream.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().endsWith(".jar"))
                    .sorted()
                    .forEach(jars::add);
        } catch (IOException ex) {
            return new PluginLoadReport(0, 0, List.of("Failed to scan plugins directory: " + ex.getMessage()));
        }

        int loaded = 0;
        int skipped = 0;
        List<String> errors = new ArrayList<>();
        ClassLoader parent = PluginManager.class.getClassLoader();
        for (Path jar : jars) {
            URLClassLoader jarLoader = null;
            int loadedFromJar = 0;
            try {
                URL jarUrl = jar.toUri().toURL();
                jarLoader = new URLClassLoader(new URL[] { jarUrl }, parent);
                ServiceLoader<RigFlowPlugin> sl = ServiceLoader.load(RigFlowPlugin.class, jarLoader);
                for (RigFlowPlugin plugin : sl) {
                    if (plugin == null) {
                        continue;
                    }
                    if (loadSingle(plugin, "jar:" + jar.getFileName(), jarLoader, errors)) {
                        loaded++;
                        loadedFromJar++;
                    } else {
                        skipped++;
                    }
                }
                if (loadedFromJar == 0) {
                    closeQuietly(jarLoader);
                }
            } catch (Throwable ex) {
                errors.add("Plugin JAR " + jar.getFileName() + " failed: " + ex.getMessage());
                skipped++;
                if (loadedFromJar == 0) {
                    closeQuietly(jarLoader);
                }
            }
        }
        return new PluginLoadReport(loaded, skipped, Collections.unmodifiableList(errors));
    }

    public static synchronized boolean unloadPlugin(String id) {
        LoadedPlugin entry = LOADED.remove(id);
        if (entry == null) {
            return false;
        }
        disposeEntry(entry);
        return true;
    }

    public static synchronized void unloadAll() {
        List<LoadedPlugin> entries = new ArrayList<>(LOADED.values());
        LOADED.clear();
        for (int i = entries.size() - 1; i >= 0; i--) {
            disposeEntry(entries.get(i));
        }
    }

    public static synchronized List<LoadedPlugin> loadedPlugins() {
        return Collections.unmodifiableList(new ArrayList<>(LOADED.values()));
    }

    public static synchronized LoadedPlugin find(String id) {
        return LOADED.get(id);
    }

    private static boolean loadSingle(
            RigFlowPlugin plugin,
            String source,
            URLClassLoader jarLoader,
            List<String> errors) {
        String id;
        try {
            id = plugin.id();
        } catch (Throwable ex) {
            if (errors != null) errors.add("Plugin id() failed from " + source + ": " + ex.getMessage());
            return false;
        }
        if (id == null || id.isBlank() || LOADED.containsKey(id)) {
            return false;
        }
        PluginContext ctx = new PluginContext(id);
        try {
            plugin.onLoad(ctx);
            LoadedPlugin entry = new LoadedPlugin(
                    id,
                    safeText(plugin.displayName(), id),
                    safeText(plugin.version(), "0.0.0"),
                    source,
                    plugin,
                    ctx,
                    jarLoader);
            LOADED.put(id, entry);
            return true;
        } catch (Throwable ex) {
            ctx.disposeAll();
            if (errors != null) {
                errors.add("Plugin " + id + " (" + source + ") onLoad failed: " + ex.getMessage());
            }
            return false;
        }
    }

    private static void disposeEntry(LoadedPlugin entry) {
        try {
            entry.instance().onUnload();
        } catch (Throwable ignored) {
            // Keep shutdown resilient even if a plugin throws during unload.
        }
        entry.context().disposeAll();
        if (entry.classLoader() != null) {
            boolean sharedLoader = false;
            for (LoadedPlugin other : LOADED.values()) {
                if (other.classLoader() == entry.classLoader()) {
                    sharedLoader = true;
                    break;
                }
            }
            if (!sharedLoader) {
                closeQuietly(entry.classLoader());
            }
        }
    }

    private static void closeQuietly(URLClassLoader loader) {
        if (loader == null) {
            return;
        }
        try {
            loader.close();
        } catch (IOException ignored) {
        }
    }

    private static String safeText(String value, String fallback) {
        return (value == null || value.isBlank()) ? fallback : value;
    }
}
