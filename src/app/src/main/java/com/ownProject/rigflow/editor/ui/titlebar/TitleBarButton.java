package com.ownProject.rigflow.editor.ui.titlebar;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.ownProject.rigflow.editor.app.EditorGlobals;

final class TitleBarButton extends ImageButton {
    private boolean allowOnOverlay;

    TitleBarButton(Skin skin, String styleName, boolean allowOnOverlay) {
        super(skin, styleName);
        this.allowOnOverlay = allowOnOverlay;
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        this.setDisabled(this.allowOnOverlay ? !EditorGlobals.ui.hasNoOpenDialog() : EditorGlobals.ui.isDialogOpen());
        super.draw(batch, parentAlpha);
    }
}

