package org.rigflow.editor.action.edit;

import org.rigflow.editor.action.DeferredAction;
import org.rigflow.editor.model.AnimationModel;

public final class AnimationSummaryRebuildAction extends DeferredAction {
    final AnimationModel animationModel;

    public AnimationSummaryRebuildAction(AnimationModel animation, boolean removeIfUnchanged) {
        super(removeIfUnchanged);
        this.animationModel = animation;
    }

    @Override
    public void execute() {
        this.animationModel.summaryGroup.rebuildAllSummaryKeys();
    }
}

