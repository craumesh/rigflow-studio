package org.rigflow.editor.ui.pane;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.utils.Array;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Lookup, mode filtering, and startup actor binding for {@link EditorView},
 * plus dynamic runtime extensibility for custom workspace views and modes.
 */
public final class ViewRegistry {
    private static final HashMap<String, EditorView> BY_NAME = new HashMap<String, EditorView>(32);

    private static final Array<EditorView> SETUP_VIEWS = new Array<>(16);
    private static final Array<EditorView> ANIMATE_VIEWS = new Array<>(16);

    private static final Map<String, WorkspaceModeDescriptor> MODES_BY_ID = new ConcurrentHashMap<>();
    private static final CopyOnWriteArrayList<WorkspaceModeDescriptor> ORDERED_MODES = new CopyOnWriteArrayList<>();

    private static final Map<String, WorkspaceViewDescriptor> DYNAMIC_VIEWS_BY_ID = new ConcurrentHashMap<>();
    private static final CopyOnWriteArrayList<WorkspaceViewDescriptor> ORDERED_DYNAMIC_VIEWS = new CopyOnWriteArrayList<>();
    private static final Map<String, Actor> DYNAMIC_ACTORS = new ConcurrentHashMap<>();

    static {
        for (EditorView view : EditorView.values()) {
            BY_NAME.put(view.itemName.toLowerCase(Locale.ROOT), view);

            if (view.mode.isAvailableIn(false)) {
                SETUP_VIEWS.add(view);
            }
            if (view.mode.isAvailableIn(true)) {
                ANIMATE_VIEWS.add(view);
            }
        }
        registerModeInternal(WorkspaceModeDescriptor.SETUP);
        registerModeInternal(WorkspaceModeDescriptor.ANIMATE);
        registerModeInternal(WorkspaceModeDescriptor.BOTH);
    }

    private ViewRegistry() {
    }

    private static void registerModeInternal(WorkspaceModeDescriptor descriptor) {
        String key = descriptor.id().toLowerCase(Locale.ROOT);
        ORDERED_MODES.removeIf(m -> m.id().equalsIgnoreCase(descriptor.id()));
        MODES_BY_ID.put(key, descriptor);
        ORDERED_MODES.add(descriptor);
    }

    public static <T extends Actor> T bind(EditorView view, T actor) {
        if (view == null || actor == null) {
            throw new IllegalArgumentException("Both view and actor must be non-null.");
        }
        view.actor = actor;
        return actor;
    }

    public static void validateAllBound() {
        for (EditorView view : EditorView.values()) {
            if (view.actor == null) {
                throw new IllegalStateException("Workspace view is not bound to an actor: " + view.itemName);
            }
        }
    }

    public static EditorView findByName(String name) {
        if (name == null) {
            throw new RuntimeException("View not found: null");
        }
        EditorView found = BY_NAME.get(name.toLowerCase(Locale.ROOT));
        if (found == null) {
            throw new RuntimeException("View not found: " + name);
        }
        return found;
    }

    public static Array<EditorView> viewsForMode(boolean animateMode) {
        return animateMode ? ANIMATE_VIEWS : SETUP_VIEWS;
    }

    public static void registerMode(WorkspaceModeDescriptor descriptor) {
        if (descriptor == null) {
            throw new IllegalArgumentException("WorkspaceModeDescriptor must not be null.");
        }
        registerModeInternal(descriptor);
    }

    public static boolean unregisterMode(String id) {
        if (id == null || id.isBlank()) {
            return false;
        }
        WorkspaceModeDescriptor existing = findMode(id);
        if (existing == null || existing.isBuiltIn()) {
            return false;
        }
        MODES_BY_ID.remove(id.trim().toLowerCase(Locale.ROOT));
        return ORDERED_MODES.removeIf(m -> m.id().equalsIgnoreCase(id.trim()));
    }

    public static WorkspaceModeDescriptor findMode(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        return MODES_BY_ID.get(id.trim().toLowerCase(Locale.ROOT));
    }

    public static List<WorkspaceModeDescriptor> allModes() {
        return List.copyOf(ORDERED_MODES);
    }

    public static void registerDynamicView(WorkspaceViewDescriptor descriptor) {
        if (descriptor == null) {
            throw new IllegalArgumentException("WorkspaceViewDescriptor must not be null.");
        }
        unregisterDynamicView(descriptor.id());
        DYNAMIC_VIEWS_BY_ID.put(descriptor.normalizedKey(), descriptor);
        ORDERED_DYNAMIC_VIEWS.add(descriptor);
    }

