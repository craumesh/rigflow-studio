package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tree.LabeledIconDrawable;
import com.ownProject.rigflow.editor.tree.TreeNodeIconDrawable;

public abstract class LabeledDrawable extends BaseDrawable {
    final Drawable drawable;
    private final TreeNodeIconDrawable overlayDrawable = new LabeledIconDrawable(this);

    public LabeledDrawable(String drawableName) {
        this(EditorGlobals.skin.getDrawable(drawableName));
    }

    public LabeledDrawable(Drawable drawable) {
        this.drawable = drawable;
    }

    @Override
    public final void draw(Batch batch, float x, float y, float width, float height) {
        this.drawable.draw(batch, x, y, width, height);
        float overlayWidth = this.overlayDrawable.getMinWidth();
        float overlayHeight = this.overlayDrawable.getMinHeight();
        this.overlayDrawable.draw(batch, x + Math.round((width - overlayWidth) / 2.0f), y + Math.round((height - overlayHeight) / 2.0f), overlayWidth, overlayHeight);
    }

    public abstract String getOverlayIconName();

    @Override
    public final float getMinWidth() {
        return this.drawable.getMinWidth();
    }

    @Override
    public final float getMinHeight() {
        return this.drawable.getMinHeight();
    }

    @Override
    public String toString() {
        String iconName = this.getOverlayIconName();
        return this.drawable + (iconName == null ? "" : "|" + iconName);
    }
}

