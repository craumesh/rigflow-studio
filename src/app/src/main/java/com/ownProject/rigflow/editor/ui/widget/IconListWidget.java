package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.List.ListStyle;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane.ScrollPaneStyle;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox.SelectBoxStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.scenes.scene2d.utils.ArraySelection;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Disableable;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectSet;
import com.badlogic.gdx.utils.Pool;
import com.badlogic.gdx.utils.Pools;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.menu.IconListPopupToggleListener;
import com.ownProject.rigflow.editor.ui.menu.PopupScrollPane;

public final class IconListWidget extends Widget implements Disableable {
    public static final Vector2 tempPosition = new Vector2();
    public SelectBoxStyle style;
    public final Array items;
    public final ArraySelection selection;
    public PopupScrollPane popupScrollPane;
    private float prefWidth;
    private float prefHeight;
    private ClickListener clickListener;
    public boolean disabled;
    private GlyphLayout textLayout;
    public Array<BitmapFont> fonts;

    public IconListWidget() {
        this(EditorGlobals.skin.get("default", SelectBoxStyle.class));
    }

    private IconListWidget(SelectBoxStyle selectBoxStyle) {
        this.items = new Array();
        this.selection = new ArraySelection(this.items);
        this.textLayout = new GlyphLayout();
        if (selectBoxStyle == null) {
            throw new IllegalArgumentException("style cannot be null.");
        }
        this.style = selectBoxStyle;
        this.invalidateHierarchy();
        this.setSize(this.getPrefWidth(), this.getPrefHeight());
        this.selection.setActor(this);
        this.selection.setRequired(true);
        this.clickListener = new IconListPopupToggleListener(this);
        this.addListener(this.clickListener);
    }

    @Override
    public void setStage(Stage stage) {
        if (stage == null) {
            this.popupScrollPane.hidePopup();
        }
        super.setStage(stage);
    }

    @Override
    public void layout() {
        if (this.fonts == null) {
            return;
        }
        BitmapFont firstFont = this.fonts.first();
        Drawable background = this.style.background;
        if (background != null) {
            this.prefHeight = Math.max(background.getTopHeight() + background.getBottomHeight() + firstFont.getData().capHeight - firstFont.getData().descent * 2.0f, background.getMinHeight());
        } else {
            this.prefHeight = firstFont.getData().capHeight - firstFont.getData().descent * 2.0f;
        }
        float maxTextWidth = 0.0f;
        Pool<GlyphLayout> pool = Pools.get(GlyphLayout.class);
        GlyphLayout glyphLayout = pool.obtain();
        for (int j = 0; j < this.items.size; ++j) {
            Object item = this.items.get(j);
            glyphLayout.setText(this.fonts.get(j), item.toString());
            maxTextWidth = Math.max(glyphLayout.width, maxTextWidth);
        }
        pool.free(glyphLayout);
        this.prefWidth = maxTextWidth;
        if (background != null) {
            this.prefWidth += background.getLeftWidth() + background.getRightWidth();
        }
        ListStyle listStyle = this.style.listStyle;
        ScrollPaneStyle scrollPaneStyle = this.style.scrollStyle;
        this.prefWidth = Math.max(this.prefWidth, maxTextWidth + (scrollPaneStyle.background == null ? 0.0f : scrollPaneStyle.background.getLeftWidth() + scrollPaneStyle.background.getRightWidth()) + listStyle.selection.getLeftWidth() + listStyle.selection.getRightWidth() + Math.max(this.style.scrollStyle.vScroll != null ? this.style.scrollStyle.vScroll.getMinWidth() : 0.0f, this.style.scrollStyle.vScrollKnob != null ? this.style.scrollStyle.vScrollKnob.getMinWidth() : 0.0f));
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        this.validate();
        Drawable background = this.disabled && this.style.backgroundDisabled != null ? this.style.backgroundDisabled : (this.popupScrollPane.hasParent() && this.style.backgroundOpen != null ? this.style.backgroundOpen : (this.clickListener.isOver() && this.style.backgroundOver != null ? this.style.backgroundOver : (this.style.background != null ? this.style.background : null)));
        Color color = this.disabled && this.style.disabledFontColor != null ? this.style.disabledFontColor : this.style.fontColor;
        Color tint = this.getColor();
        float drawX = this.getX();
        float drawY = this.getY();
        float drawWidth = this.getWidth();
        float drawHeight = this.getHeight();
        batch.setColor(tint.r, tint.g, tint.b, tint.a * parentAlpha);
        if (background != null) {
            background.draw(batch, drawX, drawY, drawWidth, drawHeight);
        }
        Object value = this.selection.first();
        if (value != null) {
            BitmapFont itemFont = this.fonts.get(this.getSelectedIndex());
            String text = value.toString();
            if (background != null) {
                drawWidth -= background.getLeftWidth() + background.getRightWidth();
                drawX += background.getLeftWidth();
                drawHeight -= background.getBottomHeight() + background.getTopHeight();
                drawY += (int)(drawHeight / 2.0f + background.getBottomHeight() + itemFont.getData().capHeight / 2.0f);
            } else {
                drawY += (int)(drawHeight / 2.0f + itemFont.getData().capHeight / 2.0f);
            }
            itemFont.setColor(color.r, color.g, color.b, color.a * parentAlpha);
            this.textLayout.setText(itemFont, text, 0, text.length(), itemFont.getColor(), drawWidth, Align.left, false, "...");
            float fontOffsetY = 0.0f;
            if (itemFont != EditorGlobals.defaultFont) {
                fontOffsetY = 1.0f;
            }
            itemFont.draw(batch, this.textLayout, drawX, drawY + fontOffsetY);
        }
    }

    public Object first() {
        return this.selection.first();
    }

    public int getSelectedIndex() {
        ObjectSet selectedItems = this.selection.items();
        return selectedItems.isEmpty() ? -1 : this.items.indexOf(selectedItems.first(), false);
    }

    @Override
    public boolean isDisabled() {
        return this.disabled;
    }

    @Override
    public float getPrefWidth() {
        this.validate();
        return this.prefWidth;
    }

    @Override
    public float getPrefHeight() {
        this.validate();
        return this.prefHeight;
    }

    @Override
    public void setDisabled(boolean disabled) {
        this.disabled = disabled;
    }
}
