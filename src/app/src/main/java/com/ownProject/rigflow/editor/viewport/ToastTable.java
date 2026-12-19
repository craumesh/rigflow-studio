package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.app.EditorGlobals;

final class ToastTable extends Table {
    private ViewportTopBar viewportTopBar;

    ToastTable(ViewportTopBar topBar, Skin skin) {
        super(skin);
        this.viewportTopBar = topBar;
    }

    @Override
    public void act(float delta) {
        if (EditorGlobals.ui.welcomeScreen.showing) {
            return;
        }
        super.act(delta);
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        if (EditorGlobals.ui.welcomeScreen.showing) {
            return;
        }
        float originalX = this.getX();
        Vector2 stagePos = this.viewportTopBar.toastGroup.localToStageCoordinates(EditorGlobals.tempVec2A.set(originalX, 0.0f));
        if (stagePos.x - 11.0f < 0.0f) {
            this.setX(originalX - (stagePos.x - 11.0f));
        } else if (stagePos.x + this.getWidth() + 11.0f > EditorGlobals.stage.getWidth()) {
            this.setX(originalX - (stagePos.x + this.getWidth() + 11.0f - EditorGlobals.stage.getWidth()));
        }
        super.draw(batch, parentAlpha);
        this.setX(originalX);
    }
}

