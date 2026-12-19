package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.BackgroundType;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.settings.BackgroundSettingsEntry;
import com.ownProject.rigflow.editor.ui.settings.SettingsDialog;

public final class BackgroundTypeChangeListener extends ChangeListener {
    private BackgroundSettingsEntry backgroundSettingsEntry;

    public BackgroundTypeChangeListener(BackgroundSettingsEntry backgroundSettingsEntry) {
        this.backgroundSettingsEntry = backgroundSettingsEntry;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        this.backgroundSettingsEntry.colorButtonCell.setActor(EditorGlobals.advancedPrefs.bgType == BackgroundType.solid ? null : this.backgroundSettingsEntry.typeColorButton);
        this.backgroundSettingsEntry.sizeSliderCell.setActor(EditorGlobals.advancedPrefs.bgType == BackgroundType.solid ? null : this.backgroundSettingsEntry.sizeSlider);
        if (!this.backgroundSettingsEntry.updating && SettingsDialog.settingsDialog != null) {
            SettingsDialog.settingsDialog.rebuildEntries();
        }
    }
}

