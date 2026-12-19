package com.ownProject.rigflow.editor.ui.settings;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.menu.PopupMenuTable;

public class IconButtonPopupMenu extends PopupMenuTable {
    private ImageButton iconButton;

    public IconButtonPopupMenu(ImageButton imageButton) {
        this.iconButton = imageButton;
        this.setBackground(EditorGlobals.skin.getDrawable("selectBox-list"));
        int separatorRgba = 0x6E6E6EFF;
        Color.rgba8888ToColor(this.separatorColor, separatorRgba);
    }

    @Override
    public void pack() {
        super.pack();
        this.setOrigin(this.getWidth() - 7.0f, this.getHeight() + 2.0f);
    }

    @Override
    public final boolean showMenu() {
        if (!super.showMenu()) {
            return false;
        }
        EditorGlobals.finishActions(this);
        Vector2 stagePos = this.iconButton.localToStageCoordinates(EditorGlobals.tempVec2(5.0f, 5.0f));
        this.setPosition(stagePos.x - this.getWidth() + this.iconButton.getWidth(), stagePos.y - this.getHeight());
        this.getColor().a = 0.0f;
        if (EditorGlobals.advancedPrefs.animations) {
            this.setScale(0.0f);
            float offsetX = -13.0f;
            float offsetY = 0.0f;
            this.moveBy(-offsetX, -offsetY);
            this.addAction(Actions.moveBy(offsetX, offsetY, 0.1f, PopupMenuTable.showInterpolation));
            this.addAction(Actions.scaleTo(1.0f, 1.0f, 0.2f, PopupMenuTable.showInterpolation));
            this.addAction(Actions.fadeIn(0.15f, Interpolation.pow2Out));
        } else {
            this.setScale(1.0f);
            this.addAction(Actions.fadeIn(0.1f, Interpolation.pow2Out));
        }
        return true;
    }

    @Override
    public final boolean hideMenu() {
        if (!super.hideMenu()) {
            return false;
        }
        this.iconButton.setChecked(false);
        this.setScale(1.0f);
        if (EditorGlobals.advancedPrefs.animations) {
            this.addAction(Actions.moveBy(-EditorGlobals.buttonHeight / 3.0f, 5.0f, 0.3f, Interpolation.pow2In));
            this.addAction(Actions.sequence(Actions.scaleTo(0.0f, 0.0f, 0.2f, PopupMenuTable.hideInterpolation), Actions.removeActor()));
        } else {
            this.getColor().a = 1.0f;
            this.addAction(Actions.sequence(Actions.fadeOut(0.1f, Interpolation.pow2Out), Actions.removeActor()));
        }
        return true;
    }

    public final boolean fadeOutAndHide() {
        if (!super.hideMenu()) {
            return false;
        }
        this.iconButton.setChecked(false);
        this.setScale(1.0f);
        this.getColor().a = 1.0f;
        if (EditorGlobals.advancedPrefs.animations) {
            this.addAction(Actions.sequence(Actions.fadeOut(0.5f, Interpolation.pow2Out), Actions.removeActor()));
        } else {
            this.addAction(Actions.sequence(Actions.fadeOut(0.1f, Interpolation.pow2Out), Actions.removeActor()));
        }
        return true;
    }
}

