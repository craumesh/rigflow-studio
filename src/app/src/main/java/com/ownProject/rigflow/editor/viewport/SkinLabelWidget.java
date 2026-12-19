package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.SkinModel;

public final class SkinLabelWidget extends ViewportItemLabelWidget {
    public SkinModel skinModel;

    public SkinLabelWidget(Skin skin) {
        super(skin, null, "skinlabel");
    }

    @Override
    protected void onHoverEnter() {
        this.highlightAndSetHover(this.skinModel, "over", this.skinModel);
    }

    public void setSkinModel(SkinModel model) {
        this.skinModel = model;
        this.nameLabel.setText((model == null ? "" : model.name));
        this.iconWidget.setDrawable(model == null ? null : EditorGlobals.skin.getDrawable("icon-skin"));
    }
}
