package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.List.ListStyle;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane.ScrollPaneStyle;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox.SelectBoxStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Disableable;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.Selection;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.ObjectSet;
import com.badlogic.gdx.utils.Pools;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.menu.PopupMenuTable;

public class IconSelectBox extends Widget implements Disableable {
    static final Vector2 tempPosition = new Vector2();
    public SelectBoxStyle style;
    final Array<String> items = new Array<>();
    private Array<Drawable> icons = new Array<>();
    final Array<String> hints = new Array<>();
    private float iconSpacing = 4.0f;
    private Selection<String> selection = new Selection<>();
    public IconSelectBoxScrollPane iconSelectBoxScrollPane;
    final GlyphLayout textLayout = new GlyphLayout();
    private float prefWidth;
    private float prefHeight;
    float contentWidth;
    protected ClickListener clickListener;
    public boolean disabled;
    public boolean isCompact;
    public final IntArray separatorIndices = new IntArray(0);
    private final Array<String> iconNames = new Array<>();

    public IconSelectBox(Array<String> itemList, Array<String> iconNameList, String styleName) {
        this(itemList, IconSelectBox.resolveIcons(iconNameList), EditorGlobals.skin.get(styleName, SelectBoxStyle.class));
    }

    private IconSelectBox(Array<String> itemList, Array<Drawable> iconList, SelectBoxStyle selectBoxStyle) {
        this.setStyle(selectBoxStyle);
        this.setSize(this.getPrefWidth(), this.getPrefHeight());
        this.selection.setActor(this);
        this.iconSelectBoxScrollPane = new IconSelectBoxScrollPane(this);
        if (itemList.notEmpty()) {
            this.setItems(itemList, iconList, null);
        }
        this.clickListener = new ClickListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                if (pointer == 0 && button != Input.Buttons.LEFT) {
                    return false;
                }
                if (disabled) {
                    return false;
                }
                if (iconSelectBoxScrollPane.hasParent()) {
                    iconSelectBoxScrollPane.hidePopup();
                } else {
                    iconSelectBoxScrollPane.showPopup(EditorGlobals.stage);
                }
                return true;
            }
        };
        this.addListener(this.clickListener);
    }

    @Override
    public void setStage(Stage stage) {
        if (stage == null) {
            this.iconSelectBoxScrollPane.hidePopup();
        }
        super.setStage(stage);
    }

    public final void setStyle(SelectBoxStyle newStyle) {
        if (newStyle == null) {
            throw new IllegalArgumentException("style cannot be null.");
        }
        this.style = newStyle;
        this.invalidateHierarchy();
    }

    public final void setIconNames(Array<String> names) {
        if (names.equals(this.iconNames)) {
            return;
        }
        this.iconNames.clear();
        this.iconNames.addAll(names);
        this.icons.clear();
        this.icons.addAll(IconSelectBox.resolveIcons(names));
        this.invalidateHierarchy();
    }

    public final void setItemsWithIconNames(Array<String> itemList, Array<String> iconNameList) {
        this.setItems(itemList, IconSelectBox.resolveIcons(iconNameList), null);
    }

    public final void setItems(Array<String> itemList, Array<Drawable> iconList, Array<String> hintList) {
        if (itemList == null) {
            throw new IllegalArgumentException("items cannot be null.");
        }
        if (iconList == null) {
            throw new IllegalArgumentException("icons cannot be null.");
        }
        if (this.items.equals(itemList) && this.icons.equals(iconList) && (hintList == null ? this.hints.isEmpty() : this.hints.equals(hintList))) {
            return;
        }
        this.icons.clear();
        this.icons.addAll(iconList);
        this.iconNames.clear();
        this.items.clear();
        this.items.addAll(itemList);
        this.hints.clear();
        if (hintList != null) {
            this.hints.addAll(hintList);
        }
        Array<CharSequence> listItems = new Array<>(this.items);
        Array<Drawable> listIcons = new Array<>(this.icons);
        listItems.removeIndex(0);
        listIcons.removeIndex(0);
        this.iconSelectBoxScrollPane.listWidget.setItems(listItems, listIcons);
        this.selection.set(this.items.first());
        EditorGlobals.finishActions(this.iconSelectBoxScrollPane);
        this.invalidateHierarchy();
    }

    @Override
    public final void layout() {
        Drawable background = this.style.background;
        BitmapFont font = this.style.font;
        GlyphLayout glyphLayout = Pools.obtain(GlyphLayout.class);
        float rowHeight = font.getData().capHeight - font.getData().descent * 2.0f;
        float maxWidth = 0.0f;
        for (int j = 0; j < this.items.size; ++j) {
            glyphLayout.setText(font, this.items.get(j));
            float itemWidth = glyphLayout.width;
            Drawable icon = this.icons.get(j);
            if (icon != null) {
                itemWidth += this.iconSpacing + icon.getMinWidth();
                rowHeight = Math.max(icon.getMinHeight(), rowHeight);
            }
            if (this.hints.notEmpty()) {
                glyphLayout.setText(font, this.hints.get(j));
                itemWidth += 8.0f + glyphLayout.width + 5.0f;
            }
            maxWidth = Math.max(itemWidth, maxWidth);
        }
        if (background != null) {
            this.prefHeight = Math.max(background.getTopHeight() + background.getBottomHeight() + rowHeight, background.getMinHeight());
            this.contentWidth += background.getLeftWidth() + background.getRightWidth();
        } else {
            this.prefHeight = rowHeight;
        }
        this.contentWidth = maxWidth;
        ListStyle listStyle = this.style.listStyle;
        ScrollPaneStyle scrollStyle = this.style.scrollStyle;
        this.contentWidth = Math.max(this.contentWidth, maxWidth + (scrollStyle.background == null ? 0.0f : scrollStyle.background.getLeftWidth() + scrollStyle.background.getRightWidth()) + listStyle.selection.getLeftWidth() + listStyle.selection.getRightWidth());
        if (this.isCompact) {
            this.prefWidth = background.getLeftWidth() + background.getRightWidth();
            if (this.items.notEmpty()) {
                glyphLayout.setText(font, this.items.first());
                this.prefWidth += glyphLayout.width + this.iconSpacing + this.icons.first().getMinWidth();
            }
        } else {
            this.prefWidth = this.contentWidth;
        }
        Pools.free(glyphLayout);
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        this.validate();
        Drawable background = this.disabled && this.style.backgroundDisabled != null ? this.style.backgroundDisabled : (this.iconSelectBoxScrollPane.hasParent() && this.style.backgroundOpen != null ? this.style.backgroundOpen : (this.clickListener.isOver() && this.style.backgroundOver != null ? this.style.backgroundOver : (this.style.background != null ? this.style.background : null)));
        BitmapFont font = this.style.font;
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
        String selected = this.selection.first();
        if (selected != null) {
            Drawable icon = this.disabled && this.icons.size > this.items.size ? this.icons.peek() : this.icons.get(this.items.indexOf(selected, false));
            if (icon != null) {
                if (background != null) {
                    float iconY = drawY - 2.0f + ((int)(drawHeight / 2.0f + background.getBottomHeight() - icon.getMinHeight() / 2.0f));
                    icon.draw(batch, drawX + background.getLeftWidth(), iconY, icon.getMinWidth(), icon.getMinHeight());
                    drawWidth -= background.getLeftWidth() + background.getRightWidth();
                } else {
                    float iconY = drawY - 2.0f + ((int)(drawHeight / 2.0f - icon.getMinHeight() / 2.0f));
                    icon.draw(batch, drawX, iconY, icon.getMinWidth(), icon.getMinHeight());
                }
            }
            this.textLayout.setText(font, selected, 0, selected.length(), EditorGlobals.tempColorWithAlpha(tint, parentAlpha).mul(color), drawWidth, Align.left, false, null);
            if (background != null) {
                drawX += background.getLeftWidth();
                drawHeight -= background.getBottomHeight() + background.getTopHeight();
                drawY += (int)(drawHeight / 2.0f + background.getBottomHeight() + this.textLayout.height / 2.0f);
            } else {
                drawY += (int)(drawHeight / 2.0f + this.textLayout.height / 2.0f);
            }
            if (icon != null) {
                drawX += icon.getMinWidth() + this.iconSpacing;
            }
            font.draw(batch, this.textLayout, drawX, drawY);
        }
    }

    public final String getSelected() {
        return this.selection.first();
    }

    public final void setSelected(String item) {
        if (this.items.contains(item, false)) {
            this.selection.set(item);
        } else if (this.items.notEmpty()) {
            this.selection.set(this.items.first());
        } else {
            this.selection.clear();
        }
    }

    public final int getSelectedIndex() {
        ObjectSet<String> selectedItems = this.selection.items();
        return selectedItems.isEmpty() ? -1 : this.items.indexOf(selectedItems.first(), false);
    }

    public final void setSelectedIndex(int index) {
        this.selection.set(this.items.get(index));
    }

    @Override
    public final boolean isDisabled() {
        return this.disabled;
    }

    public final void setDisabled(boolean isDisabled) {
        if (isDisabled && !this.disabled) {
            this.iconSelectBoxScrollPane.hidePopup();
        }
        this.disabled = isDisabled;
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

    protected boolean isItemDimmed(int index, String item) {
        return false;
    }

    protected boolean isItemDisabled(int index, String item) {
        return false;
    }

    public static Array<Drawable> resolveIcons(Array<String> names) {
        Array<Drawable> drawables = new Array<>(names.size);
        int count = names.size;
        for (int j = 0; j < count; ++j) {
            String name = names.get(j);
            if (name == null) {
                drawables.add(EditorGlobals.ui.emptyDrawable);
                continue;
            }
            drawables.add(EditorGlobals.skin.getDrawable(name));
        }
        return drawables;
    }

    public static final class IconSelectBoxScrollPane extends ScrollPane {
        private final IconSelectBox ownerSelectBox;

        private final Vector2 screenPosition = new Vector2();
        final IconSelectBoxList listWidget;
        private InputListener stageListener;
        private Actor previousScrollFocus;

        public IconSelectBoxScrollPane(IconSelectBox selectBox) {
            super(null, selectBox.style.scrollStyle);
            this.ownerSelectBox = selectBox;
            this.setOverscroll(false, false);
            this.setFadeScrollBars(false);
            this.setScrollingDisabled(true, true);
            this.listWidget = new IconSelectBoxList(selectBox, selectBox.style.listStyle) {
                @Override
                protected void drawItem(BitmapFont bitmapFont, Batch batch, int index, String item, float x, float y) {
                    super.drawItem(bitmapFont, batch, index, item, x, y);
                    if (selectBox.hints.isEmpty()) {
                        return;
                    }
                    String hint = selectBox.hints.get(index + 1);
                    if (hint.isEmpty()) {
                        return;
                    }
                    selectBox.textLayout.setText(bitmapFont, hint);
                    bitmapFont.setColor(PopupMenuTable.shortcutColor);
                    bitmapFont.draw(batch, hint, this.getRight() - selectBox.textLayout.width - 5.0f, y);
                }
            };
            this.listWidget.setTouchable(Touchable.disabled);
            this.setActor(this.listWidget);
            this.listWidget.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent inputEvent, float x, float y) {
                    int overIndex = listWidget.selectedIndex;
                    if (overIndex != -1) {
                        if (selectBox.isItemDisabled(overIndex, selectBox.items.get(overIndex))) {
                            inputEvent.stop();
                            return;
                        }
                        selectBox.setSelected(listWidget.getSelected());
                    }
                    hidePopup();
                }

                @Override
                public boolean mouseMoved(InputEvent inputEvent, float x, float y) {
                    listWidget.setSelectedIndex(listWidget.getItemIndexAt(y));
                    return true;
                }
            });
            this.addListener(new InputListener() {
                @Override
                public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor toActor) {
                    if (toActor == null || !isAscendantOf(toActor)) {
                        listWidget.setSelected(selectBox.getSelected());
                    }
                }
            });
            this.stageListener = new InputListener() {
                @Override
                public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                    Actor target = inputEvent.getTarget();
                    if (isAscendantOf(target)) {
                        return false;
                    }
                    listWidget.setSelected(selectBox.getSelected());
                    hidePopup();
                    return false;
                }

                @Override
                public boolean keyDown(InputEvent inputEvent, int keycode) {
                    switch (keycode) {
                        case Keys.ENTER:
                            selectBox.setSelected(listWidget.getSelected());
                        case Keys.SPACE: 
                        case Keys.ESCAPE:
                            hidePopup();
                            inputEvent.stop();
                            return true;
                    }
                    return false;
                }
            };
        }

        public void showPopup(Stage targetStage) {
            if (this.listWidget.isTouchable()) {
                return;
            }
            targetStage.addActor(this);
            targetStage.addCaptureListener(this.stageListener);
            targetStage.addListener(EditorSelectBox.keyStopListener);
            targetStage.addListener(this.listWidget.inputListener);
            this.setWidth(this.ownerSelectBox.contentWidth + 2.0f);
            this.computeStagePosition(this.screenPosition);
            this.listWidget.separatorIndices = this.ownerSelectBox.separatorIndices;
            float itemHeight = this.listWidget.itemHeight;
            float popupHeight = itemHeight * (this.ownerSelectBox.items.size - 1) + 7.0f * this.listWidget.separatorIndices.size;
            Drawable background = this.getStyle().background;
            if (background != null) {
                popupHeight += background.getTopHeight() + background.getBottomHeight();
            }
            Drawable listStyleBackground = this.listWidget.listStyle.background;
            if (listStyleBackground != null) {
                popupHeight += listStyleBackground.getTopHeight() + listStyleBackground.getBottomHeight();
            }
            float spaceBelow = this.screenPosition.y;
            float spaceAbove = targetStage.getCamera().viewportHeight - this.screenPosition.y - this.ownerSelectBox.getHeight();
            boolean isBelow = true;
            if (popupHeight > spaceBelow) {
                if (spaceAbove > spaceBelow) {
                    isBelow = false;
                    popupHeight = Math.min(popupHeight, spaceAbove);
                } else {
                    popupHeight = spaceBelow;
                }
            }
            if (isBelow) {
                this.setY(this.screenPosition.y - popupHeight);
            } else {
                this.setY(this.screenPosition.y + this.ownerSelectBox.getHeight() - this.ownerSelectBox.style.background.getBottomHeight() - 5.0f);
            }
            this.setX(this.screenPosition.x - 1.0f);
            this.setHeight(popupHeight);
            this.validate();
            this.scrollTo(0.0f, this.listWidget.getY(this.ownerSelectBox.getSelectedIndex()) - itemHeight / 2.0f, 0.0f, 0.0f, false, true);
            this.updateVisualScroll();
            this.previousScrollFocus = null;
            Actor scrollFocus = targetStage.getScrollFocus();
            if (scrollFocus != null && !scrollFocus.isDescendantOf(this)) {
                this.previousScrollFocus = scrollFocus;
            }
            targetStage.setScrollFocus(this);
            this.listWidget.setSelected(this.ownerSelectBox.getSelected());
            this.listWidget.setTouchable(Touchable.enabled);
            this.clearActions();
            this.getColor().a = 0.5f;
            if (EditorGlobals.advancedPrefs.animations) {
                this.setScale(1.0f, 0.0f);
                this.setOrigin(isBelow ? Align.top : Align.bottom);
                this.addAction(Actions.parallel(Actions.fadeIn(0.15f, Interpolation.pow2Out), Actions.scaleTo(1.0f, 1.0f, 0.2f, PopupMenuTable.showInterpolation)));
            } else {
                this.setScale(1.0f);
                this.addAction(Actions.fadeIn(0.1f, Interpolation.pow2Out));
            }
        }

        private Vector2 computeStagePosition(Vector2 position) {
            this.ownerSelectBox.localToStageCoordinates(position.set(0.0f, 0.0f));
            if (position.x + this.getWidth() > EditorGlobals.stage.getWidth()) {
                position.x -= this.getWidth() - this.ownerSelectBox.getWidth() - 1.0f;
            }
            return position;
        }

        public void hidePopup() {
            if (!this.listWidget.isTouchable() || !this.hasParent()) {
                return;
            }
            this.listWidget.setTouchable(Touchable.disabled);
            Stage currentStage = this.getStage();
            if (currentStage != null) {
                currentStage.removeCaptureListener(this.stageListener);
                currentStage.removeListener(EditorSelectBox.keyStopListener);
                currentStage.removeListener(this.listWidget.inputListener);
                if (this.previousScrollFocus != null && this.previousScrollFocus.getStage() == null) {
                    this.previousScrollFocus = null;
                }
                Actor scrollFocus = currentStage.getScrollFocus();
                if (scrollFocus == null || this.isAscendantOf(scrollFocus)) {
                    currentStage.setScrollFocus(this.previousScrollFocus);
                }
            }
            this.clearActions();
            this.getColor().a = 1.0f;
            this.setScale(1.0f);
            if (EditorGlobals.advancedPrefs.animations) {
                float duration = 0.2f;
                this.addAction(Actions.sequence(Actions.parallel(Actions.alpha(0.25f, duration, Interpolation.fade), Actions.scaleTo(1.0f, 0.0f, duration, PopupMenuTable.hideInterpolation)), Actions.removeActor()));
            } else {
                this.addAction(Actions.sequence(Actions.fadeOut(0.1f, Interpolation.pow2Out), Actions.removeActor()));
            }
        }

        @Override
        public void draw(Batch batch, float parentAlpha) {
            if (!this.computeStagePosition(IconSelectBox.tempPosition).equals(this.screenPosition)) {
                this.hidePopup();
            }
            super.draw(batch, parentAlpha);
        }

        @Override
        public void act(float delta) {
            super.act(delta);
            this.toFront();
        }

        @Override
        public void setStage(Stage newStage) {
            Stage oldStage = this.getStage();
            if (oldStage != null) {
                oldStage.removeCaptureListener(this.stageListener);
                oldStage.removeListener(EditorSelectBox.keyStopListener);
                oldStage.removeListener(this.listWidget.inputListener);
            }
            super.setStage(newStage);
        }
    }
}
