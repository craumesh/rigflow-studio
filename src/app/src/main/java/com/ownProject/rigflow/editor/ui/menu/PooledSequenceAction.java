package com.ownProject.rigflow.editor.ui.menu;

import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.actions.ParallelAction;
import com.badlogic.gdx.utils.Pool;

public class PooledSequenceAction extends ParallelAction {
    private int index;

    // libGDX 1.14 Actions.action() only serves registered pools; obtain() registers this class on first use.
    static {
        Actions.registerAction(PooledSequenceAction.class, PooledSequenceAction::new);
    }

    public static PooledSequenceAction obtain() {
        return Actions.action(PooledSequenceAction.class);
    }

    @Override
    public final boolean act(float delta) {
        if (this.index >= this.getActions().size) {
            return true;
        }
        Pool<?> pool = this.getPool();
        this.setPool(null);
        try {
            if (this.getActions().get(this.index).act(delta)) {
                if (this.getActor() == null) {
                    return true;
                }
                ++this.index;
                if (this.index >= this.getActions().size) {
                    return true;
                }
            }
            return false;
        }
        finally {
            this.setPool(pool);
        }
    }

    @Override
    public final void restart() {
        super.restart();
        this.index = 0;
    }
}

