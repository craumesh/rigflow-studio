package com.ownProject.rigflow.editor.ui.widget;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;

public abstract class LazyOverlayDrawable extends LabeledDrawable {
    private boolean isComputed;
    private String cachedIconName;

    public LazyOverlayDrawable(Drawable drawable) {
        super(drawable);
    }

    @Override
    public final String getOverlayIconName() {
        if (this.isComputed) {
            return this.cachedIconName;
        }
        this.isComputed = true;
        this.cachedIconName = this.computeOverlayIconName();
        return this.cachedIconName;
    }

    protected abstract String computeOverlayIconName();

    @Override
    public String toString() {
        if (this.isComputed) {
            return this.drawable + (this.cachedIconName == null ? "" : "|" + this.cachedIconName);
        }
        return this.drawable + "|?";
    }
}

