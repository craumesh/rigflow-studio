package org.rigflow.editor.properties.event;

import org.rigflow.editor.model.EventModel;
import org.rigflow.editor.ui.widget.LabeledDrawable;

public final class EventAudioIconDrawable extends LabeledDrawable {
    private EventModel eventModel;

    public EventAudioIconDrawable(String iconName, EventModel event) {
        super(iconName);
        this.eventModel = event;
    }

    @Override
    public String getOverlayIconName() {
        if (this.eventModel.audioFile == null) {
            return "icon-overlay-missing";
        }
        return this.eventModel.audioFile.loadFailed ? "icon-overlay-failed" : null;
    }
}

