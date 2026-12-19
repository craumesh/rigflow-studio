package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.CharArray;

public class LayeredDrawable extends BaseDrawable {
    private Array<Drawable> layers;

    public LayeredDrawable(Drawable ... drawables) {
        this.layers = new Array<>(drawables);
    }

    @Override
    public void draw(Batch batch, float x, float y, float width, float height) {
        int count = this.layers.size;
        for (int j = 0; j < count; ++j) {
            this.layers.get(j).draw(batch, x, y, width, height);
        }
    }

    @Override
    public final float getMinWidth() {
        if (this.layers.isEmpty()) {
            return 0.0f;
        }
        return this.layers.first().getMinWidth();
    }

    @Override
    public final float getMinHeight() {
        if (this.layers.isEmpty()) {
            return 0.0f;
        }
        return this.layers.first().getMinHeight();
    }

    @Override
    public String toString() {
        if (this.layers.size == 1) {
            return this.layers.first().toString();
        }
        CharArray builder = new CharArray();
        int count = this.layers.size;
        for (int j = 0; j < count; ++j) {
            if (j > 0) {
                builder.append('|');
            }
            builder.append(this.layers.get(j).toString());
        }
        return builder.toString();
    }
}

