package org.rigflow.editor.viewport;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import org.rigflow.editor.GhostingPrefs;
import org.rigflow.editor.dopesheet.DopesheetHeaderBar;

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

