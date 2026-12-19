package com.ownProject.rigflow.editor.ui.menu;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Align;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class MainMenuSection extends Table {
    public boolean isOpening;
    private Button anchorButton;
    public Actor anchorActor;
    public final Action openedAction;
    final PopupMenuTable parentMenu;

    public MainMenuSection(PopupMenuTable parentMenu) {
        super(EditorGlobals.skin);
        this.parentMenu = parentMenu;
        this.openedAction = new Action() {
            @Override
            public boolean act(float delta) {
                isOpening = false;
                return true;
            }
        };
        this.addListener(new InputListener() {
            @Override
            public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
                if (MainMenuSection.this.parentMenu.isHidden) {
                    return;
                }
                if (!isOpening) {
                    clearActions();
                    getColor().a = 1.0f;
                    setScale(1.0f);
                }
            }

            @Override
            public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
                if (MainMenuSection.this.parentMenu.isHidden) {
                    return;
                }
                clearActions();
                isOpening = false;
                hideAfter(1.25f);
            }
        });
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        if (this.anchorActor != null) {
            this.anchorActor.localToStageCoordinates(PopupMenuTable.stagePosition.set(0.0f, 0.0f));
            this.setPosition(PopupMenuTable.stagePosition.x, PopupMenuTable.stagePosition.y - this.getHeight());
        } else if (this.anchorButton != null) {
            this.parentMenu.localToStageCoordinates(PopupMenuTable.stagePosition.set(this.parentMenu.getWidth() - 4.0f, this.anchorButton.getTop() - this.getHeight() + 3.0f));
            PopupMenuTable.stagePosition.y = Math.max(0.0f, PopupMenuTable.stagePosition.y);
            if (PopupMenuTable.stagePosition.y + this.getHeight() > EditorGlobals.stage.getHeight() - EditorGlobals.ui.titleBarPanel.getHeight()) {
                PopupMenuTable.stagePosition.y = EditorGlobals.stage.getHeight() - EditorGlobals.ui.titleBarPanel.getHeight() - this.getHeight();
            }
            this.setPosition(PopupMenuTable.stagePosition.x, PopupMenuTable.stagePosition.y);
        }
        super.draw(batch, parentAlpha);
    }

    public void showForButton(Button button) {
        this.anchorButton = button;
        if (this.isOpening) {
            return;
        }
        this.setTouchable(Touchable.enabled);
        this.clearActions();
        if (this.hasParent()) {
            this.getColor().a = 1.0f;
            this.setScale(1.0f);
            return;
        }
        this.isOpening = true;
        EditorGlobals.stage.addActor(this);
        if (EditorGlobals.advancedPrefs.animations) {
            this.getColor().a = 1.0f;
            this.setOrigin(Align.left);
            this.setScale(0.0f, 1.0f);
            this.addAction(Actions.sequence(Actions.delay(0.2f), Actions.scaleTo(1.0f, 1.0f, 0.1f, PopupMenuTable.submenuInterpolation), this.openedAction));
        } else {
            this.getColor().a = 0.0f;
            float fadeDuration = 0.1f;
            this.addAction(Actions.sequence(Actions.delay(0.2f), Actions.alpha(1.0f, fadeDuration, null), this.openedAction));
        }
    }

    public void hideAfter(float delay) {
        if (!this.hasParent()) {
            return;
        }
        if (EditorGlobals.advancedPrefs.animations) {
            this.setOrigin(Align.left);
            this.addAction(Actions.sequence(Actions.delay(delay), Actions.parallel(Actions.scaleTo(0.0f, 1.0f, 0.2f, PopupMenuTable.hideInterpolation), Actions.alpha(0.5f, 0.3f, null)), this.openedAction, Actions.removeActor()));
        } else {
            this.addAction(Actions.sequence(Actions.delay(delay), Actions.alpha(0.0f, 0.1f, null), this.openedAction, Actions.removeActor()));
        }
    }
}

