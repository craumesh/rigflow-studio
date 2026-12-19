package com.ownProject.rigflow.editor.dopesheet;

import com.ownProject.rigflow.editor.app.EditorGlobals;

public final class UpdateRepeatButtonTask implements Runnable {

    @Override
    public void run() {
        EditorGlobals.ui.dopesheet.dopesheet.timeline.updateRepeatButton();
    }
}

