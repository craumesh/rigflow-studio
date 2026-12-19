package com.ownProject.rigflow.editor.viewport;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.Disableable;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Scaling;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.UndoableModel;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;

/**
 * Shared base widget for viewport hover labels (icon, ellipsized name, tree highlight on hover, and Disableable state).
 */
public abstract class ViewportItemLabelWidget extends Table implements Disableable {
    protected final Label nameLabel;
    protected final ImageWidget iconWidget;
    protected final Skin labelSkin;
    private final String toStringPrefix;
    private boolean disabled;

    protected ViewportItemLabelWidget(Skin skin, Drawable initialIcon, String toStringPrefix) {
        this.labelSkin = skin;
        this.toStringPrefix = toStringPrefix;
        this.nameLabel = new Label("", skin);
        this.nameLabel.setEllipsis(true);
        this.iconWidget = initialIcon != null ? new ImageWidget(initialIcon, Scaling.none) : new ImageWidget();
        this.iconWidget.setScaling(Scaling.none);
        this.left().pad(0.0f, 6.0f, 2.0f, 7.0f).defaults().space(4.0f);
        this.add(this.iconWidget).minWidth(Value.prefWidth);
        this.add(this.nameLabel).minWidth(0.0f);
        this.setTouchable(Touchable.enabled);
        this.addListener(new InputListener() {
            @Override
            public void enter(InputEvent event, float x, float y, int pointer, Actor fromActor) {
                if (pointer != -1) {
                    return;
                }
                ViewportItemLabelWidget.this.onHoverEnter();
            }

            @Override
            public void exit(InputEvent event, float x, float y, int pointer, Actor toActor) {
                if (pointer != -1) {
                    return;
                }
                EditorGlobals.actions.labelHoverTarget = null;
                EditorGlobals.tree.clearHighlights(true);
                ViewportItemLabelWidget.this.background((Drawable)null);
            }
        });
    }

    protected abstract void onHoverEnter();

    protected final void highlightAndSetHover(Object hoverTarget, String backgroundDrawableName, UndoableModel... treeHighlightItems) {
        EditorGlobals.actions.labelHoverTarget = hoverTarget;
        boolean highlighted = false;
        if (treeHighlightItems != null) {
            for (UndoableModel item : treeHighlightItems) {
                if (item != null) {
                    EditorGlobals.tree.addHighlight(true, item);
                    highlighted = true;
                }
            }
        }
        if (highlighted) {
            this.background(this.labelSkin.getDrawable(backgroundDrawableName));
        }
    }

    @Override
    public String toString() {
        return this.toStringPrefix + "|" + this.nameLabel.getText();
    }

    @Override
    public boolean isDisabled() {
        return this.disabled;
    }

    @Override
    public void setDisabled(boolean disabled) {
        this.disabled = disabled;
    }
}
