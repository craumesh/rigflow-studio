package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.List.ListStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.Cullable;
import com.badlogic.gdx.scenes.scene2d.utils.Disableable;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TiledDrawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.Pools;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.util.Locale;

public class IconSelectBoxList extends Widget implements Disableable, Cullable {
    private final IconSelectBox iconSelectBox;
    ListStyle listStyle;
    Array<CharSequence> items;
    private Array<Drawable> icons;
    private float iconSpacing = 4.0f;
    public int selectedIndex = -1;
    private Rectangle cullingArea;
    private float prefWidth;
    private float prefHeight;
    float itemHeight;
    private float textOffsetX;
    private float textOffsetY;
    boolean isSelectable = true;
    public IntArray separatorIndices = new IntArray(0);
    private final TiledDrawable bgSeparatorHorizLightDrawable;
    int pressedIndex = -1;
    public InputListener inputListener;

    public IconSelectBoxList(IconSelectBox iconSelectBox, ListStyle style) {
        this.iconSelectBox = iconSelectBox;
        if (style == null) {
            throw new IllegalArgumentException("style cannot be null.");
        }
        this.listStyle = style;
        if (this.items != null) {
            this.setItems(this.items, this.icons);
        } else {
            this.invalidateHierarchy();
        }
        this.setSize(this.getPrefWidth(), this.getPrefHeight());
        this.bgSeparatorHorizLightDrawable = EditorGlobals.skin.getTiledDrawable("bg-separatorHoriz-light");
        this.inputListener = new InputListener() {
            private long typeTimeout;
            private String prefix;

            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (items.isEmpty()) {
                    return false;
                }
                switch (keycode) {
                    case Keys.HOME:
                        setSelectedIndex(0);
                        return true;
                    case Keys.END:
                        setSelectedIndex(items.size - 1);
                        return true;
                    case Keys.DOWN:
                        int nextIndex = selectedIndex + 1;
                        if (nextIndex >= items.size) {
                            nextIndex = 0;
                        }
                        setSelectedIndex(nextIndex);
                        return true;
                    case Keys.UP:
                        int prevIndex = selectedIndex - 1;
                        if (prevIndex < 0) {
                            prevIndex = items.size - 1;
                        }
                        setSelectedIndex(prevIndex);
                        return true;
                    case Keys.ESCAPE:
                        EditorGlobals.stage.setKeyboardFocus((Actor)null);
                        return true;
                }
                return false;
            }

            @Override
            public boolean keyTyped(InputEvent inputEvent, char ch) {
                long time = System.currentTimeMillis();
                if (time > this.typeTimeout) {
                    this.prefix = "";
                }
                this.typeTimeout = time + 300L;
                this.prefix += Character.toLowerCase(ch);
                int itemCount = items.size;
                for (int j = 0; j < itemCount; ++j) {
                    if (((String)items.get(j)).toLowerCase(Locale.ROOT).startsWith(this.prefix)) {
                        setSelectedIndex(j);
                        break;
                    }
                }
                return false;
            }
        };
        this.addListener(this.inputListener);
        this.addListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                if (pointer == 0 && button != Input.Buttons.LEFT) {
                    return false;
                }
                if (!isSelectable) {
                    return false;
                }
                selectAt(y);
                return true;
            }

            @Override
            public void touchUp(InputEvent inputEvent, float x, float y, int pointer, int button) {
                if (pointer != 0 || button != Input.Buttons.LEFT) {
                    return;
                }
                pressedIndex = -1;
            }

            @Override
            public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor toActor) {
                if (pointer != 0) {
                    return;
                }
                pressedIndex = -1;
            }
        });
    }

    final void selectAt(float y) {
        int index = this.getItemIndexAt(y);
        if (index == -1) {
            return;
        }
        if (this.iconSelectBox.isItemDisabled(index, (String)this.items.get(index))) {
            return;
        }
        int oldIndex = this.selectedIndex;
        this.selectedIndex = index;
        if (oldIndex != this.selectedIndex) {
            ChangeEvent changeEvent = Pools.obtain(ChangeEvent.class);
            if (this.fire(changeEvent)) {
                this.selectedIndex = oldIndex;
            }
            Pools.free(changeEvent);
        }
        this.pressedIndex = this.selectedIndex;
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        BitmapFont font = this.listStyle.font;
        Drawable selectedDrawable = this.listStyle.selection;
        Color fontColorSelected = this.listStyle.fontColorSelected;
        Color fontColorUnselected = this.listStyle.fontColorUnselected;
        Color actorColor = this.getColor();
        batch.setColor(actorColor.r, actorColor.g, actorColor.b, actorColor.a * parentAlpha);
        float listX = this.getX();
        float listY = this.getY();
        float listWidth = this.getWidth();
        font.setColor(fontColorUnselected.r, fontColorUnselected.g, fontColorUnselected.b, fontColorUnselected.a * parentAlpha);
        float itemY = this.getHeight();
        for (int j = 0; j < this.items.size; ++j) {
            if (this.separatorIndices.contains(j)) {
                this.bgSeparatorHorizLightDrawable.draw(batch, listX, itemY + 10.0f, listWidth, 1.0f);
                itemY -= 7.0f;
            }
            if (this.cullingArea == null || itemY - this.itemHeight <= this.cullingArea.y + this.cullingArea.height && itemY >= this.cullingArea.y) {
                String item = (String)this.items.get(j);
                boolean isItemDisabled = this.iconSelectBox.isItemDisabled(j, item);
                float alpha = (isItemDisabled || this.iconSelectBox.isItemDimmed(j, item) ? 0.5f : 1.0f) * parentAlpha;
                font.setColor(fontColorSelected.r, fontColorSelected.g, fontColorSelected.b, fontColorSelected.a * alpha);
                if (this.selectedIndex == j && !isItemDisabled) {
                    batch.setColor(1.0f, 1.0f, 1.0f, 1.0f);
                    Drawable background = selectedDrawable;
                    if (this.pressedIndex == j && this.listStyle.down != null) {
                        background = this.listStyle.down;
                    }
                    background.draw(batch, listX, listY + itemY - this.itemHeight, listWidth, this.itemHeight);
                } else {
                    batch.setColor(1.0f, 1.0f, 1.0f, alpha);
                }
                Drawable icon = this.icons.get(j);
                if (icon != null) {
                    icon.draw(batch, listX + this.textOffsetX - this.iconSpacing - icon.getMinWidth(), listY + itemY - this.itemHeight + (this.itemHeight - icon.getMinHeight()) / 2.0f, icon.getMinWidth(), icon.getMinHeight());
                }
                this.drawItem(font, batch, j, item, listX + this.textOffsetX, listY + itemY - this.textOffsetY);
            } else if (itemY < this.cullingArea.y) break;
            itemY -= this.itemHeight;
        }
    }

    protected void drawItem(BitmapFont font, Batch batch, int index, String item, float x, float y) {
        font.draw(batch, item, x, y);
    }

    public final void setSelectedIndex(int index) {
        if (index < -1 || index >= this.items.size) {
            throw new GdxRuntimeException("index must be >= -1 and < " + this.items.size + ": " + index);
        }
        this.selectedIndex = index;
    }

    public final String getSelected() {
        if (this.items.isEmpty() || this.selectedIndex == -1) {
            return null;
        }
        return (String)this.items.get(this.selectedIndex);
    }

    public final int setSelected(String item) {
        this.selectedIndex = -1;
        int count = this.items.size;
        for (int j = 0; j < count; ++j) {
            if (((String)this.items.get(j)).equals(item)) {
                this.selectedIndex = j;
                break;
            }
        }
        return this.selectedIndex;
    }

    public final void setItems(Array<CharSequence> newItems, Array<Drawable> newIcons) {
        if (newItems == null) {
            throw new IllegalArgumentException("items cannot be null.");
        }
        if (newIcons == null) {
            throw new IllegalArgumentException("icons cannot be null.");
        }
        this.items = newItems;
        this.icons = newIcons;
        this.selectedIndex = -1;
        BitmapFont font = this.listStyle.font;
        Drawable selectedDrawable = this.listStyle.selection;
        GlyphLayout layout = Pools.obtain(GlyphLayout.class);
        float contentHeight = font.getData().capHeight - font.getData().descent * 2.0f;
        float maxTextWidth = 0.0f;
        float maxIconWidth = 0.0f;
        for (int j = 0; j < this.items.size; ++j) {
            layout.setText(font, this.items.get(j));
            Drawable icon = newIcons.get(j);
            if (icon == null) {
                maxTextWidth = Math.max(layout.width, maxTextWidth);
                continue;
            }
            maxTextWidth = Math.max(layout.width + this.iconSpacing + icon.getMinWidth(), maxTextWidth);
            contentHeight = Math.max(icon.getMinHeight(), contentHeight);
            maxIconWidth = Math.max(icon.getMinWidth(), maxIconWidth);
        }
        Pools.free(layout);
        this.itemHeight = contentHeight + selectedDrawable.getTopHeight() + selectedDrawable.getBottomHeight();
        this.textOffsetX = selectedDrawable.getLeftWidth() + maxIconWidth + this.iconSpacing;
        this.textOffsetY = selectedDrawable.getTopHeight() - font.getData().descent;
        this.prefWidth = maxTextWidth + selectedDrawable.getLeftWidth() + selectedDrawable.getRightWidth();
        this.prefHeight = this.items.size * this.itemHeight + 7.0f * this.separatorIndices.size;
        this.invalidateHierarchy();
    }

    @Override
    public float getPrefWidth() {
        return this.prefWidth;
    }

    @Override
    public float getPrefHeight() {
        return this.prefHeight;
    }

    public final int getItemIndexAt(float y) {
        float itemTop = this.getHeight();
        if (this.separatorIndices.isEmpty()) {
            int index = MathUtils.clamp((int)((itemTop - y) / this.itemHeight), 0, this.items.size - 1);
            index = Math.max(0, index);
            return Math.min(this.items.size - 1, index);
        }
        for (int j = 0; j < this.items.size; ++j) {
            if (this.separatorIndices.contains(j)) {
                itemTop -= 7.0f;
            }
            if (y > itemTop) {
                return -1;
            }
            if (!(y > (itemTop -= this.itemHeight))) continue;
            return j;
        }
        return this.items.size - 1;
    }

    @Override
    public float getY(int index) {
        float itemY = this.getHeight();
        if (this.separatorIndices.isEmpty()) {
            return itemY - index * this.itemHeight;
        }
        for (int j = 0; j < this.items.size; ++j) {
            if (this.separatorIndices.contains(j)) {
                itemY -= 7.0f;
            }
            itemY -= this.itemHeight;
            if (index != j) continue;
            return itemY;
        }
        return this.items.size - 1;
    }

    @Override
    public void setCullingArea(Rectangle area) {
        this.cullingArea = area;
    }

    private boolean disabled;

    @Override
    public boolean isDisabled() {
        return this.disabled;
    }

    @Override
    public void setDisabled(boolean disabled) {
        this.disabled = disabled;
    }
}
