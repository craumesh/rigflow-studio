package com.ownProject.rigflow.editor.properties;

import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class UnpaddedImageButton extends ImageButton {
    public UnpaddedImageButton(String styleName) {
        super(EditorGlobals.skin, styleName);
        this.pad(0.0f);
    }
}

