package com.ownProject.rigflow.editor.puppet;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;

/**
 * Interactive 2D XY Joystick pad mapping drag coordinates in {@code [-1, 1]^2}
 * directly to a pair of {@link PuppetParameter}s (e.g. Head Angle X/Y or Eyeball X/Y).
 */
public final class JoystickPadWidget extends Widget {
    @FunctionalInterface
    public interface ValueListener {
        void onChanged(float normX, float normY);
    }

    private final Drawable bg;
    private final Drawable knob;
    private float normX = 0.0f;
    private float normY = 0.0f;
    private ValueListener listener;

    public JoystickPadWidget() {
        this.bg = EditorGlobals.skin.getDrawable(UiStyleNames.BG_CARD);
        this.knob = EditorGlobals.skin.getDrawable("bg-panel");
        this.addListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                updateFromLocal(x, y);
                return true;
            }

            @Override
            public void touchDragged(InputEvent event, float x, float y, int pointer) {
                updateFromLocal(x, y);
            }
        });
    }

    public void setListener(ValueListener listener) {
        this.listener = listener;
    }

    public void setNormalized(float x, float y) {
        this.normX = Math.max(-1.0f, Math.min(1.0f, x));
        this.normY = Math.max(-1.0f, Math.min(1.0f, y));
    }

    public float getNormX() {
        return this.normX;
    }

    public float getNormY() {
        return this.normY;
    }

    private void updateFromLocal(float x, float y) {
        float w = Math.max(1.0f, this.getWidth());
        float h = Math.max(1.0f, this.getHeight());
        this.normX = Math.max(-1.0f, Math.min(1.0f, (x / w) * 2.0f - 1.0f));
        this.normY = Math.max(-1.0f, Math.min(1.0f, (y / h) * 2.0f - 1.0f));
        if (this.listener != null) {
            this.listener.onChanged(this.normX, this.normY);
        }
    }

    @Override
    public float getPrefWidth() {
        return 120.0f;
    }

    @Override
    public float getPrefHeight() {
        return 120.0f;
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        validate();
        float x = getX();
        float y = getY();
        float w = getWidth();
        float h = getHeight();
        Color old = batch.getColor();
        batch.setColor(1.0f, 1.0f, 1.0f, parentAlpha);
        this.bg.draw(batch, x, y, w, h);

        float cx = x + w * 0.5f;
        float cy = y + h * 0.5f;
        Drawable lineTex = EditorGlobals.skin.getDrawable("white");
        batch.setColor(0.35f, 0.45f, 0.6f, 0.45f * parentAlpha);
        lineTex.draw(batch, cx - 0.5f, y + 6.0f, 1.0f, Math.max(1.0f, h - 12.0f));
        lineTex.draw(batch, x + 6.0f, cy - 0.5f, Math.max(1.0f, w - 12.0f), 1.0f);

        float pad = 10.0f;
        float kx = cx + this.normX * Math.max(1.0f, (w * 0.5f - pad));
        float ky = cy + this.normY * Math.max(1.0f, (h * 0.5f - pad));
        UiTheme theme = UiTheme.current();
        batch.setColor(theme.accentCyan.r, theme.accentCyan.g, theme.accentCyan.b, parentAlpha);
        this.knob.draw(batch, kx - 7.0f, ky - 7.0f, 14.0f, 14.0f);
        batch.setColor(old);
    }
}
