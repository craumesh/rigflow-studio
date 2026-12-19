package com.ownProject.rigflow.editor.app;

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Pool;
import com.badlogic.gdx.utils.Pools;
import com.ownProject.rigflow.editor.playback.PlaybackViewportBounds;
import com.ownProject.rigflow.editor.model.SkeletonSlotLookup;
import com.ownProject.rigflow.editor.ui.pane.PaneEvent;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/** libGDX 1.14 serves only registered pools without warning; EditorPools registers the editor's pooled classes. */
public class EditorPoolsTest {
    @Test
    public void editorClassesHaveRegisteredPools() {
        EditorPools.register();
        boolean saved = Pools.THROW_ON_REFLECTION_POOL_CREATION;
        Pools.THROW_ON_REFLECTION_POOL_CREATION = true;
        try {
            for (Class<?> type : new Class<?>[]{Vector2.class, PlaybackViewportBounds.class, SkeletonSlotLookup.class, PaneEvent.class}) {
                Object o = Pools.obtain(type);
                assertSame("pooled " + type.getSimpleName(), type, o.getClass());
                Pools.free(o);
            }
            Pool<SkeletonSlotLookup> lookups = Pools.get(SkeletonSlotLookup.class, Integer.MAX_VALUE);
            assertEquals("unbounded lookup pool", (long)Integer.MAX_VALUE, (long)lookups.max);
            Pools.free(Pools.obtain(classNamed("com.ownProject.rigflow.editor.ui.pane.PaneDropEvent")));
        } finally {
            Pools.THROW_ON_REFLECTION_POOL_CREATION = saved;
        }
    }

    @Test
    public void unregisteredClassStillThrowsWhenAsked() {
        boolean saved = Pools.THROW_ON_REFLECTION_POOL_CREATION;
        Pools.THROW_ON_REFLECTION_POOL_CREATION = true;
        try {
            Pools.obtain(Unregistered.class);
            fail("expected an exception for an unregistered class");
        } catch (RuntimeException expected) {
        } finally {
            Pools.THROW_ON_REFLECTION_POOL_CREATION = saved;
        }
    }

    public static class Unregistered {
    }

    private static Class<?> classNamed(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }
}
