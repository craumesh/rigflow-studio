package com.ownProject.rigflow.editor.ui.pane;

import com.badlogic.gdx.utils.Pools;

/** Registers the pools of the pane events (one of them is package-private); see {@code EditorPools}. */
public final class PaneEventPools {
    private PaneEventPools() {
    }

    public static void register() {
        Pools.set(PaneEvent::new);
        Pools.set(PaneDropEvent::new);
    }
}
