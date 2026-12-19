package com.ownProject.rigflow.editor.images;

import com.ownProject.rigflow.editor.app.StudioAsync;
import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Virtual-thread-backed live folder hot-reload watcher ({@link WatchService}) with event
 * debouncing so rapid multi-step exports from external paint apps trigger a single clean refresh.
 */
public final class AssetFolderWatcher implements AutoCloseable {
    private final long debounceMs;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private final Map<Path, WatchKey> registered = new LinkedHashMap<>();
    private final List<Consumer<List<Path>>> listeners = new ArrayList<>();
    private WatchService watchService;
    private volatile boolean enabled = true;

    public AssetFolderWatcher() {
        this(150L);
    }

    public AssetFolderWatcher(long debounceMs) {
        this.debounceMs = Math.max(10L, debounceMs);
    }

    public synchronized void watchDirectory(Path directory) throws IOException {
        if (directory == null) {
            return;
        }
        Path normalized = directory.toAbsolutePath().normalize();
        if (this.registered.containsKey(normalized)) {
            return;
        }
        if (this.watchService == null) {
            this.watchService = FileSystems.getDefault().newWatchService();
        }
        WatchKey key = normalized.register(
                this.watchService,
                StandardWatchEventKinds.ENTRY_CREATE,
                StandardWatchEventKinds.ENTRY_MODIFY,
                StandardWatchEventKinds.ENTRY_DELETE);
        this.registered.put(normalized, key);
        if (this.running.compareAndSet(false, true)) {
            StudioAsync.runAsync(this::eventLoop);
        }
    }

    public synchronized void unwatchDirectory(Path directory) {
        if (directory == null) {
            return;
        }
        Path normalized = directory.toAbsolutePath().normalize();
        WatchKey key = this.registered.remove(normalized);
        if (key != null) {
            key.cancel();
        }
    }

    public synchronized boolean isWatching(Path directory) {
        if (directory == null) {
            return false;
        }
        return this.registered.containsKey(directory.toAbsolutePath().normalize());
    }

    public synchronized boolean isRunning() {
        return this.running.get();
    }

    public boolean isEnabled() {
        return this.enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public synchronized void addListener(Consumer<List<Path>> listener) {
        if (listener != null && !this.listeners.contains(listener)) {
            this.listeners.add(listener);
        }
    }

    public synchronized void removeListener(Consumer<List<Path>> listener) {
        this.listeners.remove(listener);
    }

    private void eventLoop() {
        Set<Path> pending = new LinkedHashSet<>();
        long deadlineMs = 0L;
        try {
            while (this.running.get()) {
                WatchService ws;
                synchronized (this) {
                    ws = this.watchService;
                }
                if (ws == null) {
                    break;
                }
                long pollMs = pending.isEmpty() ? 250L : Math.max(5L, deadlineMs - System.currentTimeMillis());
                WatchKey key = ws.poll(pollMs, TimeUnit.MILLISECONDS);
                if (key != null) {
                    Path dir = (Path) key.watchable();
                    for (WatchEvent<?> event : key.pollEvents()) {
                        if (event.kind() == StandardWatchEventKinds.OVERFLOW) {
                            continue;
                        }
                        @SuppressWarnings("unchecked")
                        WatchEvent<Path> pathEvent = (WatchEvent<Path>) event;
                        Path changed = dir.resolve(pathEvent.context()).normalize();
                        if (this.enabled) {
                            pending.add(changed);
                            deadlineMs = System.currentTimeMillis() + this.debounceMs;
                        }
                    }
                    key.reset();
                }
                if (!pending.isEmpty() && System.currentTimeMillis() >= deadlineMs) {
                    List<Path> batch = new ArrayList<>(pending);
                    pending.clear();
                    dispatch(batch);
                }
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } catch (Exception ignored) {
            // Closed cleanly via stop/close.
        } finally {
            this.running.set(false);
        }
    }

    private void dispatch(List<Path> batch) {
        List<Consumer<List<Path>>> snapshot;
        synchronized (this) {
            snapshot = new ArrayList<>(this.listeners);
        }
        for (Consumer<List<Path>> listener : snapshot) {
            listener.accept(batch);
        }
    }

    @Override
    public synchronized void close() {
        this.running.set(false);
        for (WatchKey key : this.registered.values()) {
            key.cancel();
        }
        this.registered.clear();
        if (this.watchService != null) {
            try {
                this.watchService.close();
            } catch (IOException ignored) {
            }
            this.watchService = null;
        }
    }
}
