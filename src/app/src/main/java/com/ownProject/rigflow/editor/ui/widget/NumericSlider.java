package com.ownProject.rigflow.editor.ui.widget;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.Slider.SliderStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField.TextFieldStyle;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.Disableable;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener.FocusEvent;
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.TiledDrawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Pools;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.i18n.FontMetricsCache;

public class NumericSlider extends Table implements Disableable {
    public EditorTextField textField;
    public Slider slider;
    public float value;
    public boolean isIntegerOnly;
    public float minValue;
    public float maxValue;
    public int decimals = 1;
    public boolean clampToSliderMin;
    public boolean clampToSliderMax;
    boolean isUpdatingSlider;
    public TiledDrawable bgSeparatorVertDrawable;
    public boolean shouldRecordUndo = true;

    public NumericSlider(String name, float x, float y, float z) {
        this(name, x, y, z, "roundLeftOpen", "default-horizontal");
    }

    public NumericSlider(String name, float x, float y, float z, String textFieldStyleName, String sliderStyleName) {
        super(EditorGlobals.skin);
        this.minValue = x;
        this.maxValue = y;
        this.textField = new EditorTextField("", textFieldStyleName);
        this.textField.setName("numtext|" + name);
        int alignment = Align.right;
        EditorTextField editorTextField = this.textField;
        this.textField.setAlignment(alignment);
        editorTextField = this.textField;
        this.textField.setStyle(new TextFieldStyle(editorTextField.getStyle()));
        editorTextField = this.textField;
        this.textField.getStyle().font = EditorGlobals.numberFont;
        this.slider = new Slider(x, y, z, false, EditorGlobals.skin, sliderStyleName) {
            @Override
            public float clamp(float value) {
                if (clampToSliderMin) {
                    value = Math.max(value, this.getMinValue());
                }
                if (clampToSliderMax) {
                    value = Math.min(value, this.getMaxValue());
                }
                value = Math.max(value, minValue);
                value = Math.min(value, maxValue);
                if (isIntegerOnly) {
                    value = EditorGlobals.floorSnap(value);
                } else {
                    double scale = Math.pow(10.0, decimals);
                    value = (float)((double)Math.round((double)value * scale) / scale);
                }
                return value;
            }

            @Override
            public float snap(float value) {
                float snapped = getSnapValue(value);
                return Float.isNaN(snapped) ? super.snap(value) : snapped;
            }
        };
        this.slider.setName("numslider|" + name);
        if (sliderStyleName.equals("noTrackRoundFill")) {
            Slider.SliderStyle sliderStyle = new SliderStyle(this.slider.getStyle());
            sliderStyle.knobBefore = new NinePatchDrawable((NinePatchDrawable)sliderStyle.knobBefore) {
                @Override
                public void draw(Batch batch, float x, float y, float width, float height) {
                    super.draw(batch, x - 1.0f, y, width, height);
                }
            };
            sliderStyle.disabledKnobBefore = new NinePatchDrawable((NinePatchDrawable)sliderStyle.disabledKnobBefore) {
                @Override
                public void draw(Batch batch, float x, float y, float width, float height) {
                    super.draw(batch, x - 1.0f, y, width, height);
                }
            };
            this.slider.setStyle(sliderStyle);
        }
        if (sliderStyleName.contains("noTrack")) {
            this.setSeparatorPosition(0.5f);
        }
        float textFieldWidth = FontMetricsCache.getNumberWidth(6) + 1.0f;
        this.padTop(-1.0f).padBottom(-1.0f);
        this.add(this.textField).padBottom(1.0f).width(textFieldWidth).padTop(textFieldStyleName.equals("blank") ? -1.0f : 1.0f).space(textFieldStyleName.equals("blank") ? 3.0f : 0.0f);
        this.add(this.slider).padRight(1.0f).expandX().fillX().minWidth(4.0f);
        this.textField.addCaptureListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                changeEvent.stop();
            }
        });
        this.textField.addListener(new FocusListener() {
            @Override
            public void keyboardFocusChanged(FocusEvent focusEvent, Actor actor, boolean focused) {
                if (!focused) {
                    String text = textField.getText();
                    NumericSlider target = NumericSlider.this;
                    try {
                        float parsed = Float.parseFloat(text.replace(",", "."));
                        target.setValue(Float.isFinite(parsed) ? parsed : target.value);
                    }
                    catch (NumberFormatException e) {
                        NumericSlider targetSlider = target;
                        targetSlider.setValue(targetSlider.value);
                    }
                }
            }
        });
        this.textField.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (keycode == Keys.ENTER) {
                    EditorGlobals.stage.setKeyboardFocus((Actor)null);
                    inputEvent.stop();
                    return true;
                }
                return false;
            }
        });
        this.slider.addListener(new ChangeListener() {
            private boolean isDragging;

            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (isUpdatingSlider) {
                    return;
                }
                shouldRecordUndo = false;
                if (slider.isDragging()) {
                    if (!this.isDragging) {
                        this.isDragging = true;
                        shouldRecordUndo = true;
                    }
                } else {
                    this.isDragging = false;
                    value = Integer.MIN_VALUE;
                }
                setValue(EditorGlobals.roundDecimals(slider.getValue(), decimals));
                shouldRecordUndo = true;
                changeEvent.stop();
            }
        });
    }

    public float getSnapValue(float value) {
        return Float.NaN;
    }

    public final void setRange(float min, float max) {
        this.minValue = min;
        this.maxValue = max;
        this.slider.setRange(min, max);
    }

    public final void setSeparatorPosition(float position) {
        Drawable background = this.slider.getStyle().background;
        this.bgSeparatorVertDrawable = this.getSkin().getTiledDrawable("bg-separatorVert");
        SliderStyle sliderStyle = new SliderStyle(this.slider.getStyle());
        sliderStyle.background = new BaseDrawable(background) {
            @Override
            public void draw(Batch batch, float x, float y, float width, float height) {
                background.draw(batch, x, y, width, height);
                if (bgSeparatorVertDrawable != null) {
                    bgSeparatorVertDrawable.draw(batch, x + ((int)(width * position + 1.0f)) - bgSeparatorVertDrawable.getMinWidth(), y + 2.0f, bgSeparatorVertDrawable.getMinWidth(), height - 4.0f);
                }
            }
        };
        this.slider.setStyle(sliderStyle);
    }

    public static float sanitizeValue(float value, float fallbackValue, float minValue, float maxValue, boolean isIntegerOnly) {
        float sanitized = Float.isFinite(value)
            ? value
            : (Float.isFinite(fallbackValue) ? fallbackValue : 0.0f);
        sanitized = Math.max(sanitized, minValue);
        sanitized = Math.min(sanitized, maxValue);
        if (isIntegerOnly) {
            sanitized = EditorGlobals.floorSnap(sanitized);
        }
        return sanitized;
    }

    public final void setValue(float newValue) {
        float oldValue = this.value;
        newValue = NumericSlider.sanitizeValue(newValue, oldValue, this.minValue, this.maxValue, this.isIntegerOnly);
        this.isUpdatingSlider = true;
        this.slider.setValue(newValue);
        this.isUpdatingSlider = false;
        this.value = newValue;
        this.updateText();
        if (oldValue != newValue) {
            ChangeEvent changeEvent = Pools.obtain(ChangeEvent.class);
            this.fire(changeEvent);
            Pools.free(changeEvent);
        }
    }

    private void updateText() {
        if (this.textField.isDisabled()) {
            this.textField.setText("");
            return;
        }
        if (this.value == ((int)this.value)) {
            this.textField.setText("" + (int)this.value);
        } else {
            this.textField.setText(Float.toString(this.value));
        }
    }

    @Override
    public final boolean isDisabled() {
        return this.textField.isDisabled();
    }

    public final void setDisabled(boolean disabled) {
        if (this.textField.isDisabled() == disabled) {
            return;
        }
        this.textField.setDisabled(disabled);
        this.slider.setDisabled(disabled);
        this.updateText();
    }

    public final void addViewportHighlightListener() {
        this.addListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                EditorGlobals.viewport.isDraggingSlider = true;
                return true;
            }

            @Override
            public void touchUp(InputEvent inputEvent, float x, float y, int pointer, int button) {
                EditorGlobals.viewport.isDraggingSlider = false;
            }
        });
    }
}

