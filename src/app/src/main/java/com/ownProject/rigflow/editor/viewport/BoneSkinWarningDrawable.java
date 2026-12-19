package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.ui.widget.LazyOverlayDrawable;

public final class BoneSkinWarningDrawable extends LazyOverlayDrawable {
    private BoneModel boneModel;

    public BoneSkinWarningDrawable(Drawable drawable, BoneModel bone) {
        super(drawable);
        this.boneModel = bone;
    }

    @Override
    public String computeOverlayIconName() {
        if (this.boneModel.skins.isEmpty() && this.boneModel.skinDependent && !this.boneModel.leadsToSkinBone) {
            return "icon-overlay-warning";
        }
        return null;
    }
}

