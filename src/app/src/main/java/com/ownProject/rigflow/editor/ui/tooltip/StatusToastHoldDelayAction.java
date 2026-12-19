package com.ownProject.rigflow.editor.ui.tooltip;

import com.badlogic.gdx.scenes.scene2d.actions.DelayAction;
import java.util.concurrent.atomic.AtomicBoolean;

public final class StatusToastHoldDelayAction extends DelayAction {
    private AtomicBoolean isHovered;

    public StatusToastHoldDelayAction(float duration, AtomicBoolean hoveredFlag) {
        super(duration);
        this.isHovered = hoveredFlag;
    }

    @Override
    public boolean delegate(float delta) {
        if (this.isHovered.get()) {
            this.setTime(Math.min(this.getTime(), this.getDuration() - 2.25f));
        }
        return super.delegate(delta);
    }
}

