package org.rigflow.editor.dopesheet;

import org.rigflow.editor.app.EditorGlobals;

public final class AudioPanelDopesheetTimeline extends DopesheetTimeline {

    public AudioPanelDopesheetTimeline(Dopesheet parentDopesheet) {
        super(parentDopesheet);
    }

    @Override
    public void setCurrentFrame(float frame) {
        EditorGlobals.ui.dopesheet.dopesheet.timeline.setCurrentFrame(frame);
    }
}