    public static boolean unregisterDynamicView(String id) {
        if (id == null || id.isBlank()) {
            return false;
        }
        String key = id.trim().toLowerCase(Locale.ROOT);
        DYNAMIC_VIEWS_BY_ID.remove(key);
        DYNAMIC_ACTORS.remove(key);
        return ORDERED_DYNAMIC_VIEWS.removeIf(v -> v.id().equalsIgnoreCase(id.trim()));
    }

    public static void clearDynamicViews() {
        DYNAMIC_VIEWS_BY_ID.clear();
        DYNAMIC_ACTORS.clear();
        ORDERED_DYNAMIC_VIEWS.clear();
    }

    /**
     * The panel of a dynamic view. Like the built-in views there is one, which keeps its state while it is closed
     * and moves between the layouts of the two modes.
     */
    public static Actor dynamicActor(WorkspaceViewDescriptor descriptor) {
        Actor actor = DYNAMIC_ACTORS.get(descriptor.normalizedKey());
        if (actor == null) {
            actor = descriptor.actorFactory().get();
            if (actor != null) DYNAMIC_ACTORS.put(descriptor.normalizedKey(), actor);
        }
        return actor;
    }

    public static boolean exists(String name) {
        return name != null && (BY_NAME.containsKey(name.toLowerCase(Locale.ROOT)) || findDynamicView(name) != null);
    }

    /** The built-in view of that name, or null for a dynamic view. */
    public static EditorView findBuiltIn(String name) {
        return findDynamicView(name) != null ? null : findByName(name);
    }

    public static WorkspaceViewDescriptor findDynamicView(String idOrName) {
        if (idOrName == null || idOrName.isBlank()) {
            return null;
        }
        String key = idOrName.trim().toLowerCase(Locale.ROOT);
        WorkspaceViewDescriptor byId = DYNAMIC_VIEWS_BY_ID.get(key);
        if (byId != null) {
            return byId;
        }
        for (WorkspaceViewDescriptor desc : ORDERED_DYNAMIC_VIEWS) {
            if (desc.displayName().equalsIgnoreCase(idOrName.trim())) {
                return desc;
            }
        }
        return null;
    }

    public static List<WorkspaceViewDescriptor> allDynamicViews() {
        return List.copyOf(ORDERED_DYNAMIC_VIEWS);
    }

    public static List<WorkspaceViewDescriptor> dynamicViewsForMode(String modeId) {
        List<WorkspaceViewDescriptor> out = new ArrayList<>();
        for (WorkspaceViewDescriptor desc : ORDERED_DYNAMIC_VIEWS) {
            if (desc.isAvailableInMode(modeId)) {
                out.add(desc);
            }
        }
        return List.copyOf(out);
    }

    public static WorkspaceViewDescriptor fromEditorView(EditorView view) {
        if (view == null) {
            return null;
        }
        String modeId = view.mode == WorkspaceMode.ANIMATE
                ? WorkspaceModeDescriptor.ANIMATE.id()
                : WorkspaceModeDescriptor.BOTH.id();
        return new WorkspaceViewDescriptor(
                view.name(),
                view.itemName,
                modeId,
                view.hotkeyCategory,
                () -> view.actor);
    }

    public static WorkspaceViewDescriptor findDescriptor(String idOrName) {
        if (idOrName == null || idOrName.isBlank()) {
            return null;
        }
        EditorView builtIn = BY_NAME.get(idOrName.trim().toLowerCase(Locale.ROOT));
        if (builtIn == null) {
            for (EditorView v : EditorView.values()) {
                if (v.name().equalsIgnoreCase(idOrName.trim())) {
                    builtIn = v;
                    break;
                }
            }
        }
        if (builtIn != null) {
            return fromEditorView(builtIn);
        }
        return findDynamicView(idOrName);
    }

    public static List<WorkspaceViewDescriptor> viewsForModeId(String modeId) {
        List<WorkspaceViewDescriptor> out = new ArrayList<>();
        for (EditorView view : EditorView.values()) {
            WorkspaceViewDescriptor desc = fromEditorView(view);
            if (desc.isAvailableInMode(modeId)) {
                out.add(desc);
            }
        }
        out.addAll(dynamicViewsForMode(modeId));
        return List.copyOf(out);
    }
}
