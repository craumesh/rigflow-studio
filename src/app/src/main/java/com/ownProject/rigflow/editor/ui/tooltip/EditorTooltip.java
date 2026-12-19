package com.ownProject.rigflow.editor.ui.tooltip;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Event;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputEvent.Type;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.ownProject.rigflow.editor.hotkey.HotkeyTooltip;

public final class EditorTooltip extends InputListener {
    private final String text;
    private final String hotkey;
    public boolean alwaysShow;

    public EditorTooltip(Actor actor, String text) {
        this.text = text;
        this.hotkey = null;
        actor.addListener(this);
    }

    public EditorTooltip(Actor actor, String text, String hotkey) {
        this.text = text;
        this.hotkey = hotkey;
        actor.addListener(this);
    }

    @Override
    public boolean handle(Event event) {
        if (!(event instanceof InputEvent)) {
            return false;
        }
        InputEvent tooltip = (InputEvent)event;
        if (tooltip.getType() == Type.mouseMoved) {
            Actor listenerActor = tooltip.getListenerActor();
            listenerActor.removeListener(this);
            HotkeyTooltip hotkeyTooltip = new HotkeyTooltip(this.text, this.hotkey);
            hotkeyTooltip.isAlwaysShown = this.alwaysShow;
            listenerActor.addListener(hotkeyTooltip);
        }
        return false;
    }
}

