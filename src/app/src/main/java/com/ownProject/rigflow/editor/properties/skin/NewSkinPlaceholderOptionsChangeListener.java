package com.ownProject.rigflow.editor.properties.skin;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.ui.dialog.NewSkinPlaceholderDialog;

public final class NewSkinPlaceholderOptionsChangeListener extends ChangeListener {
    private NewSkinPlaceholderDialog dialog;

    public NewSkinPlaceholderOptionsChangeListener(NewSkinPlaceholderDialog dialog) {
        this.dialog = dialog;
    }

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        this.dialog.updateCheckBoxStates();
    }
}

