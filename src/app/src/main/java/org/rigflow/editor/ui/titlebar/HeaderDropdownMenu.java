package org.rigflow.editor.ui.titlebar;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import org.rigflow.editor.app.EditorGlobals;
import org.rigflow.editor.ui.menu.PopupMenuTable;
import org.rigflow.editor.ui.theme.UiMetrics;
import org.rigflow.editor.ui.theme.UiTheme;

/**
 * Crisp Obsidian dropdown menu anchored beneath a header trigger button in {@link TitleBarPanel}.
 */
public final class HeaderDropdownMenu extends PopupMenuTable {
    private final Actor anchorActor;
    private final boolean alignRight;
    private Runnable onHideCallback;
    private boolean suppressNextAnchorOpen;

    public HeaderDropdownMenu(Actor anchorActor, boolean alignRight) {
        this.anchorActor = anchorActor;
        this.alignRight = alignRight;
        this.setBackground(EditorGlobals.skin.getDrawable("bg-mainMenu"));
        Color.rgba8888ToColor(this.separatorColor, Color.rgba8888(UiTheme.current().borderDefault));
        this.pad(4.0f, 4.0f, 4.0f, 4.0f);
    }

    public void setOnHideCallback(Runnable onHideCallback) {
        this.onHideCallback = onHideCallback;
    }

    public boolean consumeSuppressReopen() {
        boolean suppress = this.suppressNextAnchorOpen;
        this.suppressNextAnchorOpen = false;
        return suppress;
    }

    public TextButton addActionItem(String label, final String actionName) {
        String shortcut = EditorGlobals.editor != null && EditorGlobals.editor.hotkeyManager != null
                ? EditorGlobals.editor.hotkeyManager.getShortcut(actionName)
                : "";
        return this.addCallbackItem(EditorGlobals.localize(label), shortcut, () -> {
            if (EditorGlobals.editor != null && EditorGlobals.editor.hotkeyManager != null) {
                EditorGlobals.editor.hotkeyManager.executeAction(actionName);
            }
        });
    }

    public TextButton addCallbackItem(String label, String shortcut, final Runnable callback) {
        String cleanShortcut = (shortcut == null || shortcut.isEmpty()) ? null : shortcut;
        TextButton button = this.addItem(label, cleanShortcut, "mainMenu", new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                hideMenu();
                if (callback != null) {
                    callback.run();
                }
            }
        });
        button.pad(4.0f, 10.0f, 4.0f, 10.0f);
        return button;
    }

    @Override
    protected boolean isAnchorTarget(Actor target) {
        if (this.anchorActor == null || target == null) {
            return false;
        }
        return target == this.anchorActor
                || (this.anchorActor instanceof Group g && g.isAscendantOf(target));
    }

    @Override
    public boolean showMenu() {
        this.suppressNextAnchorOpen = false;
        this.pack();
        this.setWidth(Math.max(196.0f, this.getWidth()));
        if (!super.showMenu()) {
            this.uncheckAnchor();
            return false;
        }
        EditorGlobals.finishActions(this);
        float stageW = EditorGlobals.stage.getWidth();
        float stageH = EditorGlobals.stage.getHeight();
        if (this.anchorActor != null && this.anchorActor.getStage() != null) {
            Vector2 anchorPos = this.anchorActor.localToStageCoordinates(new Vector2(0.0f, 0.0f));
            float x = this.alignRight ? anchorPos.x + this.anchorActor.getWidth() - this.getWidth() : anchorPos.x;
            float y = anchorPos.y - this.getHeight() - 3.0f;
            x = Math.max(6.0f, Math.min(x, stageW - this.getWidth() - 6.0f));
            y = Math.max(6.0f, Math.min(y, stageH - UiMetrics.TITLE_BAR_HEIGHT - this.getHeight() - 2.0f));
            this.setPosition(Math.round(x), Math.round(y));
        }
        if (this.anchorActor instanceof Button btn) {
            btn.setProgrammaticChangeEvents(false);
            btn.setChecked(true);
            btn.setProgrammaticChangeEvents(true);
        }
        this.getColor().a = 0.0f;
        this.setScale(1.0f);
        if (EditorGlobals.advancedPrefs.animations) {
            this.addAction(Actions.fadeIn(0.08f, Interpolation.pow2Out));
        } else {
            this.getColor().a = 1.0f;
        }
        return true;
    }

    @Override
    public boolean hideMenu() {
        this.suppressNextAnchorOpen = this.isPointerOverAnchor();
        this.uncheckAnchor();
        if (!super.hideMenu()) {
            return false;
        }
        this.getColor().a = 1.0f;
        this.addAction(Actions.sequence(Actions.fadeOut(0.08f, Interpolation.pow2Out), Actions.removeActor()));
        if (this.onHideCallback != null) {
            this.onHideCallback.run();
        }
        return true;
    }

    public void hideImmediately() {
        this.suppressNextAnchorOpen = false;
        this.uncheckAnchor();
        if (!super.hideMenu()) {
            this.remove();
            return;
        }
        this.clearActions();
        this.getColor().a = 1.0f;
        this.remove();
        if (this.onHideCallback != null) {
            this.onHideCallback.run();
        }
    }

    private void uncheckAnchor() {
        if (this.anchorActor instanceof Button btn) {
            btn.setProgrammaticChangeEvents(false);
            btn.setChecked(false);
            btn.setProgrammaticChangeEvents(true);
        }
    }

    private boolean isPointerOverAnchor() {
        if (this.anchorActor == null || this.anchorActor.getStage() == null || EditorGlobals.stage == null) {
            return false;
        }
        Vector2 stagePt = EditorGlobals.stage.screenToStageCoordinates(new Vector2(Gdx.input.getX(), Gdx.input.getY()));
        this.anchorActor.stageToLocalCoordinates(stagePt);
        return stagePt.x >= 0.0f && stagePt.x <= this.anchorActor.getWidth()
                && stagePt.y >= 0.0f && stagePt.y <= this.anchorActor.getHeight();
    }
}
