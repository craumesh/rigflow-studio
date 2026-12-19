package com.ownProject.rigflow.editor.ui.titlebar;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;

/**
 * Unified Setup | Animate segmented pill switch displayed centered in the studio header bar.
 * Preserves {@link ImageTextButton} compatibility ({@code setChecked}, {@code toggle},
 * {@code ChangeListener}, and {@code GuiApp.click(setupButton)}) while providing modern
 * dual-segment hit targeting and animated accent switching.
 */
public final class ModeSwitchButton extends ImageTextButton {
    private static final float SEGMENT_ICON_SIZE = 14.0f;
    private static final float SEGMENT_ICON_GAP = 5.0f;
    private static final float OUTER_PAD = 3.0f;
    private static final float SEGMENT_MIN_WIDTH = 72.0f;
    private static final float ANIM_DURATION = 0.14f;

    // Lazy-initialized because Button.<init> calls getPrefWidth() before subclass field initializers run.
    private GlyphLayout setupLayout;
    private GlyphLayout animateLayout;
    private float slideProgress;
    private boolean suppressNextChange;
    private int hoverSegment = -1; // -1 none, 0 Setup, 1 Animate

    public ModeSwitchButton() {
        super(EditorGlobals.localize("Setup"), EditorGlobals.skin, "setupMode");
        this.slideProgress = 0.0f;
        this.suppressNextChange = false;

        this.addCaptureListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent event, float x, float y, int pointer, int button) {
                suppressNextChange = false;
                return false;
            }

