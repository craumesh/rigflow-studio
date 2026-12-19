package org.rigflow.editor.properties.bone;

import com.badlogic.gdx.utils.Timer.Task;
import org.rigflow.editor.hotkey.HotkeyTooltip;

public final class ResetHotkeyTooltipDelayTask extends Task {
    @Override
    public void run() {
        HotkeyTooltip.currentDelay = 2.0f;
    }
}

