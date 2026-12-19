package com.ownProject.rigflow.editor.ui.color;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Dialog;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.dialog.EditorDialog;

public class ColorChooserDialog extends EditorDialog {
    private static float lastX = -1.0f;
    private static float lastY = -1.0f;
    private static int lastMode = 0;
    static int maxSquareSize = 450;
    public ColorChooser colorChooser;
    /**
     * False until this constructor has returned. Restoring the last mode below changes the picker square's mode,
     * which reports the (unchanged) color; a subclass's fields are not set yet then, so nothing is passed on.
     */
    private boolean notifyColorChanges;

    public ColorChooserDialog(String title, Color color, boolean showAlpha) {
        super(title);
        this.dimsBackground = false;
        this.setResizable(true);
        this.colorChooser = new ColorChooser(color, showAlpha) {
            @Override
            protected void colorChanged(Color color) {
                if (notifyColorChanges) {
                    onColorChanged(color);
                }
            }
        };
        if (lastMode == 0) {
            this.colorChooser.hueTable.checkBox.setChecked(true);
        } else if (lastMode == 2) {
            this.colorChooser.saturationTable.checkBox.setChecked(true);
        } else if (lastMode == 1) {
            this.colorChooser.brightnessTable.checkBox.setChecked(true);
        } else if (lastMode == 3) {
            this.colorChooser.redTable.checkBox.setChecked(true);
        } else if (lastMode == 4) {
            this.colorChooser.greenTable.checkBox.setChecked(true);
        } else if (lastMode == 5) {
            this.colorChooser.blueTable.checkBox.setChecked(true);
        }
        this.addCaptureListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (keycode == Keys.ENTER) {
                    result(Boolean.TRUE);
                    hide();
                    return true;
                }
                return false;
            }
        });
        Table table = this.getContentTable();
        table.pad(10.0f, 12.0f, 10.0f, 11.0f);
        table.add(this.colorChooser);
        this.button(EditorGlobals.createImageTextButton(EditorGlobals.localize("OK"), "ok"), Boolean.TRUE).button(EditorGlobals.createImageTextButton(EditorGlobals.localize("Cancel"), "cancel"), Boolean.FALSE).key(Keys.ENTER, Boolean.TRUE).key(Keys.ESCAPE, Boolean.FALSE);
        this.notifyColorChanges = true;
    }

    @Override
    public Dialog show(Stage targetStage) {
        super.show(targetStage);
        targetStage.setKeyboardFocus(this.colorChooser.hexField);
        if (lastX != -1.0f && lastY != -1.0f) {
            this.setPosition(lastX, lastY);
        }
        return this;
    }

    @Override
    public void onResult(Object result) {
        EditorGlobals.stage.setKeyboardFocus((Actor)null);
        lastMode = this.colorChooser.colorPickerSquare.mode;
        lastX = this.getX();
        lastY = this.getY();
        if (!((Boolean)result)) {
            this.onCancel();
        } else {
            this.onColorSelected(this.colorChooser.getSelectedColor());
        }
    }

    @Override
    public float getMinWidth() {
        return 200.0f;
    }

    @Override
    public float getMinHeight() {
        return 200.0f;
    }

    protected void onCancel() {
    }

    protected void onColorChanged(Color color) {
    }

    protected void onColorSelected(Color color) {
    }
}