            @Override
            public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
                if (button == Input.Buttons.LEFT && !isDisabled()) {
                    boolean currentlyAnimate = isChecked();
                    boolean target = resolveClickTarget(x, getWidth(), currentlyAnimate);
                    suppressNextChange = (target == currentlyAnimate);
                } else {
                    suppressNextChange = false;
                }
            }

            @Override
            public boolean mouseMoved(InputEvent event, float x, float y) {
                updateHoverSegment(x);
                return false;
            }

            @Override
            public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
                if (pointer == -1) {
                    updateHoverSegment(x);
                }
            }

            @Override
            public void exit(InputEvent event, float x, float y, int pointer, Actor toActor) {
                if (pointer == -1) {
                    hoverSegment = -1;
                }
            }
        });

        // Must be registered before callers (such as ViewportTopBar) attach their ChangeListener.
        this.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                if (suppressNextChange) {
                    suppressNextChange = false;
                    event.cancel();
                    event.stop();
                }
            }
        });

        this.addListener(new InputListener() {
            @Override
            public void touchUp(InputEvent event, float x, float y, int pointer, int button) {
                suppressNextChange = false;
            }
        });
    }

    private void ensureLayouts() {
        if (this.setupLayout == null) {
            this.setupLayout = new GlyphLayout();
        }
        if (this.animateLayout == null) {
            this.animateLayout = new GlyphLayout();
        }
    }

    /**
     * Resolves which mode a left-click at {@code localX} selects.
     * Clicking the left segment selects Setup ({@code false}), clicking the right segment
     * selects Animate ({@code true}), and clicking the narrow center seam toggles the
     * current mode so automated center-point clicks continue to work symmetrically.
     */
    public static boolean resolveClickTarget(float localX, float width, boolean currentlyAnimate) {
        float mid = width * 0.5f;
        if (localX < mid - 4.0f) return false;
        if (localX > mid + 4.0f) return true;
        return !currentlyAnimate;
    }

    private void updateHoverSegment(float x) {
        if (x < 0.0f || x > this.getWidth()) {
            this.hoverSegment = -1;
            return;
        }
        this.hoverSegment = x < this.getWidth() * 0.5f ? 0 : 1;
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        float target = this.isChecked() ? 1.0f : 0.0f;
        if (this.slideProgress != target) {
            boolean animate = EditorGlobals.advancedPrefs != null && EditorGlobals.advancedPrefs.animations;
            if (!animate || delta <= 0.0f) {
                this.slideProgress = target;
            } else {
                float step = delta / ANIM_DURATION;
                if (this.slideProgress < target) {
                    this.slideProgress = Math.min(target, this.slideProgress + step);
                } else {
                    this.slideProgress = Math.max(target, this.slideProgress - step);
                }
            }
            if (Gdx.graphics != null) {
                Gdx.graphics.requestRendering();
            }
        }
    }

    @Override
    public float getPrefWidth() {
        ensureLayouts();
        BitmapFont font = EditorGlobals.defaultFont;
        if (font == null) {
            return SEGMENT_MIN_WIDTH * 2.0f + OUTER_PAD * 2.0f;
        }
        String setupLabel = EditorGlobals.localize("Setup");
        String animateLabel = EditorGlobals.localize("Animate");
        this.setupLayout.setText(font, setupLabel);
        this.animateLayout.setText(font, animateLabel);
        float maxTextW = Math.max(this.setupLayout.width, this.animateLayout.width);
        float segW = Math.max(SEGMENT_MIN_WIDTH, (float)Math.ceil(maxTextW + SEGMENT_ICON_SIZE + SEGMENT_ICON_GAP + 18.0f));
        return segW * 2.0f + OUTER_PAD * 2.0f;
    }

    @Override
    public float getPrefHeight() {
        return Math.max(26.0f, EditorGlobals.lineHeight + 10.0f);
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        boolean dialogOpen = EditorGlobals.ui != null && EditorGlobals.ui.isDialogOpen();
        this.setDisabled(dialogOpen);

        UiTheme theme = UiTheme.current();
        float x = this.getX();
        float y = this.getY();
        float w = this.getWidth();
        float h = this.getHeight();
        float segW = Math.max(1.0f, (w - OUTER_PAD * 2.0f) * 0.5f);
        float pillH = Math.max(1.0f, h - OUTER_PAD * 2.0f);
        float effectiveAlpha = parentAlpha * this.getColor().a * (this.isDisabled() ? 0.45f : 1.0f);

        batch.setColor(1.0f, 1.0f, 1.0f, effectiveAlpha);
        Drawable track = EditorGlobals.skin.getDrawable(UiStyleNames.BG_PILL_TRACK);
        track.draw(batch, x, y, w, h);

        int activeIdx = this.isChecked() ? 1 : 0;
        if (!this.isDisabled() && this.hoverSegment != -1 && this.hoverSegment != activeIdx) {
            Color hoverColor = EditorGlobals.tempColor(theme.hover);
            hoverColor.a *= effectiveAlpha;
            batch.setColor(hoverColor);
            Drawable hoverFill = EditorGlobals.skin.getDrawable("button-ghost-over");
            hoverFill.draw(batch, x + OUTER_PAD + this.hoverSegment * segW, y + OUTER_PAD, segW, pillH);
        }

        batch.setColor(1.0f, 1.0f, 1.0f, effectiveAlpha);
        Drawable pill = EditorGlobals.skin.getDrawable(this.slideProgress < 0.5f ? UiStyleNames.BG_PILL_SETUP : UiStyleNames.BG_PILL_ANIMATE);
        pill.draw(batch, x + OUTER_PAD + this.slideProgress * segW, y + OUTER_PAD, segW, pillH);

        drawSegmentContent(
                batch,
                x + OUTER_PAD,
                y + OUTER_PAD,
                segW,
                pillH,
                EditorGlobals.skin.getDrawable("icon-mode-setup"),
                EditorGlobals.localize("Setup"),
                activeIdx == 0,
                this.hoverSegment == 0 && !this.isDisabled(),
                effectiveAlpha,
                theme
        );
        drawSegmentContent(
                batch,
                x + OUTER_PAD + segW,
                y + OUTER_PAD,
                segW,
                pillH,
                EditorGlobals.skin.getDrawable("icon-mode-animate"),
                EditorGlobals.localize("Animate"),
                activeIdx == 1,
                this.hoverSegment == 1 && !this.isDisabled(),
                effectiveAlpha,
                theme
        );
        batch.setColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private void drawSegmentContent(
            Batch batch,
            float segX,
            float segY,
            float segW,
            float segH,
            Drawable icon,
            String text,
            boolean active,
            boolean hovered,
            float alpha,
            UiTheme theme) {
        ensureLayouts();
        BitmapFont font = EditorGlobals.defaultFont;
        this.setupLayout.setText(font, text);
        float iconW = icon != null ? SEGMENT_ICON_SIZE : 0.0f;
        float contentW = iconW + (icon != null ? SEGMENT_ICON_GAP : 0.0f) + this.setupLayout.width;
        float startX = Math.round(segX + (segW - contentW) * 0.5f);

        Color fg = active ? Color.WHITE : (hovered ? theme.textSecondary : theme.textMuted);
        float r = fg.r, g = fg.g, b = fg.b, a = fg.a * alpha;

        if (icon != null) {
            batch.setColor(r, g, b, a);
            float iconY = Math.round(segY + (segH - SEGMENT_ICON_SIZE) * 0.5f);
            icon.draw(batch, startX, iconY, SEGMENT_ICON_SIZE, SEGMENT_ICON_SIZE);
            startX += SEGMENT_ICON_SIZE + SEGMENT_ICON_GAP;
        }

        font.setColor(r, g, b, a);
        float textY = Math.round(segY + (segH + font.getCapHeight()) * 0.5f);
        font.draw(batch, text, startX, textY);
    }
}
