package com.ownProject.rigflow.editor.export.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.Slider.SliderStyle;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public class AnimatedProgressBar extends Slider {
    private static final Color pulseStartColor = new Color(0x397FB0FF);
    private static final Color pulseEndColor = new Color(0x296795FF);
    private static final Color completeColor;
    private static final Color segmentColor;
    public float targetProgress;
    public float elapsed;
    public boolean isIndeterminate;
    public boolean fadeEdges;
    public float barOffsetY = 2.0f;
    public float barHeightOffset = -4.0f;
    public float animationSpeed = 0.7f;
    public float pulseAlpha = 1.0f;

    public AnimatedProgressBar(float minValue, float maxValue, float step, boolean isVertical) {
        super(minValue, maxValue, step, isVertical, EditorGlobals.skin, "progress");
        this.setStyle(new SliderStyle(this.getStyle()));
        this.setTouchable(Touchable.disabled);
    }

    @Override
    public void act(float delta) {
        this.elapsed += delta;
        float progress = this.getValue();
        progress = EditorGlobals.animateTowards(progress, this.targetProgress, this.targetProgress > 0.99f ? 0.1f : 0.01f, 4.0f, this.targetProgress > 0.99f ? 0.05f : 0.25f, delta);
        this.setValue(progress);
        super.act(delta);
    }

    @Override
    public void draw(Batch gdxBatch, float parentAlpha) {
        if (this.isIndeterminate) {
            this.setValue(1.0f);
        }
        float progress = this.getValue();
        NinePatchDrawable ninePatchDrawable = (NinePatchDrawable)this.getStyle().knobBefore;
        float phase;
        if (!this.isIndeterminate && progress >= 1.0f) {
            ninePatchDrawable.getPatch().setColor(EditorGlobals.tempColorWithAlpha(completeColor, parentAlpha));
        } else {
            phase = 1.0f - (this.elapsed * this.animationSpeed - 0.45f) % 1.0f;
            phase = phase < 0.5f ? phase / 0.5f : Interpolation.sineIn.apply(1.0f - (phase - 0.5f) / 0.5f);
            ninePatchDrawable.getPatch().setColor(EditorGlobals.tempColorMain.set(pulseStartColor).lerp(pulseEndColor, Interpolation.sineOut.apply(phase)).mul(1.0f, 1.0f, 1.0f, parentAlpha * this.pulseAlpha));
        }
        super.draw(gdxBatch, parentAlpha);
        if (this.isIndeterminate || progress != 1.0f) {
            phase = (this.elapsed * this.animationSpeed + 1.0f) % 1.0f;
            if (!this.isIndeterminate || (int)(this.elapsed * this.animationSpeed + 1.0f) % 2 == 0) {
                phase = 1.0f - phase;
            }
            phase = Interpolation.pow4.apply(phase);
            float barWidth = this.getWidth();
            float segmentWidth = barWidth / 4.0f * progress;
            segmentWidth = (int)(segmentWidth * (phase < 0.5f ? phase / 0.5f : 1.0f - (phase - 0.5f) / 0.5f));
            int segmentX = Math.round((barWidth - 2.0f) * progress * phase - segmentWidth * 0.34f);
            if (segmentWidth == 0.0f && segmentX > 0 && segmentX < (int)(barWidth * progress - 2.0f)) {
                segmentWidth = 1.0f;
            }
            parentAlpha = this.getColor().a * parentAlpha;
            if (this.fadeEdges) {
                if (segmentX < 4) {
                    parentAlpha *= Interpolation.linear.apply(0.2f, 0.81f, segmentX / 3.0f);
                } else if (segmentX > barWidth - 2.0f - 4.0f) {
                    parentAlpha *= Interpolation.linear.apply(0.2f, 0.81f, (barWidth - 2.0f - segmentX) / 3.0f);
                }
            }
            gdxBatch.setColor(EditorGlobals.tempColorWithAlpha(segmentColor, parentAlpha));
            gdxBatch.draw(EditorGlobals.whiteRegion, this.getX() + 1.0f + segmentX, this.getY() + this.barOffsetY, segmentWidth, this.getHeight() + this.barHeightOffset);
        }
    }

    static {
        completeColor = new Color(0x3EA9F5FF);
        segmentColor = new Color(0x70BEFBFF);
    }
}

