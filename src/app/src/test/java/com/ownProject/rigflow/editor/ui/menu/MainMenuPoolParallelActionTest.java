package com.ownProject.rigflow.editor.ui.menu;

import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.ownProject.rigflow.test.Test;

import static com.ownProject.rigflow.test.Assert.*;

/**
 * libGDX 1.14 Actions.action() only serves registered pools; the menu animation threw "No action pool registered". The class under test is
 * PooledSequenceAction (the name of this test class says ParallelAction, which it does not test).
 */
public class MainMenuPoolParallelActionTest {
    @Test
    public void obtainRegistersAndPools() {
        PooledSequenceAction action = PooledSequenceAction.obtain();
        assertNotNull("action", action);
        assertNotNull("pooled", action.getPool());
        action.getPool().free(action);
        assertSame("reused from the pool", action, PooledSequenceAction.obtain());
        assertNotNull("Actions.action works after registration", Actions.action(PooledSequenceAction.class));
    }
}
