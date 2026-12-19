package com.ownProject.rigflow.editor.ui.settings;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.io.File;

public final class SettingsDialogOpenButton extends ImageTextButton {
    public SettingsDialogOpenButton(String fileName) {
        super(EditorGlobals.localize("Open"), EditorGlobals.skin, "browseButton");
        this.setDisabled(!EditorGlobals.getUserDataFile(fileName).exists());
        this.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                File file = EditorGlobals.getUserDataFile(fileName);
                if (!file.exists()) {
                    return;
                }
                EditorGlobals.openInDesktop(file);
            }
        });
    }
}

