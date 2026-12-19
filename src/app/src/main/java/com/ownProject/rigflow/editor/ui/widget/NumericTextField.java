package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.ui.TextField.TextFieldStyle;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener.FocusEvent;
import com.badlogic.gdx.utils.Align;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.find.NumericFieldDragListener;

public class NumericTextField extends EditorTextField {
    public boolean restoreDefaultOnEnter = true;
    public float defaultValue;
    public boolean fireEnterOnChange = true;
    public Float parsedValue = null;
    public float scrollIncrement = 2.0f;
    public float dragIncrement = 1.0f;
    public boolean isInteger;
    public float minValue = Integer.MIN_VALUE;
    public int decimals;
    public int maxIntegerDigits;
    public boolean trimTrailingZero;

    public NumericTextField(float dragStep, String text) {
        this(dragStep, text, "default");
    }

    public NumericTextField(float dragStep, String text, String styleName) {
        super(text, styleName);
        TextField textField = (TextField)this;
        TextFieldStyle style = new TextFieldStyle(textField.getStyle());
        style.font = EditorGlobals.numberFont;
        this.setStyle(style);
        this.setAlignment(Align.right);
        if (dragStep != 0.0f) {
            this.addListener(new NumericFieldDragListener(this, dragStep));
        }
        this.addListener(new FocusListener() {
            @Override
            public void keyboardFocusChanged(FocusEvent focusEvent, Actor actor, boolean focused) {
                if (!focused && getText().length() > 0) {
                    setText("" + getValue());
                }
            }
        });
    }

    @Override
    public final void setText(String text) {
        String currentText = this.getText();
        if (currentText != null && currentText.equals(text)) {
            return;
        }
        text = text.trim();
        super.setText(text);
        if (text.isEmpty()) {
            this.parsedValue = null;
        } else {
            super.setText(this.formatValue(this.getValue()));
            try {
                this.parsedValue = EditorGlobals.parseFloat(text);
                if (this.parsedValue.floatValue() < this.minValue) {
                    this.parsedValue = this.minValue;
                }
                if (this.isInteger) {
                    this.parsedValue = Float.valueOf((int)EditorGlobals.floorSnap(this.parsedValue));
                }
            }
            catch (NumberFormatException ignored) {
                // not a number: keep the previous parsed value
            }
        }
    }

    private String formatValue(float value) {
        if (value < this.minValue) {
            value = this.minValue;
        }
        if (this.maxIntegerDigits > 0) {
            return EditorGlobals.formatRoundedDigits(value, this.decimals, this.maxIntegerDigits);
        }
        if (this.isInteger || this.trimTrailingZero) {
            return EditorGlobals.formatRounded(value, this.decimals);
        }
        return EditorGlobals.roundToString(value, this.decimals);
    }

    public void setValue(float value) {
        super.setText(this.formatValue(value));
        this.parsedValue = value;
    }

    public final float getValue() {
        String text = this.getText().trim();
        if (this.parsedValue != null && text.length() > 0) {
            float storedValue = this.parsedValue;
            try {
                switch (text.charAt(0)) {
                    case '+':
                        float sum = storedValue + EditorGlobals.parseFloat(text.substring(1));
                        text = "" + Math.max(this.minValue, Float.isNaN(sum) || Float.isInfinite(sum) ? 0.0f : sum);
                        break;
                    case '*':
                        float product = storedValue * EditorGlobals.parseFloat(text.substring(1));
                        text = "" + Math.max(this.minValue, Float.isNaN(product) || Float.isInfinite(product) ? 0.0f : product);
                        break;
                    case '/':
                        float quotient = storedValue / EditorGlobals.parseFloat(text.substring(1));
                        text = "" + Math.max(this.minValue, Float.isNaN(quotient) || Float.isInfinite(quotient) ? 0.0f : quotient);
                }
            }
            catch (NumberFormatException ignored) {
                // no number after the operator: use the text as typed
            }
            this.parsedValue = storedValue;
        }
        if (text.length() == 0) {
            return this.defaultValue;
        }
        try {
            if (this.isInteger) {
                return (int)Math.max(this.minValue, EditorGlobals.floorSnap(EditorGlobals.parseFloat(text)));
            }
            return Math.max(this.minValue, EditorGlobals.parseFloat(text));
        }
        catch (Throwable e) {
            return this.defaultValue;
        }
    }
}

