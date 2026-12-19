package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.TransformDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Scaling;

public class ImageWidget extends Widget {
    private Scaling scaling;
    public int align = Align.center;
    private float imageX;
    private float imageY;
    private float imageWidth;
    private float imageHeight;
    public Drawable drawable;

    public ImageWidget() {
        this(null);
    }

    public ImageWidget(Skin skin, String drawableName) {
        this(skin.getDrawable(drawableName), Scaling.stretch, Align.center);
    }

    public ImageWidget(Drawable imageDrawable) {
        this(imageDrawable, Scaling.stretch, Align.center);
    }

    public ImageWidget(Drawable imageDrawable, Scaling imageScaling) {
        this(imageDrawable, imageScaling, Align.center);
    }

    private ImageWidget(Drawable imageDrawable, Scaling imageScaling, int imageAlign) {
        this.setDrawable(imageDrawable);
        this.scaling = imageScaling;
        this.align = imageAlign;
        this.setSize(this.getPrefWidth(), this.getPrefHeight());
    }

    @Override
    public final void layout() {
        if (this.drawable == null) {
            return;
        }
        float drawableWidth = this.drawable.getMinWidth();
        float drawableHeight = this.drawable.getMinHeight();
        float actorWidth = this.getWidth();
        float actorHeight = this.getHeight();
        Vector2 scaledSize = this.scaling.apply(drawableWidth, drawableHeight, actorWidth, actorHeight);
        this.imageWidth = scaledSize.x;
        this.imageHeight = scaledSize.y;
        this.imageX = (this.align & Align.left) != 0 ? 0.0f : ((this.align & Align.right) != 0 ? (int)(actorWidth - this.imageWidth) : (int)(actorWidth / 2.0f - this.imageWidth / 2.0f));
        this.imageY = (this.align & Align.top) != 0 ? (int)(actorHeight - this.imageHeight) : ((this.align & Align.bottom) != 0 ? 0.0f : (int)(actorHeight / 2.0f - this.imageHeight / 2.0f));
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        this.validate();
        Color color = this.getColor();
        batch.setColor(color.r, color.g, color.b, color.a * parentAlpha);
        float actorX = this.getX();
        float actorY = this.getY();
        float actorScaleX = this.getScaleX();
        float actorScaleY = this.getScaleY();
        if (this.drawable instanceof TransformDrawable) {
            float actorRotation = this.getRotation();
            if (actorScaleX != 1.0f || actorScaleY != 1.0f || actorRotation != 0.0f) {
                ((TransformDrawable)this.drawable).draw(batch, actorX + this.imageX, actorY + this.imageY, this.getOriginX() - this.imageX, this.getOriginY() - this.imageY, this.imageWidth, this.imageHeight, actorScaleX, actorScaleY, actorRotation);
                return;
            }
        }
        if (this.drawable != null) {
            this.drawable.draw(batch, actorX + this.imageX, actorY + this.imageY, this.imageWidth * actorScaleX, this.imageHeight * actorScaleY);
        }
    }

    public final void setDrawable(Drawable newDrawable) {
        if (this.drawable == newDrawable) {
            return;
        }
        if (newDrawable != null) {
            if (this.getPrefWidth() != newDrawable.getMinWidth() || this.getPrefHeight() != newDrawable.getMinHeight()) {
                this.invalidateHierarchy();
            }
        } else {
            this.invalidateHierarchy();
        }
        this.drawable = newDrawable;
    }

    public final void setScaling(Scaling newScaling) {
        if (newScaling == null) {
            throw new IllegalArgumentException("scaling cannot be null.");
        }
        this.scaling = newScaling;
        this.invalidate();
    }

    @Override
    public float getMinWidth() {
        return 0.0f;
    }

    @Override
    public float getMinHeight() {
        return 0.0f;
    }

    @Override
    public float getPrefWidth() {
        if (this.drawable != null) {
            return this.drawable.getMinWidth();
        }
        return 0.0f;
    }

    @Override
    public float getPrefHeight() {
        if (this.drawable != null) {
            return this.drawable.getMinHeight();
        }
        return 0.0f;
    }

    @Override
    public String toString() {
        String name = this.getName();
        if (name != null) {
            return name;
        }
        String className = this.getClass().getName();
        int dotIndex = className.lastIndexOf('.');
        if (dotIndex != -1) {
            className = className.substring(dotIndex + 1);
        }
        return (className.indexOf('$') != -1 ? "Image " : "") + className + ": " + this.drawable;
    }
}

