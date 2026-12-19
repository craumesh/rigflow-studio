package com.ownProject.rigflow.editor.properties.bone;

import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.hotkey.HotkeyTooltip;

public final class HotkeyTooltipTable extends Table {
    private HotkeyTooltip tooltip;

    public HotkeyTooltipTable(HotkeyTooltip tooltip, Skin skin) {
        super(skin);
        this.tooltip = tooltip;
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        if (this.tooltip.targetActor != null && this.tooltip.targetActor.getStage() == null) {
            this.remove();
        }
    }
}

