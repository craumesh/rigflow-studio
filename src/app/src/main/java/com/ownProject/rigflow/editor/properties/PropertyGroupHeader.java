package com.ownProject.rigflow.editor.properties;

import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Scaling;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;

public final class PropertyGroupHeader extends Table {
    final Label label;

    public PropertyGroupHeader(String iconName, String text) {
        this.left().padLeft(2.0f).defaults().space(5.0f);
        ImageWidget icon = new ImageWidget(EditorGlobals.skin, iconName);
        icon.setScaling(Scaling.none);
        int alignLeft = Align.left;
        Widget iconWidget = icon;
        icon.align = alignLeft;
        iconWidget.invalidate();
        Cell cell = (Cell)this.add(icon).minWidth(19.0f).left();
        if (icon.getPrefHeight() == 16.0f) {
            cell.padTop(1.0f).padBottom(-1.0f);
        }
        this.label = new Label(text, EditorGlobals.skin);
        this.label.setColor(UiTheme.current().textSecondary);
        this.add(this.label);
    }
}

