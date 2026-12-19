package com.ownProject.rigflow.editor.welcome;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;

/** The welcome screen's background: a deep obsidian studio gradient with a cool horizon band behind the cards. */
final class WelcomeGradientBackground extends BaseDrawable {
    private static final Color TOP = new Color(0x0B0D12FF);
    private static final Color MID = new Color(0x111724FF);
    private static final Color BOTTOM = new Color(0x0B0D12FF);
    private final Color top = new Color();
    private final Color mid = new Color();
    private final Color bottom = new Color();

    @Override
    public void draw(Batch batch, float x, float y, float width, float height) {
        batch.end();
        float alpha = batch.getColor().a;
        if (alpha < 1.0f) {
            Gdx.gl.glEnable(GL20.GL_BLEND);
        }
        this.top.set(TOP).a = alpha;
        this.mid.set(MID).a = alpha;
        this.bottom.set(BOTTOM).a = alpha;
        ShapeRenderer shapes = EditorGlobals.viewport.shapeRenderer;
        shapes.setProjectionMatrix(batch.getProjectionMatrix());
        shapes.setTransformMatrix(batch.getTransformMatrix());
        shapes.begin(ShapeType.Filled);
        float split = height * 0.62f;
        shapes.rect(x, y, width, split, this.bottom, this.bottom, this.mid, this.mid);
        shapes.rect(x, y + split, width, height - split, this.mid, this.mid, this.top, this.top);
        shapes.end();
        if (alpha < 1.0f) {
            Gdx.gl.glDisable(GL20.GL_BLEND);
        }
        batch.begin();
    }
}
