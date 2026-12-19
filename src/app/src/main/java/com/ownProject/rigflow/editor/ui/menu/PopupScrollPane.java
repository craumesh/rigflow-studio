package com.ownProject.rigflow.editor.ui.menu;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Align;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.widget.IconListWidget;
import com.ownProject.rigflow.editor.ui.widget.MultiSelectList;

public final class PopupScrollPane extends ScrollPane {
    private final IconListWidget selectBox;

    private final Vector2 screenPosition;
    public final MultiSelectList multiSelectList;
    private InputListener hideListener;
    private Actor previousScrollFocus;
    final IconListWidget ownerList;

    public PopupScrollPane(IconListWidget selectBox) {
        super(null, selectBox.style.scrollStyle);
        this.ownerList = selectBox;
        this.screenPosition = new Vector2();
        this.selectBox = selectBox;
        this.setOverscroll(false, false);
        this.setFadeScrollBars(false);
        this.setScrollingDisabled(true, false);
        this.multiSelectList = new PopupSelectList(this, selectBox.style.listStyle);
        this.multiSelectList.setTouchable(Touchable.disabled);
        this.setActor(this.multiSelectList);
        this.multiSelectList.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                selectBox.selection.choose(multiSelectList.selection.first());
                hidePopup();
            }

            @Override
            public boolean mouseMoved(InputEvent inputEvent, float x, float y) {
                int index = Math.min(selectBox.items.size - 1, (int)((multiSelectList.getHeight() - y) / multiSelectList.itemHeight));
                if (index < -1 || index >= multiSelectList.items.size) {
                    throw new IllegalArgumentException("index must be >= -1 and < " + multiSelectList.items.size + ": " + index);
                }
                if (index == -1) {
                    multiSelectList.selection.clear();
                } else {
                    multiSelectList.selection.set(multiSelectList.items.get(index));
                }
                return true;
            }
        });
        this.addListener(new InputListener() {
            @Override
            public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor toActor) {
                if (toActor == null || !isAscendantOf(toActor)) {
                    multiSelectList.selection.set(selectBox.selection.first());
                }
            }
        });
        this.hideListener = new InputListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                Actor target = inputEvent.getTarget();
                if (isAscendantOf(target)) {
                    return false;
                }
                multiSelectList.selection.set(selectBox.selection.first());
                hidePopup();
                return false;
            }

            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (keycode == Keys.ESCAPE || keycode == Keys.SPACE || keycode == Keys.ENTER) {
                    hidePopup();
                }
                return false;
            }
        };
    }

    public void show(Stage stage) {
        if (this.multiSelectList.isTouchable()) {
            return;
        }
        stage.removeCaptureListener(this.hideListener);
        stage.addCaptureListener(this.hideListener);
        stage.addActor(this);
        this.selectBox.localToStageCoordinates(this.screenPosition.set(0.0f, 0.0f));
        float itemHeight = this.multiSelectList.itemHeight;
        float popupHeight = itemHeight * this.selectBox.items.size;
        Drawable background = this.getStyle().background;
        if (background != null) {
            popupHeight += background.getTopHeight() + background.getBottomHeight();
        }
        Drawable styleBackground = this.multiSelectList.style.background;
        if (styleBackground != null) {
            popupHeight += styleBackground.getTopHeight() + styleBackground.getBottomHeight();
        }
        float heightBelow = this.screenPosition.y;
        float heightAbove = stage.getCamera().viewportHeight - this.screenPosition.y - this.selectBox.getHeight();
        boolean isBelow = true;
        if (popupHeight > heightBelow) {
            if (heightAbove > heightBelow) {
                isBelow = false;
                popupHeight = Math.min(popupHeight, heightAbove);
            } else {
                popupHeight = heightBelow;
            }
        }
        if (isBelow) {
            this.setY(this.screenPosition.y - popupHeight);
        } else {
            this.setY(this.screenPosition.y + this.selectBox.getHeight());
        }
        this.setX(this.screenPosition.x);
        this.setHeight(popupHeight);
        this.validate();
        heightBelow = Math.max(this.getPrefWidth(), this.selectBox.getWidth());
        if (this.getPrefHeight() > popupHeight) {
            heightBelow += this.getScrollBarWidth();
        }
        if (background != null) {
            heightBelow += Math.max(0.0f, background.getRightWidth() - background.getLeftWidth());
        }
        this.setWidth(heightBelow);
        this.validate();
        this.scrollTo(0.0f, this.multiSelectList.getHeight() - this.selectBox.getSelectedIndex() * itemHeight - itemHeight / 2.0f, 0.0f, 0.0f, true, true);
        this.updateVisualScroll();
        this.previousScrollFocus = null;
        Actor scrollFocus = stage.getScrollFocus();
        if (scrollFocus != null && !scrollFocus.isDescendantOf(this)) {
            this.previousScrollFocus = scrollFocus;
        }
        stage.setScrollFocus(this);
        this.multiSelectList.selection.set(this.selectBox.selection.first());
        this.multiSelectList.setTouchable(Touchable.enabled);
        this.clearActions();
        this.getColor().a = 0.0f;
        if (EditorGlobals.advancedPrefs.animations) {
            this.setScale(1.0f, 0.0f);
            this.setOrigin(isBelow ? Align.top : Align.bottom);
            this.addAction(Actions.parallel(Actions.fadeIn(0.15f, Interpolation.pow2Out), Actions.scaleTo(1.0f, 1.0f, 0.2f, PopupMenuTable.showInterpolation)));
        } else {
            this.setScale(1.0f);
            this.addAction(Actions.fadeIn(0.1f, Interpolation.pow2Out));
        }
    }

    public void hidePopup() {
        if (!this.multiSelectList.isTouchable() || !this.hasParent()) {
            return;
        }
        this.multiSelectList.setTouchable(Touchable.disabled);
        Stage currentStage = this.getStage();
        if (currentStage != null) {
            currentStage.removeCaptureListener(this.hideListener);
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
            this.addAction(Actions.sequence(Actions.parallel(Actions.alpha(0.4f, duration, Interpolation.fade), Actions.scaleTo(1.0f, 0.0f, duration, PopupMenuTable.hideInterpolation)), Actions.removeActor()));
        } else {
            this.addAction(Actions.sequence(Actions.fadeOut(0.1f, Interpolation.pow2Out), Actions.removeActor()));
        }
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        this.selectBox.localToStageCoordinates(IconListWidget.tempPosition.set(0.0f, 0.0f));
        if (!IconListWidget.tempPosition.equals(this.screenPosition)) {
            this.hidePopup();
        }
        super.draw(batch, parentAlpha);
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        this.toFront();
    }
}

