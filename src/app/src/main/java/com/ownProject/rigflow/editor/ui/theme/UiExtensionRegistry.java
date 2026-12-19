package com.ownProject.rigflow.editor.ui.theme;

import com.badlogic.gdx.scenes.scene2d.Actor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.Supplier;

/**
 * Lightweight, ordered extension registry enabling future features to plug into
 * the header bar, left tool rail, status bar, and welcome screen without editing core layout classes.
 */
public final class UiExtensionRegistry {
    public enum HeaderSlot {
        LEFT, CENTER, RIGHT
    }

    public enum ToolRailGroup {
        TRANSFORM, RIGGING, AXES, COMPENSATE, VIEWPORT, CUSTOM
    }

    public enum StatusBarSlot {
        LEFT, CENTER, RIGHT
    }

    public static final class SlotItem<S> {
        public final String id;
        public final S slot;
        public final int order;
        public final Supplier<Actor> factory;

        public SlotItem(String id, S slot, int order, Supplier<Actor> factory) {
            if (id == null || id.isBlank()) throw new IllegalArgumentException("id cannot be blank");
            if (slot == null) throw new IllegalArgumentException("slot cannot be null");
            if (factory == null) throw new IllegalArgumentException("factory cannot be null");
            this.id = id;
            this.slot = slot;
            this.order = order;
            this.factory = factory;
        }
    }

    public static final class WelcomeActionExtension {
        public final String id;
        public final String title;
        public final String subtitle;
        public final String iconName;
        public final int order;
        public final Runnable action;

        public WelcomeActionExtension(String id, String title, String subtitle, String iconName, int order, Runnable action) {
            if (id == null || id.isBlank()) throw new IllegalArgumentException("id cannot be blank");
            if (title == null) throw new IllegalArgumentException("title cannot be null");
            if (action == null) throw new IllegalArgumentException("action cannot be null");
            this.id = id;
            this.title = title;
            this.subtitle = subtitle == null ? "" : subtitle;
            this.iconName = iconName;
            this.order = order;
            this.action = action;
        }
    }

    private static final List<SlotItem<HeaderSlot>> HEADER_ITEMS = new ArrayList<>();
    private static final List<SlotItem<ToolRailGroup>> TOOL_RAIL_ITEMS = new ArrayList<>();
    private static final List<SlotItem<StatusBarSlot>> STATUS_BAR_ITEMS = new ArrayList<>();
    private static final List<WelcomeActionExtension> WELCOME_ACTIONS = new ArrayList<>();

    private UiExtensionRegistry() {
    }

    public static synchronized void registerHeaderItem(String id, HeaderSlot slot, int order, Supplier<Actor> factory) {
        unregisterFrom(HEADER_ITEMS, id);
        HEADER_ITEMS.add(new SlotItem<>(id, slot, order, factory));
    }

    public static synchronized void registerToolRailItem(String id, ToolRailGroup group, int order, Supplier<Actor> factory) {
        unregisterFrom(TOOL_RAIL_ITEMS, id);
        TOOL_RAIL_ITEMS.add(new SlotItem<>(id, group, order, factory));
    }

    public static synchronized void registerStatusBarItem(String id, StatusBarSlot slot, int order, Supplier<Actor> factory) {
        unregisterFrom(STATUS_BAR_ITEMS, id);
        STATUS_BAR_ITEMS.add(new SlotItem<>(id, slot, order, factory));
    }

    public static synchronized void registerWelcomeAction(WelcomeActionExtension ext) {
        if (ext == null) throw new IllegalArgumentException("ext cannot be null");
        WELCOME_ACTIONS.removeIf(e -> e.id.equals(ext.id));
        WELCOME_ACTIONS.add(ext);
    }

    public static synchronized List<SlotItem<HeaderSlot>> getHeaderItems(HeaderSlot slot) {
        return filterAndSort(HEADER_ITEMS, slot);
    }

    public static synchronized List<SlotItem<ToolRailGroup>> getToolRailItems(ToolRailGroup group) {
        return filterAndSort(TOOL_RAIL_ITEMS, group);
    }

    public static synchronized List<SlotItem<StatusBarSlot>> getStatusBarItems(StatusBarSlot slot) {
        return filterAndSort(STATUS_BAR_ITEMS, slot);
    }

    public static synchronized List<WelcomeActionExtension> getWelcomeActions() {
        List<WelcomeActionExtension> copy = new ArrayList<>(WELCOME_ACTIONS);
        copy.sort(Comparator.comparingInt((WelcomeActionExtension e) -> e.order).thenComparing(e -> e.id));
        return Collections.unmodifiableList(copy);
    }

    public static synchronized void unregister(String id) {
        unregisterFrom(HEADER_ITEMS, id);
        unregisterFrom(TOOL_RAIL_ITEMS, id);
        unregisterFrom(STATUS_BAR_ITEMS, id);
        WELCOME_ACTIONS.removeIf(e -> e.id.equals(id));
    }

    public static synchronized void clear() {
        HEADER_ITEMS.clear();
        TOOL_RAIL_ITEMS.clear();
        STATUS_BAR_ITEMS.clear();
        WELCOME_ACTIONS.clear();
    }

    private static <S> void unregisterFrom(List<SlotItem<S>> list, String id) {
        list.removeIf(item -> item.id.equals(id));
    }

    private static <S> List<SlotItem<S>> filterAndSort(List<SlotItem<S>> source, S slot) {
        List<SlotItem<S>> out = new ArrayList<>();
        for (SlotItem<S> item : source) {
            if (item.slot == slot) {
                out.add(item);
            }
        }
        out.sort(Comparator.comparingInt((SlotItem<S> item) -> item.order).thenComparing(item -> item.id));
        return Collections.unmodifiableList(out);
    }
}
