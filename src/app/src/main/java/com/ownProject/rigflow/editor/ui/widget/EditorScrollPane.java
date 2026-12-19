package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public class EditorScrollPane extends ScrollPane {
    public Drawable scrollpaneVertFadeLightDrawable;
    public Drawable scrollpaneHorizFadeLightDrawable;
    public boolean showFadeEdges = true;
    public boolean reserveScrollBarWidth;

    public EditorScrollPane(Actor actor) {
        super(actor, EditorGlobals.skin);
        this.initFades();
    }

    public EditorScrollPane(Actor actor, String styleName) {
        super(actor, EditorGlobals.skin, styleName);
        this.initFades();
    }

    private void initFades() {
        this.scrollpaneHorizFadeLightDrawable = EditorGlobals.skin.getDrawable("scrollpane-horiz-fadeLight");
        this.scrollpaneVertFadeLightDrawable = EditorGlobals.skin.getDrawable("scrollpane-vert-fadeLight");
        this.setFadeScrollBars(false);
        this.addListener(new InputListener() {
            @Override
            public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor fromActor) {
                EditorGlobals.stage.setScrollFocus(EditorScrollPane.this);
            }

            @Override
            public boolean scrolled(InputEvent inputEvent, float x, float y, float amountX, float amountY) {
                int amount = (int)amountY;
                return true;
            }
        });
    }

    public final void useDarkFades() {
        this.scrollpaneHorizFadeLightDrawable = EditorGlobals.skin.getDrawable("scrollpane-horiz-fadeDark");
        this.scrollpaneVertFadeLightDrawable = EditorGlobals.skin.getDrawable("scrollpane-vert-fadeDark");
    }

    @Override
    public final void drawScrollBars(Batch batch, float r, float g, float b, float alpha) {
        boolean smoothScrolling = EditorGlobals.advancedPrefs.smoothScrolling;
        this.setSmoothScrolling(smoothScrolling);
        if (this.showFadeEdges && (this.isScrollX() || this.isScrollY())) {
            Drawable background = this.getStyle().background;
            float padLeft = 0.0f;
            float padRight = 0.0f;
            float padTop = 0.0f;
            float padBottom = 0.0f;
            if (background != null) {
                padLeft = background.getLeftWidth();
                padRight = background.getRightWidth();
                padTop = background.getTopHeight();
                padBottom = background.getBottomHeight();
            }
            EditorGlobals.tempColorAlt.set(batch.getColor());
            if (this.scrollpaneVertFadeLightDrawable != null) {
                float scrollX = this.getVisualScrollX();
                float fadeSize = this.scrollpaneVertFadeLightDrawable.getMinWidth();
                if (scrollX < fadeSize) {
                    batch.setColor(EditorGlobals.tempColorMain.set(1.0f, 1.0f, 1.0f, scrollX / fadeSize * EditorGlobals.tempColorAlt.a));
                } else {
                    batch.setColor(1.0f, 1.0f, 1.0f, EditorGlobals.tempColorAlt.a);
                }
                float fadeX = this.getWidth() - padRight - fadeSize;
                float fadeHeight = this.getHeight() - padBottom - padTop;
                this.scrollpaneVertFadeLightDrawable.draw(batch, fadeX, padBottom, fadeSize, fadeHeight);
            }
            if (this.scrollpaneHorizFadeLightDrawable != null) {
                float scrollRemaining = this.getMaxY() - this.getVisualScrollY();
                float fadeSize = this.scrollpaneHorizFadeLightDrawable.getMinHeight();
                if (scrollRemaining < fadeSize) {
                    batch.setColor(EditorGlobals.tempColorMain.set(1.0f, 1.0f, 1.0f, scrollRemaining / fadeSize * EditorGlobals.tempColorAlt.a));
                } else {
                    batch.setColor(1.0f, 1.0f, 1.0f, EditorGlobals.tempColorAlt.a);
                }
                float fadeWidth = this.getWidth() - padLeft - padRight;
                this.scrollpaneHorizFadeLightDrawable.draw(batch, padLeft, padBottom, fadeWidth, fadeSize);
            }
            batch.getColor().set(EditorGlobals.tempColorAlt);
        }
        super.drawScrollBars(batch, r, g, b, alpha);
    }

    @Override
    public float getPrefWidth() {
        float prefWidth = super.getPrefWidth();
        if (this.reserveScrollBarWidth) {
            prefWidth += this.getStyle().vScrollKnob.getMinWidth() - this.getScrollBarWidth();
        }
        return prefWidth;
    }
}

