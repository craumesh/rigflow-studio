package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.GhostingPrefs;
import com.ownProject.rigflow.editor.dopesheet.DopesheetHeaderBar;

public final class GhostingMotionBeforeChangeListener extends ChangeListener {
    private GhostingPrefs ghostingPrefs;
    private DopesheetHeaderBar headerBar;

    public GhostingMotionBeforeChangeListener(DopesheetHeaderBar dopesheetHeaderBar, GhostingPrefs prefs) {
        this.headerBar = dopesheetHeaderBar;
        this.ghostingPrefs = prefs;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        this.ghostingPrefs.motionVectorsBeforeStep = this.headerBar.motionVectorsBeforeSlider.value;
    }
}

