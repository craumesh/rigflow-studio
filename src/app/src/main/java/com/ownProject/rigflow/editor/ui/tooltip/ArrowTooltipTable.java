package com.ownProject.rigflow.editor.ui.tooltip;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.Disableable;
import com.badlogic.gdx.utils.Align;
import com.ownProject.rigflow.editor.Prefs;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class ArrowTooltipTable extends Table implements Disableable {
    private String prefName;
    Actor target;
    int offsetX;
    int offsetY;
    boolean hasBeenShown;
    boolean isHiding;

    public ArrowTooltipTable(String pref, String text, Actor targetActor, boolean pointLeft, int x, int y) {
        super(EditorGlobals.skin);
        this.prefName = pref;
        this.target = targetActor;
        this.offsetX = x;
        this.offsetY = y;
        this.setBackground("bg-tooltipArrow" + (pointLeft ? "Left" : "Right"));
        this.defaults().left().pad(-4.0f, 0.0f, -1.0f, 0.0f);
        Label label = new Label(text, EditorGlobals.skin, "tooltip");
        label.setTouchable(Touchable.disabled);
        this.add(label);
        this.pack();
        this.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                if (isHiding) {
                    remove();
                    return;
                }
                isHiding = true;
                clearActions();
                addAction(Actions.sequence(Actions.delay(0.2f), Actions.alpha(0.0f, 0.6f, null), Actions.removeActor()));
            }
        });
        try {
            Object prefValue = Prefs.class.getField(pref).get(EditorGlobals.prefs);
            this.hasBeenShown = prefValue != null && !(Boolean)prefValue;
        }
        catch (Throwable e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void act(float delta) {
        if (EditorGlobals.ui.welcomeScreen.showing) {
            return;
        }
        super.act(delta);
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        if (EditorGlobals.ui.welcomeScreen.showing) {
            return;
        }
        super.draw(batch, parentAlpha);
    }

    public void show() {
        if (this.hasBeenShown) {
            return;
        }
        Actions.visible(false);
        this.getColor().a = 0.0f;
        this.addAction(new Action() {
            @Override
            public boolean act(float delta) {
                Vector2 stagePosition = ArrowTooltipTable.this.target.localToStageCoordinates(EditorGlobals.tempVec2(0.0f, 0.0f));
                setPosition(stagePosition.x + offsetX, stagePosition.y + offsetY);
                return false;
            }
        });
        this.addAction(Actions.sequence(Actions.delay(4.0f), new Action() {
            @Override
            public boolean act(float delta) {
                Actions.visible(true);
                hasBeenShown = true;
                return true;
            }
        }, Actions.fadeIn(2.0f, Interpolation.pow2In)));
        this.addAction(Actions.sequence(Actions.delay(300.0f), new Action() {
            @Override
            public boolean act(float delta) {
                hide(false);
                return true;
            }
        }));
        EditorGlobals.stage.addActor(this);
    }

    public void hide(boolean rememberDismissal) {
        if (this.isHiding) {
            this.remove();
            return;
        }
        this.isHiding = true;
        this.clearActions();
        this.setOrigin(Align.center);
        float fadeDuration = 0.3f;
        this.addAction(Actions.sequence(Actions.alpha(0.0f, fadeDuration, null), Actions.removeActor()));
        if (rememberDismissal) {
            try {
                Prefs.class.getField(this.prefName).set(EditorGlobals.prefs, Boolean.FALSE);
                EditorGlobals.prefs.save();
            }
            catch (Throwable e) {
                throw new RuntimeException(e);
            }
        }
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
