package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Pools;
import com.ownProject.rigflow.editor.playback.PlaybackViewportBounds;
import com.ownProject.rigflow.editor.model.SkeletonSlotLookup;
import com.ownProject.rigflow.editor.ui.pane.PaneEventPools;

/**
 * Registers the pools of the editor's own classes that go through {@link Pools}.
 * <p>
 * libGDX 1.14 registers only its own classes. For any other class {@code Pools.get/obtain} falls back to a
 * reflection pool and logs a warning (or throws with {@link Pools#THROW_ON_REFLECTION_POOL_CREATION}, which the
 * GUI tests turn on to catch a class missing here).
 */
public final class EditorPools {
    private static boolean registered;

    private EditorPools() {
    }

    public static synchronized void register() {
        if (registered) return;
        registered = true;
        Pools.set(Vector2::new);
        Pools.set(PlaybackViewportBounds::new);
        // SkeletonSlotLookup asked for an unbounded pool (Pools.get(type, Integer.MAX_VALUE)).
        Pools.set(SkeletonSlotLookup::new, Integer.MAX_VALUE);
        PaneEventPools.register();
    }
}
