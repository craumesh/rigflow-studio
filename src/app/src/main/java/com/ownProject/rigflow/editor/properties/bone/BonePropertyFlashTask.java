package com.ownProject.rigflow.editor.properties.bone;

import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.utils.Timer.Task;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.hotkey.HotkeyTooltip;

public final class BonePropertyFlashTask extends Task {
    @Override
    public void run() {
        if (HotkeyTooltip.showTooltip == null) {
            return;
        }
        Table table = HotkeyTooltip.showTooltip.table;
        EditorGlobals.stage.addActor(table);
        HotkeyTooltip.shown.add(HotkeyTooltip.showTooltip);
        float duration = EditorGlobals.advancedPrefs.animations ? (HotkeyTooltip.currentDelay > 0.0f ? 0.25f : 0.15f) : 0.1f;
        table.getColor().a = 0.2f;
        table.setScale(0.05f);
        table.clearActions();
        table.addAction(Actions.parallel(Actions.fadeIn(duration, Interpolation.fade), Actions.scaleTo(1.0f, 1.0f, duration, Interpolation.fade)));
        table.toFront();
        if (!HotkeyTooltip.showTooltip.isAlwaysShown) {
            HotkeyTooltip.currentDelay = 0.0f;
            HotkeyTooltip.resetTask.cancel();
        }
    }
}

