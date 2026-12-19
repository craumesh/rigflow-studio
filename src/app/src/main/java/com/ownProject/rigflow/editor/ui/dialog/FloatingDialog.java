package com.ownProject.rigflow.editor.ui.dialog;

import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.scenes.scene2d.Action;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction;
import com.badlogic.gdx.scenes.scene2d.ui.Button;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Window;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.ownProject.rigflow.editor.ToolbarPosition;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.theme.UiMetrics;
import com.ownProject.rigflow.editor.ui.toolbar.MainToolbar;
import com.ownProject.rigflow.editor.viewport.ViewportTopBar;

public class FloatingDialog extends Window {
    private Button dialogCloseButton;
    private Button toggleButton;
    public Cell<Container> titleCell;
    boolean isOpen = true;

    public FloatingDialog(String title, Button button) {
        super(title, EditorGlobals.skin, "dialogFloating");
        this.toggleButton = button;
        this.setMovable(false);
        this.setKeepWithinStage(false);
        Table titleTable = this.getTitleTable().left().bottom().padBottom(1.0f);
        titleTable.clear();
        Table titleRow = titleTable.padLeft(-4.0f).padBottom(6.0f);
        Container container = new Container(this.getTitleLabel());
        this.titleCell = titleRow.add(container.pad(0.0f, 10.0f, 2.0f, 28.0f).left()).left();
        this.defaults().space(5.0f);
        this.dialogCloseButton = new Button(EditorGlobals.skin, "dialog-close");
        this.addActor(this.dialogCloseButton);
        this.dialogCloseButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                closeDialog();
            }
        });
    }

    public void closeDialog() {
        if (!this.hasParent()) {
            return;
        }
        if (EditorGlobals.ui.floatingDialog != this) {
            return;
        }
        EditorGlobals.ui.floatingDialog = null;
        this.toggleButton.setChecked(false);
        this.isOpen = false;
        this.clearActions();
        float slideDistance = EditorGlobals.ui.topBar.bottomOffsetY;
        this.addAction(Actions.sequence(Actions.parallel(new TemporalAction(0.4f, Interpolation.fade) {
            @Override
            public void update(float percent) {
                updatePosition();
                setY(getY() + EditorGlobals.round(-slideDistance * percent));
            }
        }, Actions.fadeOut(0.4f, Interpolation.fade)), new Action() {
            @Override
            public boolean act(float delta) {
                isOpen = true;
                remove();
                onClosed();
                return true;
            }
        }));
        EditorGlobals.finishActions(EditorGlobals.ui.mainToolbar);
        EditorGlobals.ui.mainToolbar.setVisible(true);
        EditorGlobals.ui.topBar.invalidate();
        EditorGlobals.ui.topBar.validate();
        EditorGlobals.ui.mainToolbar.addAction(Actions.parallel(Actions.fadeIn(0.4f, Interpolation.pow2In), new TemporalAction(0.4f) {
            @Override
            public void update(float percent) {
                EditorGlobals.ui.mainToolbar.setY(Interpolation.fade.apply(-75.0f, MainToolbar.HUD_BOTTOM_MARGIN, percent));
            }

            @Override
            public void end() {
                EditorGlobals.ui.mainToolbar.invalidateHierarchy();
            }
        }));
    }

    protected void onClosed() {
    }

    public void openDialog() {
        if (EditorGlobals.ui.floatingDialog == this) {
            return;
        }
        if (EditorGlobals.ui.floatingDialog != null) {
            EditorGlobals.ui.floatingDialog.closeDialog();
        }
        EditorGlobals.ui.floatingDialog = this;
        this.toggleButton.setChecked(true);
        this.isOpen = false;
        this.clearActions();
        EditorGlobals.stage.addActor(this);
        this.getColor().a = 0.0f;
        this.addAction(Actions.parallel(new TemporalAction(0.4f, Interpolation.fade) {
            @Override
            public void update(float percent) {
                updatePosition();
                setY(getY() - 75.0f * (1.0f - percent));
                toFront();
            }
        }, Actions.fadeIn(0.4f, Interpolation.fade), new Action() {
            @Override
            public boolean act(float delta) {
                isOpen = true;
                return true;
            }
        }));
        EditorGlobals.finishActions(EditorGlobals.ui.mainToolbar);
        EditorGlobals.ui.mainToolbar.addAction(Actions.sequence(Actions.parallel(Actions.fadeOut(0.4f, Interpolation.pow2In), Actions.moveBy(0.0f, -75.0f, 0.4f, Interpolation.fade)), new Action() {
            @Override
            public boolean act(float delta) {
                EditorGlobals.ui.mainToolbar.setVisible(false);
                EditorGlobals.ui.mainToolbar.invalidateHierarchy();
                return true;
            }
        }));
    }

    final void updatePosition() {
        float dialogWidth = this.getWidth();
        ViewportTopBar viewportTopBar = EditorGlobals.ui.topBar;
        if (EditorGlobals.advancedPrefs.toolbarPosition == ToolbarPosition.left) {
            viewportTopBar.stack.localToStageCoordinates(EditorGlobals.tempVec2(6.0f, 0.0f));
            this.setX(EditorGlobals.tempVec2A.x);
        } else if (EditorGlobals.advancedPrefs.toolbarPosition == ToolbarPosition.right) {
            viewportTopBar.stack.localToStageCoordinates(EditorGlobals.tempVec2(viewportTopBar.stack.getWidth() - 6.0f, 0.0f));
            this.setX(EditorGlobals.tempVec2A.x - dialogWidth);
        } else {
            viewportTopBar.stack.localToStageCoordinates(EditorGlobals.tempVec2(viewportTopBar.stack.getWidth() / 2.0f, 0.0f));
            this.setX(Math.round(EditorGlobals.tempVec2A.x - dialogWidth / 2.0f));
        }
        if (this.getX() < -13.0f) {
            this.setX(-13.0f);
        }
        viewportTopBar.localToStageCoordinates(EditorGlobals.tempVec2(0.0f, MainToolbar.HUD_BOTTOM_MARGIN));
        this.setY(EditorGlobals.tempVec2A.y);
        float maxTop = EditorGlobals.stage.getHeight() - UiMetrics.TITLE_BAR_HEIGHT;
        if (this.getTop() > maxTop) {
            this.setY(maxTop - this.getHeight());
        }
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        if (this.isOpen) {
            this.updatePosition();
        }
        super.draw(batch, parentAlpha);
        this.dialogCloseButton.getColor().a = this.getColor().a;
        this.dialogCloseButton.setPosition(this.getWidth() - 36.0f, this.getHeight() - 33.0f);
        this.dialogCloseButton.moveBy(this.getX(), this.getY());
        this.dialogCloseButton.draw(batch, parentAlpha);
        this.dialogCloseButton.moveBy(-this.getX(), -this.getY());
    }

    public final void setTitle(String title) {
        this.getTitleLabel().setText(title);
        this.titleCell.width(((Container)this.getTitleLabel().getParent()).getPrefWidth());
        this.titleCell.getTable().invalidate();
        this.titleCell.getTable().validate();
    }
}

