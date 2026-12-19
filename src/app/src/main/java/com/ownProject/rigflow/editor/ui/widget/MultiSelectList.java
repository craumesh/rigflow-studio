package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.List.ListStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.scenes.scene2d.utils.ArraySelection;
import com.badlogic.gdx.scenes.scene2d.utils.Cullable;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Pool;
import com.badlogic.gdx.utils.Pools;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public class MultiSelectList extends Widget implements Cullable {
    public ListStyle style;
    public final Array items = new Array();
    public final ArraySelection selection = new ArraySelection(this.items);
    private Rectangle boundsRect;
    private float prefWidth;
    private float prefHeight;
    public float itemHeight;
    private float textOffsetX;
    private float textOffsetY;
    private IconListWidget iconListWidget;

    public MultiSelectList(IconListWidget ownerWidget, ListStyle listStyle) {
        this.iconListWidget = ownerWidget;
        this.selection.setActor(this);
        this.selection.setRequired(true);
        if (listStyle == null) {
            throw new IllegalArgumentException("style cannot be null.");
        }
        this.style = listStyle;
        this.invalidateHierarchy();
        this.setSize(this.getPrefWidth(), this.getPrefHeight());
        this.addListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                if (pointer == 0 && button != Input.Buttons.LEFT) {
                    return false;
                }
                if (selection.isDisabled()) {
                    return false;
                }
                if (!items.isEmpty()) {
                    float listHeight = getHeight();
                    float touchY = y;
                    if (style.background != null) {
                        listHeight -= style.background.getTopHeight() + style.background.getBottomHeight();
                        touchY -= style.background.getBottomHeight();
                    }
                    int index = (int)((listHeight - touchY) / itemHeight);
                    index = Math.max(0, index);
                    index = Math.min(items.size - 1, index);
                    selection.choose(items.get(index));
                }
                return true;
            }
        });
    }

    @Override
    public final void layout() {
        if (this.iconListWidget.fonts == null) {
            return;
        }
        BitmapFont bitmapFont = this.iconListWidget.fonts.first();
        Drawable selectionDrawable = this.style.selection;
        this.itemHeight = bitmapFont.getData().capHeight - bitmapFont.getData().descent * 2.0f;
        this.itemHeight += selectionDrawable.getTopHeight() + selectionDrawable.getBottomHeight();
        this.textOffsetX = selectionDrawable.getLeftWidth();
        this.textOffsetY = selectionDrawable.getTopHeight() - bitmapFont.getData().descent;
        this.prefWidth = 0.0f;
        Pool<GlyphLayout> pool = (Pool)Pools.get(GlyphLayout.class);
        GlyphLayout glyphLayout = pool.obtain();
        for (int j = 0; j < this.items.size; ++j) {
            glyphLayout.setText(bitmapFont, this.itemToString(this.items.get(j)));
            this.prefWidth = Math.max(glyphLayout.width, this.prefWidth);
        }
        pool.free(glyphLayout);
        this.prefWidth += selectionDrawable.getLeftWidth() + selectionDrawable.getRightWidth();
        this.prefHeight = this.items.size * this.itemHeight;
        Drawable background = this.style.background;
        if (background != null) {
            this.prefWidth += background.getLeftWidth() + background.getRightWidth();
            this.prefHeight += background.getTopHeight() + background.getBottomHeight();
        }
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        this.validate();
        Drawable selectionDrawable = this.style.selection;
        Color selectedColor = this.style.fontColorSelected;
        Color unselectedColor = this.style.fontColorUnselected;
        Color actorColor = this.getColor();
        batch.setColor(actorColor.r, actorColor.g, actorColor.b, actorColor.a * parentAlpha);
        float left = this.getX();
        float bottom = this.getY();
        float drawWidth = this.getWidth();
        float drawHeight;
        float itemTop = drawHeight = this.getHeight();
        Drawable drawable = this.style.background;
        if (drawable != null) {
            drawable.draw(batch, left, bottom, drawWidth, drawHeight);
            drawHeight = drawable.getLeftWidth();
            left += drawHeight;
            itemTop -= drawable.getTopHeight();
            drawWidth -= drawHeight + drawable.getRightWidth();
        }
        for (int j = 0; j < this.items.size; ++j) {
            if (this.boundsRect == null || itemTop - this.itemHeight <= this.boundsRect.y + this.boundsRect.height && itemTop >= this.boundsRect.y) {
                BitmapFont bitmapFont = this.iconListWidget.fonts.get(j);
                bitmapFont.setColor(unselectedColor.r, unselectedColor.g, unselectedColor.b, unselectedColor.a * parentAlpha);
                Object item = this.items.get(j);
                boolean isSelected = this.selection.contains(item);
                if (isSelected) {
                    selectionDrawable.draw(batch, left, bottom + itemTop - this.itemHeight, drawWidth, this.itemHeight);
                    bitmapFont.setColor(selectedColor.r, selectedColor.g, selectedColor.b, selectedColor.a * parentAlpha);
                }
                float fontOffsetY = 0.0f;
                if (bitmapFont != EditorGlobals.defaultFont) {
                    if (EditorGlobals.fontSize == 11) {
                        fontOffsetY = 2.0f;
                    } else if (EditorGlobals.fontSize == 13) {
                        fontOffsetY = 2.0f;
                    } else if (EditorGlobals.fontSize == 17) {
                        fontOffsetY = -1.0f;
                    }
                }
                bitmapFont.draw(batch, this.itemToString(item), left + this.textOffsetX, bottom + itemTop - this.textOffsetY + fontOffsetY);
                if (isSelected) {
                    bitmapFont.setColor(unselectedColor.r, unselectedColor.g, unselectedColor.b, unselectedColor.a * parentAlpha);
                }
            } else if (itemTop < this.boundsRect.y) break;
            itemTop -= this.itemHeight;
        }
    }

    public final void setItems(Array newItems) {
        if (newItems == null) {
            throw new IllegalArgumentException("newItems cannot be null.");
        }
        float oldPrefWidth = this.getPrefWidth();
        float oldPrefHeight = this.getPrefHeight();
        this.items.clear();
        this.items.addAll(newItems);
        this.selection.validate();
        this.invalidate();
        if (oldPrefWidth != this.getPrefWidth() || oldPrefHeight != this.getPrefHeight()) {
            this.invalidateHierarchy();
        }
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

    protected String itemToString(Object item) {
        return item.toString();
    }

    @Override
    public void setCullingArea(Rectangle cullingArea) {
        this.boundsRect = cullingArea;
    }
}

