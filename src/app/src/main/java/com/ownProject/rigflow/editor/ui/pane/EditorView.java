package com.ownProject.rigflow.editor.ui.pane;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.hotkey.HotkeyCategory;

/**
 * Declarative descriptor for every dockable RigFlow workspace view.
 */
public enum EditorView {
    editor("Editor", WorkspaceMode.BOTH, HotkeyCategory.editor),
    skins("Skins", WorkspaceMode.BOTH, HotkeyCategory.skeleton),
    slotColor("Slot Color", WorkspaceMode.BOTH, HotkeyCategory.skeleton),
    weights("Weights", WorkspaceMode.BOTH, HotkeyCategory.skeleton),
    meshTools("Mesh Tools", WorkspaceMode.BOTH, HotkeyCategory.skeleton),
    animations("Animations", WorkspaceMode.ANIMATE, HotkeyCategory.animating),
    playback("Playback", WorkspaceMode.ANIMATE, HotkeyCategory.animating),
    dopesheet("Dopesheet", WorkspaceMode.ANIMATE, HotkeyCategory.animating),
    graph("Graph", WorkspaceMode.ANIMATE, HotkeyCategory.animating),
    ghosting("Ghosting", WorkspaceMode.ANIMATE, HotkeyCategory.animating),
    timeline("Timeline", WorkspaceMode.ANIMATE, HotkeyCategory.animating),
    tree("Tree", WorkspaceMode.BOTH, HotkeyCategory.tools),
    inspector("Inspector", WorkspaceMode.BOTH, HotkeyCategory.tools),
    outline("Outline", WorkspaceMode.BOTH, HotkeyCategory.tools),
    metrics("Metrics", WorkspaceMode.BOTH, HotkeyCategory.tools),
    preview("Preview", WorkspaceMode.BOTH, HotkeyCategory.tools),
    audio("Audio", WorkspaceMode.ANIMATE, HotkeyCategory.tools);

    public static final EditorView[] allViews = EditorView.values();

    public final String itemName;
    public final WorkspaceMode mode;
    public final int contextFlags;

    public final HotkeyCategory hotkeyCategory;
    public Actor actor;

    private EditorView(String itemName, WorkspaceMode mode, HotkeyCategory hotkeyCategory) {
        this.itemName = itemName;
        this.mode = mode;
        this.contextFlags = mode.contextFlag;
        this.hotkeyCategory = hotkeyCategory;

    }

    public final EditorPane getPane() {
        return this.actor == null ? null : (EditorPane)this.actor.getParent();
    }

    @Override
    public final String toString() {
        return EditorGlobals.localizeName(this.itemName);
    }

    public final boolean isShown() {
        EditorPane pane = this.getPane();
        if (pane == null) {
            return false;
        }
        return !pane.minimized && !pane.locked;
    }

    public static EditorView findByName(String name) {
        return ViewRegistry.findByName(name);
    }

    public static Array<EditorView> viewsForCurrentMode() {
        return ViewRegistry.viewsForMode(EditorGlobals.editor.animateMode);
    }
}
