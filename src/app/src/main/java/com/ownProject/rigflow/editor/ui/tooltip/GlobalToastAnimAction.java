package com.ownProject.rigflow.editor.ui.tooltip;

import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class GlobalToastAnimAction extends TemporalAction {
    private Cell cell;
    private float startPadTop;
    private float endPadTop;
    private float startHeight;
    private float endHeight;
    private Table table;
    private boolean restoreOnEnd;

    public GlobalToastAnimAction(float duration, Cell cell, float fromPadTop, float toPadTop, float fromHeight, float toHeight, Table table, boolean shouldRestore) {
        super(duration);
        this.cell = cell;
        this.startPadTop = fromPadTop;
        this.endPadTop = toPadTop;
        this.startHeight = fromHeight;
        this.endHeight = toHeight;
        this.table = table;
        this.restoreOnEnd = shouldRestore;
    }

    @Override
    public void update(float percent) {
        this.cell.padTop(EditorGlobals.round(Interpolation.fade.apply(this.startPadTop, this.endPadTop, percent)));
        this.cell.height(EditorGlobals.round(Interpolation.fade.apply(this.startHeight, this.endHeight, percent)));
        this.table.invalidateHierarchy();
    }

    @Override
    public void end() {
        if (this.restoreOnEnd) {
            this.cell.height(Value.prefHeight);
            this.table.setClip(false);
        }
    }
}

