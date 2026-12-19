package com.ownProject.rigflow.editor.tree;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public abstract class TreeNodeIconDrawable extends BaseDrawable {
    private Drawable cachedDrawable;
    private String cachedDrawableName;

    @Override
    public final void draw(Batch batch, float x, float y, float width, float height) {
        Drawable icon = this.getIconDrawable();
        if (icon != null) {
            icon.draw(batch, x, y, width, height);
        }
    }

    protected Drawable getDrawable() {
        return null;
    }

    protected String getDrawableName() {
        return null;
    }

    private Drawable getIconDrawable() {
        Drawable drawable = this.getDrawable();
        if (drawable != null) {
            this.cachedDrawable = drawable;
        } else {
            String drawableName = this.getDrawableName();
            if (drawableName == null) {
                this.cachedDrawable = null;
            } else if (!drawableName.equals(this.cachedDrawableName)) {
                this.cachedDrawableName = drawableName;
                this.cachedDrawable = EditorGlobals.skin.getDrawable(drawableName);
            }
        }
        return this.cachedDrawable;
    }

    @Override
    public final float getMinWidth() {
        Drawable icon = this.getIconDrawable();
        return icon == null ? 0.0f : icon.getMinWidth();
    }

    @Override
    public final float getMinHeight() {
        Drawable icon = this.getIconDrawable();
        return icon == null ? 0.0f : icon.getMinHeight();
    }
}

