package com.ownProject.rigflow.editor.ui.studio;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Lightweight, thread-safe publish/subscribe bus for {@link StudioEvent} notifications.
 */
public final class StudioEventBus {
    private static final List<Entry<?>> LISTENERS = new CopyOnWriteArrayList<>();

    private record Entry<T extends StudioEvent>(Class<T> eventType, Consumer<T> listener) {
        @SuppressWarnings("unchecked")
        void dispatch(StudioEvent event) {
            if (this.eventType.isInstance(event)) {
                this.listener.accept((T)event);
            }
        }
    }

    public interface Subscription extends AutoCloseable {
        @Override
        void close();
    }

    private StudioEventBus() {
    }

    public static <T extends StudioEvent> Subscription subscribe(Class<T> eventType, Consumer<T> listener) {
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(listener, "listener");
        Entry<T> entry = new Entry<>(eventType, listener);
        LISTENERS.add(entry);
        return () -> LISTENERS.remove(entry);
    }

    public static void publish(StudioEvent event) {
        if (event == null || LISTENERS.isEmpty()) {
            return;
        }
        for (Entry<?> entry : LISTENERS) {
            entry.dispatch(event);
        }
    }

    public static void clear() {
        LISTENERS.clear();
    }
}
