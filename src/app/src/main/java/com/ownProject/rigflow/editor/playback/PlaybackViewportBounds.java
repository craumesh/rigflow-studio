package com.ownProject.rigflow.editor.playback;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Pool.Poolable;

public class PlaybackViewportBounds extends Rectangle implements Poolable {
    public Object target;
    public String itemName;
    public boolean selected;
    public boolean active;
    public boolean drawn;

    @Override
    public final void reset() {
        this.target = null;
        this.drawn = false;
    }

    @Override
    public final boolean contains(float x, float y) {
        float margin = 4.0f;
        return this.x - margin < x && this.x + this.width + margin > x && this.y - margin < y && this.y + this.height + margin > y;
    }
}

