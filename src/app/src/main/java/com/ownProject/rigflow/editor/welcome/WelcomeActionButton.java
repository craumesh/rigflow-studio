package com.ownProject.rigflow.editor.welcome;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.Align;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.widget.HoverCursorInputListener;

/** One entry of the welcome screen's Start section: an elevated Obsidian action card or compact pill when narrow. */
final class WelcomeActionButton extends ImageTextButton {
    private final Table iconBadge;
    private final Label subtitleLabel;
    private final String subtitle;
    private boolean compact;

    WelcomeActionButton(String text, String icon, final Runnable action) {
        this(text, "", icon, action);
    }

    WelcomeActionButton(String text, String subtitle, String icon, final Runnable action) {
        super(text, WelcomeActionButton.createStyle(icon));
        this.getLabel().setAlignment(Align.left);
        this.subtitle = subtitle == null ? "" : subtitle;
        this.iconBadge = new Table();
        this.iconBadge.setBackground(EditorGlobals.skin.getDrawable(UiStyleNames.BG_WELCOME_ICON));
        this.iconBadge.setTouchable(Touchable.disabled);
        this.subtitleLabel = new Label(this.subtitle, EditorGlobals.skin, UiStyleNames.LABEL_MUTED);
        this.subtitleLabel.setWrap(true);
        this.subtitleLabel.setAlignment(Align.left);
        this.subtitleLabel.setTouchable(Touchable.disabled);
        this.setCompact(false);
        this.addListener(new HoverCursorInputListener(EditorCursor.hand));
        this.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                action.run();
            }
        });
    }

    void setCompact(boolean compact) {
        this.compact = compact;
        this.clearChildren();
        this.iconBadge.clearChildren();
        if (compact) {
            this.center().left().pad(7.0f, 10.0f, 7.0f, 11.0f);
            this.add(this.getImage()).size(16.0f).padRight(6.0f);
            this.add(this.getLabel()).left();
        } else {
            this.iconBadge.add(this.getImage()).size(18.0f);
            this.top().left().pad(14.0f, 16.0f, 14.0f, 16.0f);
            this.add(this.iconBadge).size(34.0f).left().padBottom(10.0f).row();
            this.add(this.getLabel()).left().growX().padBottom(this.subtitle.isEmpty() ? 0.0f : 4.0f).row();
            if (!this.subtitle.isEmpty()) {
                this.add(this.subtitleLabel).left().growX().minWidth(0.0f);
            }
        }
    }

    boolean isCompact() {
        return this.compact;
    }

    private static ImageTextButtonStyle createStyle(String icon) {
        Skin skin = EditorGlobals.skin;
        UiTheme theme = UiTheme.current();
        ImageTextButtonStyle style = new ImageTextButtonStyle(skin.get(UiStyleNames.BTN_CARD_ACTION, ImageTextButtonStyle.class));
        style.fontColor = theme.textPrimary;
        style.overFontColor = Color.WHITE;
        style.downFontColor = Color.WHITE;
        String resolvedIcon = resolveIconName(skin, icon);
        style.imageUp = skin.newDrawable(resolvedIcon, theme.accentCyan);
        style.imageOver = skin.newDrawable(resolvedIcon, Color.WHITE);
        style.imageDown = style.imageOver;
        return style;
    }

    private static String resolveIconName(Skin skin, String icon) {
        if (icon != null && !icon.isBlank()) {
            try {
                if (skin.getDrawable(icon) != null) {
                    return icon;
                }
            } catch (Exception ignored) {
                // fall back to default welcome extension icon
            }
        }
        return "icon-modern-welcome-docs";
    }
}
