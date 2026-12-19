package com.ownProject.rigflow.editor.hotkey;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Timer;
import com.badlogic.gdx.utils.Timer.Task;
import com.ownProject.rigflow.editor.Editor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.properties.bone.BonePropertyFlashTask;
import com.ownProject.rigflow.editor.properties.bone.HotkeyTooltipTable;
import com.ownProject.rigflow.editor.properties.bone.ResetHotkeyTooltipDelayTask;

public final class HotkeyTooltip extends InputListener {
    public static float currentDelay = 2.0f;
    public static final Task resetTask = new ResetHotkeyTooltipDelayTask();
    public static HotkeyTooltip showTooltip;
    private static Task showTask = new BonePropertyFlashTask();
    public static final Array<HotkeyTooltip> shown = new Array<>();
    public final Table table;
    private final Label tooltipLabel;
    private final Cell<Label> cell;
    public Actor targetActor;
    public boolean isAlwaysShown;
    public float delayScale = 1.0f;

    public HotkeyTooltip(String text) {
        this(text, null);
    }

    public HotkeyTooltip(String text, String actionName) {
        this(text, actionName, 330.0f);
    }

    public HotkeyTooltip(String text, String actionName, float maxWidth) {
        float scaledMaxWidth = EditorGlobals.scaleCeil(maxWidth);
        this.tooltipLabel = new Label(text, EditorGlobals.skin, "tooltip");
        this.tooltipLabel.setWrap(true);
        this.tooltipLabel.setWidth(scaledMaxWidth);
        this.tooltipLabel.validate();
        this.table = new HotkeyTooltipTable(this, EditorGlobals.skin);
        this.table.setTransform(true);
        this.table.setBackground("bg-tooltip");
        this.table.setTouchable(Touchable.disabled);
        this.table.defaults().left().pad(-4.0f, 0.0f, -1.0f, 0.0f);
        this.cell = this.table.add(this.tooltipLabel).minWidth(EditorGlobals.ceilSnap(this.tooltipLabel.getGlyphLayout().width)).maxWidth(scaledMaxWidth);
        if (actionName != null) {
            if (actionName.startsWith("!")) {
                String hotkeyText = actionName.substring(1);
                if (EditorGlobals.isMac) {
                    hotkeyText = hotkeyText.replace("Ctrl", "Cmd");
                }
                this.table.row();
                this.table.add(EditorGlobals.localize("Hotkey") + ": " + hotkeyText, "tooltipHotkey");
            } else {
                if (EditorGlobals.editor.hotkeyManager.getAction(actionName) == null) {
                    throw new RuntimeException("Missing tooltip action: " + actionName);
                }
                Array<String> shortcuts = EditorGlobals.editor.hotkeyManager.getShortcuts(actionName);
                if (shortcuts.notEmpty()) {
                    this.table.row();
                    this.table.add(EditorGlobals.localize("Hotkey") + ": " + shortcuts.toString("\n" + EditorGlobals.localize("Hotkey") + ": "), "tooltipHotkey");
                }
            }
        }
        this.table.pack();
    }

    public void setText(String text) {
        Label label = this.tooltipLabel;
        if (label.getText().toString().equals(text)) {
            return;
        }
        label.setText(text);
        label.setWidth(this.cell.getMaxWidth());
        label.validate();
        this.cell.minWidth(label.getGlyphLayout().width);
        this.table.invalidate();
        this.table.pack();
    }

    @Override
    public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
        if (this.isAlwaysShown) {
            this.table.toFront();
            return false;
        }
        showTask.cancel();
        showTooltip = null;
        if (this.table.remove()) {
            resetTask.cancel();
        }
        resetTask.run();
        return false;
    }

    @Override
    public boolean mouseMoved(InputEvent inputEvent, float x, float y) {
        this.setContainerPosition(inputEvent.getListenerActor(), x, y);
        return true;
    }

    private void setContainerPosition(Actor actor, float x, float y) {
        this.targetActor = actor;
        Vector2 stagePos = actor.localToStageCoordinates(EditorGlobals.tempVec2(x, y + 12.0f));
        if (stagePos.x < 7.0f) {
            stagePos.x = 7.0f;
        }
        if (stagePos.x + this.table.getWidth() > EditorGlobals.stage.getWidth() - 7.0f) {
            stagePos.x = EditorGlobals.stage.getWidth() - 7.0f - this.table.getWidth();
        }
        if (stagePos.y + this.table.getHeight() > EditorGlobals.stage.getHeight() - 7.0f) {
            stagePos.y = EditorGlobals.stage.getHeight() - 7.0f - this.table.getHeight();
        }
        this.table.setPosition(stagePos.x, stagePos.y);
        stagePos = actor.localToStageCoordinates(EditorGlobals.tempVec2(actor.getWidth() / 2.0f, actor.getHeight() / 2.0f));
        stagePos.sub(this.table.getX(), this.table.getY());
        this.table.setOrigin(stagePos.x, stagePos.y);
    }

    @Override
    public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor fromActor) {
        if (pointer != -1) {
            return;
        }
        if (Gdx.input.isTouched()) {
            return;
        }
        Actor listenerActor = inputEvent.getListenerActor();
        if (fromActor != null && fromActor.isDescendantOf(listenerActor)) {
            return;
        }
        this.setContainerPosition(listenerActor, x, y);
        this.table.setScale(2.0f);
        showTooltip = this;
        showTask.cancel();
        if (EditorGlobals.advancedPrefs.tooltips && currentDelay == 0.0f || this.isAlwaysShown) {
            showTask.run();
        } else if (EditorGlobals.advancedPrefs.tooltips) {
            Timer.schedule(showTask, currentDelay * this.delayScale);
        }
    }

    @Override
    public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor toActor) {
        if (toActor != null && toActor.isDescendantOf(inputEvent.getListenerActor())) {
            return;
        }
        this.hide();
    }

    private void hide() {
        showTooltip = null;
        showTask.cancel();
        if (this.table.hasParent()) {
            shown.removeValue(this, true);
            this.table.addAction(Actions.sequence(Actions.parallel(Actions.alpha(0.2f, 0.2f, Interpolation.fade), Actions.scaleTo(0.05f, 0.05f, 0.2f, Interpolation.fade)), Actions.removeActor()));
            resetTask.cancel();
            Timer.schedule(resetTask, 1.5f);
        }
    }

    public static void showInstantly() {
        currentDelay = 0.0f;
        showTask.run();
        showTask.cancel();
    }

    public static void hideIfOutsideWindow() {
        if (showTooltip == null) {
            return;
        }
        if (!Editor.window.isInsideWindow()) {
            showTooltip.hide();
        }
    }
}

