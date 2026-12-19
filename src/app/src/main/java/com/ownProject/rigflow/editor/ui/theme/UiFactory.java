package com.ownProject.rigflow.editor.ui.theme;

import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Image;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.utils.Scaling;
import com.ownProject.rigflow.editor.app.EditorGlobals;

/**
 * Factory methods for consistent modern Obsidian Studio widgets backed by {@link UiStyleNames}.
 */
public final class UiFactory {
    private UiFactory() {
    }

    private static Skin skin() {
        return EditorGlobals.skin;
    }

    public static TextButton primaryButton(String text) {
        TextButton btn = new TextButton(text, skin(), UiStyleNames.BTN_PRIMARY);
        btn.pad(4.0f, 12.0f, 4.0f, 12.0f);
        return btn;
    }

    public static TextButton ghostButton(String text) {
        TextButton btn = new TextButton(text, skin(), UiStyleNames.BTN_GHOST);
        btn.pad(4.0f, 10.0f, 4.0f, 10.0f);
        return btn;
    }

    public static TextButton dangerButton(String text) {
        TextButton btn = new TextButton(text, skin(), UiStyleNames.BTN_DANGER);
        btn.pad(4.0f, 12.0f, 4.0f, 12.0f);
        return btn;
    }

    public static CheckBox toggleSwitch(String text) {
        CheckBox box = new CheckBox(text, skin(), UiStyleNames.CHECK_SWITCH);
        if (text != null && !text.isEmpty()) {
            box.getLabelCell().padLeft(8.0f);
        }
        return box;
    }

    public static Label sectionHeader(String text) {
        return new Label(text, skin(), UiStyleNames.LABEL_SECTION);
    }

    public static Label headingLabel(String text) {
        return new Label(text, skin(), UiStyleNames.LABEL_HEADING);
    }

    public static Label mutedLabel(String text) {
        return new Label(text, skin(), UiStyleNames.LABEL_MUTED);
    }

    public static Label badge(String text) {
        Label lbl = new Label(text, skin(), UiStyleNames.LABEL_BADGE);
        return lbl;
    }

    public static Table card() {
        Table table = new Table(skin());
        table.setBackground(UiStyleNames.BG_CARD);
        table.pad(UiMetrics.SPACE_LG);
        return table;
    }

    public static Image hairlineHorizontal() {
        Image divider = new Image(skin().getDrawable(UiStyleNames.BG_DIVIDER), Scaling.stretch);
        divider.setHeight(1.0f);
        return divider;
    }

    public static Image hairlineVertical() {
        Image divider = new Image(skin().getDrawable("bg-separatorVert"), Scaling.stretch);
        divider.setWidth(1.0f);
        return divider;
    }
}
