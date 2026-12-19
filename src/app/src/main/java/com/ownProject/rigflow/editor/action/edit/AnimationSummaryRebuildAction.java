package com.ownProject.rigflow.editor.action.edit;

import com.ownProject.rigflow.editor.action.DeferredAction;
import com.ownProject.rigflow.editor.model.AnimationModel;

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

