package com.ownProject.rigflow.editor.ui.menu;

import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton.ImageTextButtonStyle;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class PopupMenuItemButton extends ImageTextButton {

    public PopupMenuItemButton(String iconName, String text) {
        super(text, EditorGlobals.skin, "list");
        this.getImageCell().padLeft(5.0f);
        this.getLabelCell().padRight(5.0f).padBottom(1.0f).padTop(-1.0f).expandX().left();
        this.setChecked(true);
        if (iconName != null) {
            ImageTextButton.ImageTextButtonStyle imageTextButtonStyle = new ImageTextButtonStyle(this.getStyle());
            imageTextButtonStyle.imageUp = EditorGlobals.skin.getDrawable(iconName);
            this.setStyle(imageTextButtonStyle);
        }
    }
}

