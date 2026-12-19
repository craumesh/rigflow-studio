package com.ownProject.rigflow.editor.ui.color;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener.FocusEvent;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;

public final class ColorTintPickerTable extends Table {
    CheckBox checkBox;
    TextField textField;
    private int channel;
    float channelValue;
    final ColorChooser colorChooser;

    public ColorTintPickerTable(ColorChooser chooser, String labelText, int channelIndex) {
        super(EditorGlobals.skin);
        this.colorChooser = chooser;
        this.channel = channelIndex;
        this.checkBox = new EditorCheckBox(labelText, "radio");
        this.checkBox.getLabelCell().expandX();
        this.checkBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (colorChooser.colorPickerSquare == null) {
                    return;
                }
                colorChooser.colorPickerSquare.setMode(channelIndex);
                if (channelIndex == 0) {
                    colorChooser.channelSlider.setValue(1.0f - colorChooser.hueTable.channelValue / 360.0f);
                } else if (channelIndex == 2) {
                    colorChooser.channelSlider.setValue(colorChooser.saturationTable.channelValue / 100.0f);
                } else if (channelIndex == 1) {
                    colorChooser.channelSlider.setValue(colorChooser.brightnessTable.channelValue / 100.0f);
                } else if (channelIndex == 3) {
                    colorChooser.channelSlider.setValue(colorChooser.redTable.channelValue / 255.0f);
                } else if (channelIndex == 4) {
                    colorChooser.channelSlider.setValue(colorChooser.greenTable.channelValue / 255.0f);
                } else if (channelIndex == 5) {
                    colorChooser.channelSlider.setValue(colorChooser.blueTable.channelValue / 255.0f);
                }
            }
        });
        this.textField = new EditorTextField("");
        this.defaults().space(5.0f);
        this.add(this.checkBox).left().expandX();
        this.add(this.textField).width(EditorGlobals.scaleCeil(43.0f));
        this.textField.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (keycode == Keys.ENTER || keycode == Keys.TAB) {
                    inputEvent.stop();
                }
                if (keycode == Keys.ENTER) {
                    applyTextInput();
                }
                return true;
            }
        });
        this.textField.addListener(new FocusListener() {
            @Override
            public void keyboardFocusChanged(FocusEvent focusEvent, Actor actor, boolean focused) {
                if (focused) {
                    textField.selectAll();
                } else {
                    colorChooser.updateColor(true);
                }
            }
        });
        this.textField.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                applyTextInput();
            }
        });
    }

     void applyTextInput() {
        try {
            this.channelValue = EditorGlobals.parseFloat(this.textField.getText());
        }
        catch (Throwable ignored) {
            // not a number: keep the previous channel value
        }
        if (this.channel == 0 || this.channel == 2 || this.channel == 1) {
            this.colorChooser.colorPickerSquare.setHsv(this.colorChooser.hueTable.channelValue / 360.0f, this.colorChooser.saturationTable.channelValue / 100.0f, this.colorChooser.brightnessTable.channelValue / 100.0f);
        } else {
            this.colorChooser.colorPickerSquare.setRgb((int)this.colorChooser.redTable.channelValue, (int)this.colorChooser.greenTable.channelValue, (int)this.colorChooser.blueTable.channelValue);
        }
        this.colorChooser.alphaSlider.setValue(MathUtils.clamp(this.colorChooser.alphaTable.channelValue, 0.0f, 255.0f) / 255.0f);
        this.colorChooser.updateColor(false);
    }

    public void setChannelValue(float value, boolean force) {
        this.channelValue = value;
        if (!force && EditorGlobals.stage.getKeyboardFocus() == this.textField) {
            return;
        }
        this.textField.setText(Integer.toString(Math.round(value)));
    }
}

