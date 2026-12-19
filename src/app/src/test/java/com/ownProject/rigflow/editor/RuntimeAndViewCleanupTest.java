package com.ownProject.rigflow.editor;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.backend.LwjglNet;
import com.ownProject.rigflow.editor.runtime.Skeleton;
import com.ownProject.rigflow.editor.runtime.SkeletonData;
import com.ownProject.rigflow.editor.runtime.animation.Animation;
import com.ownProject.rigflow.editor.runtime.animation.AnimationState;
import com.ownProject.rigflow.editor.runtime.animation.AnimationStateData;
import com.ownProject.rigflow.editor.runtime.animation.TrackEntry;
import com.ownProject.rigflow.editor.ui.pane.EditorView;
import com.ownProject.rigflow.editor.ui.pane.ViewRegistry;
import com.ownProject.rigflow.editor.ui.pane.WorkspaceMode;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * Tests for Commit 3A dead-code removal across runtime animation state, view registry, and LWJGL backend stubs.
 */
public class RuntimeAndViewCleanupTest {
    @Test
    public void viewRegistryLookupAndModeFiltering() {
        assertSame("case-insensitive lookup matches dopesheet", EditorView.dopesheet, ViewRegistry.findByName("dOpEsHeEt"));
        assertSame("exact lookup matches preview", EditorView.preview, ViewRegistry.findByName("Preview"));
        assertThrows("null view lookup throws", RuntimeException.class, () -> ViewRegistry.findByName(null));
        assertThrows("unknown view lookup throws", RuntimeException.class, () -> ViewRegistry.findByName("nonexistent-view"));

        Array<EditorView> setupViews = ViewRegistry.viewsForMode(false);
        assertEquals("non-animate mode exposes only BOTH views", 10, setupViews.size);
        assertTrue("setup includes inspector", setupViews.contains(EditorView.inspector, true));
        assertFalse("non-animate excludes dopesheet", setupViews.contains(EditorView.dopesheet, true));
        assertFalse("non-animate excludes audio", setupViews.contains(EditorView.audio, true));
        for (int i = 0; i < setupViews.size; i++) {
            assertEquals("setup view has BOTH mode", WorkspaceMode.BOTH, setupViews.get(i).mode);
        }

        Array<EditorView> animateViews = ViewRegistry.viewsForMode(true);
        assertEquals("animate mode exposes all views", EditorView.allViews.length, animateViews.size);
        assertTrue("animate includes dopesheet", animateViews.contains(EditorView.dopesheet, true));
        assertTrue("animate includes audio", animateViews.contains(EditorView.audio, true));
    }

    @Test
    public void animationStateMixAndTrackLifecycle() {
        SkeletonData skeletonData = new SkeletonData();
        Animation idle = new Animation("idle", new Array<>(0), 0.5f);
        Animation walk = new Animation("walk", new Array<>(0), 1.0f);
        skeletonData.animations.add(idle, walk);

        AnimationStateData data = new AnimationStateData(skeletonData);
        data.defaultMix = 0.25f;
        assertTrue("default mix returned", Math.abs(0.25f - data.getMix(idle, walk)) < 1.0E-6f);
        assertThrows("null from animation rejected", IllegalArgumentException.class, () -> data.getMix(null, walk));
        assertThrows("null to animation rejected", IllegalArgumentException.class, () -> data.getMix(idle, null));

        Skeleton skeleton = new Skeleton(skeletonData);
        AnimationState state = new AnimationState(data);
        TrackEntry first = state.setAnimation(0, "idle", false);
        assertTrue("animationsChanged flagged on setAnimation", state.animationsChanged);
        assertSame("first entry active", idle, first.animation);

        TrackEntry second = state.addAnimation(0, walk, true, 0.0f);
        assertSame("queued next on first entry", second, first.next);

        state.update(0.3f);
        state.apply(skeleton);
        state.update(0.1f);
        state.apply(skeleton);
        assertSame("track transitioned to walk", walk, state.getCurrent(0).animation);

        state.update(0.2f);
        state.apply(skeleton);
        state.update(0.05f);
        assertNull("completed mixingFrom entry returned to pool and reset", first.animation);

        state.clearTracks();
        assertNull("track cleared", state.getCurrent(0));
        assertNull("cleared track entry returned to pool and reset", second.animation);
    }

    @Test
    public void lwjglNetThrowsUnsupportedWithoutSpawning() {
        LwjglNet net = new LwjglNet();
        assertThrows("openURI unsupported", UnsupportedOperationException.class, () -> net.openURI("https://example.com"));
        assertThrows("isHttpRequestPending unsupported", UnsupportedOperationException.class, () -> net.isHttpRequestPending(null));
    }
}
