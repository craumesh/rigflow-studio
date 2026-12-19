package com.ownProject.rigflow.editor.ui.tooltip;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Disableable;
import com.badlogic.gdx.utils.Align;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.menu.PopupMenuTable;
import com.ownProject.rigflow.editor.ui.pane.EditorPane;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;

public class HoverTooltipListener extends InputListener {
    public final ScrollPane scrollPane;
    public final Container container;
    public final Table table;
    private final InputListener dismissListener;
    private Actor anchor;
    private boolean isShown;
    private boolean isHidden;
    public float offsetX;

    private Boolean isBelow;

    public HoverTooltipListener(Actor anchorActor, boolean toggleOnClick) {
        this.anchor = anchorActor;
        this.table = new Table(EditorGlobals.skin);
        this.table.pad(4.0f);
        this.scrollPane = new EditorScrollPane(this.table);
        this.scrollPane.setScrollingDisabled(true, false);
        this.container = new Container(this.scrollPane) {
            @Override
            public void act(float delta) {
                super.act(delta);
                Stage stage = this.getStage();
                if (stage == null) {
                    return;
                }
                if (anchorActor.getStage() == null) {
                    hidePopup();
                    return;
                }
                updatePosition();
            }
        };
        this.container.setTransform(true);
        this.container.setTouchable(Touchable.enabled);
        this.container.setBackground(EditorGlobals.skin.getDrawable("selectBox-list"));
        this.container.fill().pad(2.0f, 2.0f, 10.0f, 9.0f);
        if (anchorActor instanceof Button) {
            ((Button)anchorActor).setProgrammaticChangeEvents(false);
        }
        if (toggleOnClick) {
            anchorActor.addListener(new ClickListener() {
                @Override
                public void clicked(InputEvent inputEvent, float x, float y) {
                    if (anchorActor instanceof Disableable && ((Disableable)anchorActor).isDisabled()) {
                        return;
                    }
                    if (!container.hasParent()) {
                        showPopup();
                    } else {
                        hidePopup();
                    }
                }
            });
        }
        this.dismissListener = new InputListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                Actor target = inputEvent.getTarget();
                if (anchorActor.isAscendantOf(target)) {
                    return false;
                }
                if (container.isAscendantOf(target)) {
                    return false;
                }
                hidePopup();
                return false;
            }

            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (keycode == Keys.ESCAPE || keycode == Keys.SPACE || keycode == Keys.ENTER) {
                    hidePopup();
                    inputEvent.stop();
                    return true;
                }
                return false;
            }
        };
    }

    protected void updatePosition() {
        Vector2 actorPos = this.anchor.localToStageCoordinates(EditorGlobals.tempVec2A.set(0.0f, 0.0f));
        float actorHeight = this.anchor.getHeight();
        float popupHeight = this.getPopupHeight();
        float spaceBelow = actorPos.y - 7.0f;
        float spaceAbove = EditorGlobals.stage.getCamera().viewportHeight - actorPos.y - actorHeight - 7.0f;
        boolean isClamped = false;
        float height = this.container.getPrefHeight();
        if (popupHeight > spaceBelow && spaceAbove <= popupHeight) {
            height = popupHeight = Math.max(spaceAbove, spaceBelow);
            isClamped = true;
        }
        this.scrollPane.setForceScroll(false, isClamped);
        this.container.setHeight(height);
        this.container.validate();
        this.container.setWidth(this.container.getPrefWidth());
        if (popupHeight <= spaceBelow) {
            this.container.setY(actorPos.y - this.container.getHeight());
            this.container.setOrigin(Align.top);
            if (this.isBelow == null || !this.isBelow) {
                this.isBelow = Boolean.TRUE;
                this.onShowBelow();
            }
        } else {
            this.container.setY(actorPos.y + actorHeight - 8.0f);
            this.container.setOrigin(Align.bottom);
            if (this.isBelow == null || this.isBelow) {
                this.isBelow = Boolean.FALSE;
                this.onShowAbove();
            }
        }
        EditorPane editorPane = EditorPane.findParentPane(this.anchor);
        float paneRight = editorPane.localToStageCoordinates(EditorGlobals.tempVec2B.set(editorPane.getWidth(), 0.0f)).x + 5.0f;
        if (actorPos.x + this.container.getWidth() > paneRight) {
            this.container.setX(paneRight - this.container.getWidth() + this.offsetX);
        } else {
            this.container.setX(actorPos.x - 1.0f + this.offsetX);
        }
        this.container.setVisible(actorPos.x + 7.0f < paneRight);
    }

    protected float getPopupHeight() {
        return this.container.getPrefHeight();
    }

    protected void onShowAbove() {
    }

    protected void onShowBelow() {
    }

    public void showPopup() {
        if (this.isShown) {
            return;
        }
        this.isShown = true;
        this.isHidden = false;
        if (this.anchor instanceof Button) {
            ((Button)this.anchor).setChecked(true);
        }
        EditorGlobals.stage.removeCaptureListener(this.dismissListener);
        EditorGlobals.stage.addCaptureListener(this.dismissListener);
        EditorGlobals.stage.addActor(this.container);
        this.container.clearActions();
        this.container.getColor().a = 0.0f;
        if (EditorGlobals.advancedPrefs.animations) {
            this.container.setScale(1.0f, 0.0f);
            this.container.addAction(Actions.parallel(Actions.fadeIn(0.15f, Interpolation.pow2Out), Actions.scaleTo(1.0f, 1.0f, 0.2f, PopupMenuTable.showInterpolation)));
        } else {
            this.container.setScale(1.0f);
            this.container.addAction(Actions.fadeIn(0.1f, Interpolation.pow2Out));
        }
    }

    public void hidePopup() {
        if (this.isHidden) {
            return;
        }
        this.isHidden = true;
        this.isShown = false;
        if (this.anchor instanceof Button) {
            ((Button)this.anchor).setChecked(false);
        }
        EditorGlobals.stage.removeCaptureListener(this.dismissListener);
        this.container.clearActions();
        this.container.getColor().a = 1.0f;
        this.container.setScale(1.0f);
        if (EditorGlobals.advancedPrefs.animations) {
            float duration = 0.2f;
            this.container.addAction(Actions.sequence(Actions.parallel(Actions.alpha(0.4f, duration, Interpolation.fade), Actions.scaleTo(1.0f, 0.0f, duration, PopupMenuTable.hideInterpolation)), Actions.removeActor()));
        } else {
            this.container.addAction(Actions.sequence(Actions.fadeOut(0.1f, Interpolation.pow2Out), Actions.removeActor()));
        }
    }
}

