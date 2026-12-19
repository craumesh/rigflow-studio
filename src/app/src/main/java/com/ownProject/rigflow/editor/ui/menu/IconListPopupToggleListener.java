package com.ownProject.rigflow.editor.ui.menu;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.widget.IconListWidget;

public final class IconListPopupToggleListener extends ClickListener {
    private IconListWidget widget;

    public IconListPopupToggleListener(IconListWidget iconListWidget) {
        this.widget = iconListWidget;
    }

    @Override
    public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
        if (pointer == 0 && button != Input.Buttons.LEFT) {
            return false;
        }
        if (this.widget.disabled) {
            return false;
        }
        if (this.widget.popupScrollPane.hasParent()) {
            this.widget.popupScrollPane.hidePopup();
        } else {
            IconListWidget widget = this.widget;
            if (!widget.items.isEmpty()) {
                widget.popupScrollPane.show(EditorGlobals.stage);
                PopupScrollPane popupScrollPane = widget.popupScrollPane;
                popupScrollPane.moveBy(-1.0f, 0.0f);
                popupScrollPane.sizeBy(2.0f, 0.0f);
            }
        }
        return true;
    }
}

