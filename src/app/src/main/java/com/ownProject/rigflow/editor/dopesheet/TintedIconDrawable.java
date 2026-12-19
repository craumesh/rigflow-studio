package com.ownProject.rigflow.editor.dopesheet;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.SpriteDrawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public class TintedIconDrawable extends BaseDrawable {
    private final Drawable iconDrawable;
    private final Drawable overlayDrawable;
    protected Color iconColor;
    protected Color overlayColor;

    public TintedIconDrawable(String iconName, Color iconTint) {
        this(iconName, iconTint, null, null);
    }

    public TintedIconDrawable(String iconName, Color iconTint, String overlayName, Color overlayTint) {
        this.iconColor = iconTint;
        this.overlayColor = overlayTint;
        this.iconDrawable = iconTint == null ? EditorGlobals.skin.getDrawable(iconName) : (SpriteDrawable)EditorGlobals.skin.newDrawable(iconName, Color.WHITE);
        this.overlayDrawable = overlayName == null ? null : (overlayTint == null ? EditorGlobals.skin.getDrawable(overlayName) : (SpriteDrawable)EditorGlobals.skin.newDrawable(overlayName, Color.WHITE));
    }

    @Override
    public void draw(Batch batch, float x, float y, float width, float height) {
        Color tint;
        SpriteDrawable spriteDrawable;
        if (this.iconColor != null) {
            tint = EditorGlobals.adjustLightness(EditorGlobals.tempColor(this.iconColor));
            tint.a = tint.a * 0.35f + 0.65f;
            spriteDrawable = (SpriteDrawable)this.iconDrawable;
            spriteDrawable.getSprite().setColor(tint);
        }
        this.iconDrawable.draw(batch, x, y, width, height);
        if (this.overlayDrawable == null) {
            return;
        }
        if (this.overlayColor != null) {
            tint = EditorGlobals.adjustLightness(EditorGlobals.tempColor(this.overlayColor));
            tint.a = tint.a * 0.35f + 0.65f;
            spriteDrawable = (SpriteDrawable)this.overlayDrawable;
            spriteDrawable.getSprite().setColor(tint);
        }
        this.overlayDrawable.draw(batch, x, y, width, height);
    }

    @Override
    public final float getMinWidth() {
        return this.iconDrawable.getMinWidth();
    }

    @Override
    public final float getMinHeight() {
        return this.iconDrawable.getMinHeight();
    }
}

