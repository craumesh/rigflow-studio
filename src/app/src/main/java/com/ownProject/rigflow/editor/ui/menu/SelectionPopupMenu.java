package com.ownProject.rigflow.editor.ui.menu;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.Disableable;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.UIUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.SnapshotArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public class SelectionPopupMenu extends Table implements Disableable {
    private Drawable selectionRoundDrawable = EditorGlobals.skin.getDrawable("selection-round");

    public SelectionPopupMenu() {
        super(EditorGlobals.skin);
        this.setBackground("bg-panel-dark");
        this.pad(6.0f).defaults().fillX().expandX();
        this.addCaptureListener(new InputListener() {
            private int lastClickedIndex = -1;

            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int mouseButton) {
                inputEvent.stop();
                Actor clicked = inputEvent.getTarget();
                if (!(clicked instanceof PopupMenuItemButton)) {
                    clicked = clicked.getParent();
                }
                if (!(clicked instanceof PopupMenuItemButton)) {
                    return false;
                }
                EditorGlobals.stage.setKeyboardFocus(SelectionPopupMenu.this);
                PopupMenuItemButton clickedButton = (PopupMenuItemButton)clicked;
                Array<Actor> children = getChildren();
                if (EditorGlobals.isCtrlDown() || mouseButton == Input.Buttons.RIGHT) {
                    clickedButton.setChecked(!clickedButton.isChecked());
                } else {
                    if (!EditorGlobals.isShiftDown()) {
                        for (Actor actor : children) {
                            if (actor == clickedButton) continue;
                            ((PopupMenuItemButton)actor).setChecked(false);
                        }
                    }
                    clickedButton.setChecked(true);
                }
                if (this.lastClickedIndex != -1 && EditorGlobals.isShiftDown()) {
                    if (!EditorGlobals.isCtrlDown()) {
                        setAllChecked(false);
                    }
                    int rangeStart = this.lastClickedIndex;
                    int rangeEnd = clickedButton.getZIndex();
                    if (rangeStart > rangeEnd) {
                        int swap = rangeEnd;
                        rangeEnd = rangeStart;
                        rangeStart = swap;
                    }
                    for (int j = rangeStart; j <= rangeEnd; ++j) {
                        ((PopupMenuItemButton)children.get(j)).setChecked(true);
                    }
                } else {
                    this.lastClickedIndex = clickedButton.getZIndex();
                }
                return false;
            }

            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (keycode == Keys.A && UIUtils.ctrl()) {
                    setAllChecked(true);
                    return true;
                }
                return false;
            }
        });
    }

    @Override
    public void drawBackground(Batch batch, float alpha, float originX, float originY) {
        super.drawBackground(batch, alpha, originX, originY);
        Actor firstChecked = null;
        SnapshotArray<Actor> childActors = this.getChildren();
        int childCount = childActors.size;
        int index;
        for (index = 0; index < childCount; ++index) {
            PopupMenuItemButton button = (PopupMenuItemButton)childActors.get(index);
            if (button.isChecked()) {
                firstChecked = button;
                break;
            }
        }
        if (firstChecked == null) {
            return;
        }
        float top = firstChecked.getTop();
        float bottom = firstChecked.getY();
        float left = firstChecked.getX();
        float rowWidth = firstChecked.getWidth();
        for (++index; index < childCount; ++index) {
            PopupMenuItemButton nextButton = (PopupMenuItemButton)childActors.get(index);
            if (top != -1.0f && nextButton.getTop() != bottom) {
                this.selectionRoundDrawable.draw(batch, originX + left, originY + bottom, rowWidth, top - bottom);
                top = -1.0f;
            }
            if (!nextButton.isChecked()) {
                if (top != -1.0f) {
                    this.selectionRoundDrawable.draw(batch, originX + left, originY + bottom, rowWidth, top - bottom);
                }
                top = -1.0f;
            } else {
                if (top == -1.0f) {
                    top = nextButton.getTop();
                }
                bottom = nextButton.getY();
            }
        }
        if (top != -1.0f) {
            this.selectionRoundDrawable.draw(batch, originX + left, originY + bottom, rowWidth, top - bottom);
        }
    }

    public PopupMenuItemButton addItem(String iconName, String text, Object userObject) {
        PopupMenuItemButton button = new PopupMenuItemButton(iconName, text);
        button.setUserObject(userObject);
        this.add(button).row();
        return button;
    }

    public final void setAllChecked(boolean checked) {
        for (Actor actor : this.getChildren()) {
            ((PopupMenuItemButton)actor).setChecked(checked);
        }
    }

    @Override
    public String toString() {
        return this.getClass().getName();
    }

    private boolean disabled;

    @Override
    public boolean isDisabled() {
        return this.disabled;
    }

    @Override
    public void setDisabled(boolean disabled) {
        this.disabled = disabled;
    }
}
