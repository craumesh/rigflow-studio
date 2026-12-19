package org.rigflow.editor.ui.dialog;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import org.rigflow.editor.app.EditorGlobals;

public final class OpenCreditsListener extends ChangeListener {

    @Override
    public void changed(ChangeEvent changeEvent, Actor actor) {
        new CreditsDialog().show(EditorGlobals.stage);
    }
}

