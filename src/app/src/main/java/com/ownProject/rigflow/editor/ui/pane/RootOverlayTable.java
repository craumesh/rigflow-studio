package com.ownProject.rigflow.editor.ui.pane;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.Editor;

public final class RootOverlayTable extends Table {

    @Override
    public Actor hit(float x, float y, boolean touchable) {
        Actor hitActor = super.hit(x, y, touchable);
        if (hitActor != null) {
            return hitActor;
        }
        return Editor.window.isResizing() ? this : null;
    }
}

