package org.rigflow.editor.dopesheet;

import org.rigflow.editor.app.EditorGlobals;

public final class UpdateRepeatButtonTask implements Runnable {

    @Override
    public void run() {
        EditorGlobals.ui.dopesheet.dopesheet.timeline.updateRepeatButton();
    }
}

