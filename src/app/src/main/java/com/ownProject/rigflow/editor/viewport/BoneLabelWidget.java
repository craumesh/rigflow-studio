package com.ownProject.rigflow.editor.viewport;

import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;

public final class BoneLabelWidget extends ViewportItemLabelWidget {
    private final boolean roundSelection;
    BoneIconDrawable boneIcon;

    public BoneLabelWidget(boolean roundSelection) {
        this(roundSelection, new BoneIconDrawable(null));
    }

    private BoneLabelWidget(boolean roundSelection, BoneIconDrawable iconDrawable) {
        super(EditorGlobals.skin, iconDrawable, "bonelabel");
        this.roundSelection = roundSelection;
        this.boneIcon = iconDrawable;
    }

    @Override
    protected void onHoverEnter() {
        this.highlightAndSetHover(this.boneIcon.boneModel, this.roundSelection ? "selection-round" : "over", this.boneIcon.boneModel);
    }

    public void setBone(BoneModel bone) {
        this.boneIcon.boneModel = bone;
        this.nameLabel.setText((bone == null ? "" : bone.name));
    }
}
