package org.rigflow.editor.viewport;

import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.model.SkinModel;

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
