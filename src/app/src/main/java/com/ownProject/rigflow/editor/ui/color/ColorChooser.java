package com.ownProject.rigflow.editor.ui.color;

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox.CheckBoxStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Slider;
import com.badlogic.gdx.scenes.scene2d.ui.Slider.SliderStyle;
import com.badlogic.gdx.scenes.scene2d.ui.Stack;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.ui.Value.Fixed;
import com.badlogic.gdx.scenes.scene2d.utils.BaseDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener;
import com.badlogic.gdx.scenes.scene2d.utils.FocusListener.FocusEvent;
import com.badlogic.gdx.scenes.scene2d.utils.SpriteDrawable;
import com.badlogic.gdx.scenes.scene2d.utils.TiledDrawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.widget.EditorButtonGroup;
import com.ownProject.rigflow.editor.ui.widget.EditorTextField;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import java.util.Locale;

public class ColorChooser extends Table {
    ColorPickerSquare colorPickerSquare;
    Slider channelSlider;
    Slider alphaSlider;
    ColorTintPickerTable hueTable;
    ColorTintPickerTable saturationTable;
    ColorTintPickerTable brightnessTable;
    ColorTintPickerTable redTable;
    ColorTintPickerTable greenTable;
    ColorTintPickerTable blueTable;
    ColorTintPickerTable alphaTable;
    TextField hexField;
    private SpriteDrawable previewDrawable;
    private ChannelGradientDrawable channelDrawable;
    private AlphaGradientDrawable alphaDrawable;
    Drawable frameDrawable;
    private ImageWidget checkerImage;
    private Stack previewStack;
    public boolean isOpaquePreview;
    private Cell<Table> sideCell;
    private Table sideTable;
    private boolean hasAlpha;
    private float cachedPrefWidth;
    private float cachedPrefHeight;

    public ColorChooser(Color initialColor, boolean showAlpha) {
        super(EditorGlobals.skin);
        this.hasAlpha = showAlpha;
        this.frameDrawable = EditorGlobals.skin.newDrawable("bg-round", UiTheme.current().borderControl);
        SliderStyle sliderStyle = new SliderStyle();
        this.alphaDrawable = new AlphaGradientDrawable(this);
        sliderStyle.background = this.alphaDrawable;
        sliderStyle.knob = EditorGlobals.skin.getDrawable("colorchooser-x");
        this.alphaSlider = new Slider(0.0f, 1.0f, 1.0E-4f, true, sliderStyle);
        this.alphaSlider.setValue(showAlpha ? initialColor.a : 1.0f);
        sliderStyle = new SliderStyle();
        this.channelDrawable = new ChannelGradientDrawable(this);
        sliderStyle.background = this.channelDrawable;
        sliderStyle.knob = EditorGlobals.skin.getDrawable("colorchooser-x");
        this.channelSlider = new Slider(0.0f, 1.0f, 1.0E-4f, true, sliderStyle);
        Drawable checkerDrawable = (Drawable)EditorGlobals.skin.getTiledDrawable("colorchooser-squares");
        this.previewDrawable = (SpriteDrawable)EditorGlobals.skin.newDrawable("white", new Color(Color.WHITE));
        this.previewDrawable.setMinWidth(32.0f);
        this.previewDrawable.setMinHeight(32.0f);
        this.hexField = new EditorTextField("");
        this.hueTable = new ColorTintPickerTable(this, "H:", 0);
        this.saturationTable = new ColorTintPickerTable(this, "S:", 2);
        this.brightnessTable = new ColorTintPickerTable(this, "B:", 1);
        this.redTable = new ColorTintPickerTable(this, "R:", 3);
        this.greenTable = new ColorTintPickerTable(this, "G:", 4);
        this.blueTable = new ColorTintPickerTable(this, "B:", 5);
        new EditorButtonGroup(this.hueTable.checkBox, this.saturationTable.checkBox, this.brightnessTable.checkBox, this.redTable.checkBox, this.greenTable.checkBox, this.blueTable.checkBox);
        this.alphaTable = new ColorTintPickerTable(this, "A:", 5);
        this.alphaTable.getCell(this.alphaTable.checkBox).right().spaceRight(6.0f);
        CheckBox alphaCheckBoxStyle = this.alphaTable.checkBox;
        CheckBox.CheckBoxStyle checkBoxStyle = new CheckBoxStyle(alphaCheckBoxStyle.getStyle());
        checkBoxStyle.checkboxOn = null;
        checkBoxStyle.checkboxOff = null;
        checkBoxStyle.checkboxOver = null;
        this.alphaTable.checkBox.setStyle(checkBoxStyle);
        this.checkerImage = new ImageWidget(checkerDrawable);
        this.previewStack = new Stack(new ImageWidget(this.previewDrawable), new ImageWidget(this.frameDrawable));
        this.colorPickerSquare = new ColorPickerSquare(this, EditorGlobals.skin.getDrawable("colorchooser-x")) {
            @Override
            protected void colorChanged() {
                updateColor(false);
            }
        };
        this.colorPickerSquare.setRgb(Math.round(initialColor.r * 255.0f), Math.round(initialColor.g * 255.0f), Math.round(initialColor.b * 255.0f));
        this.brightnessTable.checkBox.setChecked(true);
        this.sideTable = new Table();
        this.sideTable.padLeft(8.0f).defaults().fillX().space(5.0f);
        float previewSize = EditorGlobals.ceilScaled(74.0f);
        this.sideTable.add(this.previewStack).prefSize(Fixed.valueOf(previewSize)).row();
        this.sideTable.add(this.hueTable).spaceTop(10.0f).row();
        this.sideTable.add(this.saturationTable).row();
        this.sideTable.add(this.brightnessTable).row();
        this.sideTable.add(this.redTable).spaceTop(10.0f).row();
        this.sideTable.add(this.greenTable).row();
        this.sideTable.add(this.blueTable).row();
        if (showAlpha) {
            this.sideTable.add(this.alphaTable).spaceTop(10.0f).row();
        }
        this.sideTable.add(this.hexField).prefWidth(0.0f).minWidth(0.0f).spaceTop(10.0f).padBottom(-1.0f);
        this.defaults().top().minHeight(0.0f);
        if (showAlpha) {
            this.add(this.alphaSlider).fillY().width(27.0f);
        }
        this.add(this.colorPickerSquare).center().prefSize(new Value() {
            @Override
            public float get(Actor actor) {
                return Math.min(ColorChooserDialog.maxSquareSize, Math.min(getWidth(), getHeight()));
            }
        }).space(8.0f);
        this.add(this.channelSlider).fillY().width(27.0f);
        this.sideCell = this.add(this.sideTable);
        this.alphaSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                updateColor(false);
            }
        });
        this.channelSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                int mode = colorPickerSquare.mode;
                float sliderValue = channelSlider.getValue();
                if (mode == 0 || mode == 2 || mode == 1) {
                    if (mode == 0) {
                        ColorChooser.this.hueTable.setChannelValue((1.0f - sliderValue) * 360.0f, false);
                    } else if (mode == 2) {
                        ColorChooser.this.saturationTable.setChannelValue(sliderValue * 100.0f, false);
                    } else if (mode == 1) {
                        ColorChooser.this.brightnessTable.setChannelValue(sliderValue * 100.0f, false);
                    }
                    colorPickerSquare.setHsv(hueTable.channelValue / 360.0f, saturationTable.channelValue / 100.0f, brightnessTable.channelValue / 100.0f);
                } else {
                    if (mode == 3) {
                        ColorChooser.this.redTable.setChannelValue(sliderValue * 255.0f, false);
                    } else if (mode == 4) {
                        ColorChooser.this.greenTable.setChannelValue(sliderValue * 255.0f, false);
                    } else if (mode == 5) {
                        ColorChooser.this.blueTable.setChannelValue(sliderValue * 255.0f, false);
                    }
                    colorPickerSquare.setRgb((int)redTable.channelValue, (int)greenTable.channelValue, (int)blueTable.channelValue);
                }
            }
        });
        this.hexField.addListener(new InputListener() {
            @Override
            public boolean keyDown(InputEvent inputEvent, int keycode) {
                if (keycode == Keys.ENTER) {
                    inputEvent.stop();
                    EditorGlobals.stage.setKeyboardFocus(null);
                }
                return true;
            }
        });
        this.hexField.addListener(new FocusListener() {
            @Override
            public void keyboardFocusChanged(FocusEvent focusEvent, Actor actor, boolean focused) {
                if (focused) {
                    hexField.selectAll();
                } else {
                    parseHexField(true);
                }
            }
        });
        this.hexField.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                parseHexField(false);
            }
        });
        this.setSize(99999.0f, 99999.0f);
        super.layout();
        this.cachedPrefWidth = super.getPrefWidth();
        this.cachedPrefHeight = super.getPrefHeight();
    }

    @Override
    public void setColor(Color color) {
        this.alphaSlider.setValue(this.alphaSlider.hasParent() ? color.a : 1.0f);
        this.colorPickerSquare.setRgb(Math.round(color.r * 255.0f), Math.round(color.g * 255.0f), Math.round(color.b * 255.0f));
    }

    @Override
    public void layout() {
        if (this.getWidth() < 264.0f || this.getHeight() < 261.0f) {
            this.sideCell.setActor(null);
        } else {
            this.sideCell.setActor(this.sideTable);
        }
        super.layout();
    }

    @Override
    public float getPrefWidth() {
        return this.cachedPrefWidth;
    }

    @Override
    public float getPrefHeight() {
        return this.cachedPrefHeight;
    }

    @Override
    public float getMinHeight() {
        return 0.0f;
    }

    final void parseHexField(boolean force) {
        String text = this.hexField.getText().toUpperCase(Locale.ROOT);
        String hex = "";
        for (int i = 0; i < text.length(); ++i) {
            char c = text.charAt(i);
            if (c != '0' && c != '1' && c != '2' && c != '3' && c != '4' && c != '5' && c != '6' && c != '7' && c != '8' && c != '9' && c != '0' && c != 'A' && c != 'B' && c != 'C' && c != 'D' && c != 'E' && c != 'F') continue;
            hex += c;
        }
        while (hex.length() < 6) {
            hex += "0";
        }
        if (hex.length() == 6) {
            hex += "FF";
        }
        while (hex.length() < 8) {
            hex += "0";
        }
        if (hex.length() == 8) {
            try {
                int rgba = (int)Long.parseLong(hex, 16);
                this.colorPickerSquare.setRgb(rgba >>> 24, rgba >> 16 & 0xFF, rgba >> 8 & 0xFF);
                if (this.hasAlpha) {
                    this.alphaSlider.setValue((rgba & 0xFF) / 255.0f);
                }
            }
            catch (Throwable ignored) {
                // not valid hex: keep the current color
            }
        }
        this.updateColor(force);
    }

    public final void updateColor(boolean force) {
        Color color = this.getSelectedColor();
        if (this.isOpaquePreview) {
            this.previewDrawable.getSprite().setColor(color.r, color.g, color.b, 1.0f);
            this.checkerImage.remove();
        } else {
            this.previewDrawable.getSprite().setColor(color);
            this.previewDrawable.getSprite().getColor();
            if (color.a < 0.999f) {
                this.previewStack.addActorAt(0, this.checkerImage);
            } else {
                this.checkerImage.remove();
            }
        }
        this.hueTable.setChannelValue(this.colorPickerSquare.hue * 360.0f, force);
        this.saturationTable.setChannelValue(this.colorPickerSquare.saturation * 100.0f, force);
        this.brightnessTable.setChannelValue(this.colorPickerSquare.brightness * 100.0f, force);
        this.redTable.setChannelValue(this.colorPickerSquare.red, force);
        this.greenTable.setChannelValue(this.colorPickerSquare.green, force);
        this.blueTable.setChannelValue(this.colorPickerSquare.blue, force);
        this.alphaTable.setChannelValue(this.alphaSlider.getValue() * 255.0f, force);
        if (force || EditorGlobals.stage.getKeyboardFocus() != this.hexField) {
            String hex;
            if (this.hasAlpha) {
                hex = Integer.toHexString((this.colorPickerSquare.red << 24) + (this.colorPickerSquare.green << 16) + (this.colorPickerSquare.blue << 8) + Math.round(this.alphaSlider.getValue() * 255.0f)).toUpperCase(Locale.ROOT);
                while (hex.length() < 8) {
                    hex = "0" + hex;
                }
            } else {
                hex = Integer.toHexString((this.colorPickerSquare.red << 16) + (this.colorPickerSquare.green << 8) + this.colorPickerSquare.blue).toUpperCase(Locale.ROOT);
                while (hex.length() < 6) {
                    hex = "0" + hex;
                }
            }
            this.hexField.setText(hex);
        }
        this.colorChanged(color);
    }

    protected void colorChanged(Color color) {
    }

    public final Color getSelectedColor() {
        return new Color(this.colorPickerSquare.red / 255.0f, this.colorPickerSquare.green / 255.0f, this.colorPickerSquare.blue / 255.0f, this.alphaSlider.getValue());
    }

    static int hsvToRgba(float hue, float saturation, float brightness) {
        float r = 0.0f;
        float g = 0.0f;
        float b = 0.0f;
        if (MathUtils.isZero(saturation)) {
            r = brightness;
            g = brightness;
            b = brightness;
        } else {
            float sector = (hue - (float)Math.floor(hue)) * 6.0f;
            float fraction = sector - (float)Math.floor(sector);
            float p = brightness * (1.0f - saturation);
            float q = brightness * (1.0f - saturation * fraction);
            float t = brightness * (1.0f - saturation * (1.0f - fraction));
            switch ((int)sector) {
                case 0:
                    r = brightness;
                    g = t;
                    b = p;
                    break;
                case 1:
                    r = q;
                    g = brightness;
                    b = p;
                    break;
                case 2:
                    r = p;
                    g = brightness;
                    b = t;
                    break;
                case 3:
                    r = p;
                    g = q;
                    b = brightness;
                    break;
                case 4:
                    r = t;
                    g = p;
                    b = brightness;
                    break;
                case 5:
                    r = brightness;
                    g = p;
                    b = q;
            }
        }
        return (int)(r * 255.0f) << 24 | (int)(g * 255.0f) << 16 | (int)(b * 255.0f) << 8 | 0xFF;
    }

    static float[] rgbToHsv(int red, int green, int blue, float[] hsv) {
        float r = red / 255.0f;
        float g = green / 255.0f;
        float b = blue / 255.0f;
        float max = r > g ? r : g;
        if (b > max) {
            max = b;
        }
        float min = r < g ? r : g;
        if (b < min) {
            min = b;
        }
        float brightness = max;
        float saturation = !MathUtils.isZero(max) ? (max - min) / max : 0.0f;
        if (MathUtils.isZero(saturation)) {
            r = 0.0f;
        } else {
            float redDelta = (max - r) / (max - min);
            float greenDelta = (max - g) / (max - min);
            b = (max - b) / (max - min);
            r = MathUtils.isEqual(r, max) ? b - greenDelta : (MathUtils.isEqual(g, max) ? redDelta + 2.0f - b : greenDelta + 4.0f - redDelta);
            r /= 6.0f;
            if (r < 0.0f) {
                r += 1.0f;
            }
        }
        hsv[0] = r;
        hsv[1] = saturation;
        hsv[2] = brightness;
        return hsv;
    }

    public static final class AlphaGradientDrawable extends TiledDrawable {
        private Texture texture;
        private float lastHeight;
        private ColorChooser colorChooser;

        public AlphaGradientDrawable(ColorChooser chooser) {
            super(EditorGlobals.skin.getRegion("colorchooser-squares"));
            this.colorChooser = chooser;
            this.setMinWidth(27.0f);
            this.setTopHeight(-9.0f);
            this.setBottomHeight(-9.0f);
        }

        @Override
        public void draw(Batch batch, float x, float y, float width, float height) {
            if (height != this.lastHeight) {
                this.lastHeight = height;
                Pixmap pixmap = new Pixmap((int)width, (int)height, Format.RGBA8888);
                float r = this.colorChooser.colorPickerSquare.red / 255.0f;
                float g = this.colorChooser.colorPickerSquare.green / 255.0f;
                float b = this.colorChooser.colorPickerSquare.blue / 255.0f;
                int row = 0;
                while (row < height) {
                    pixmap.setColor(r, g, b, 1.0f - row / height);
                    pixmap.drawLine(0, row, (int)width, row);
                    ++row;
                }
                if (this.texture != null) {
                    this.texture.dispose();
                }
                this.texture = new Texture(pixmap);
                pixmap.dispose();
            }
            super.draw(batch, x, y, width, height);
            batch.draw(this.texture, x, y, width, height);
            this.colorChooser.frameDrawable.draw(batch, x, y, width, height);
        }
    }

    public static final class ChannelGradientDrawable extends BaseDrawable {
        private Texture texture;
        private float lastHeight;
        private ColorChooser colorChooser;

        public ChannelGradientDrawable(ColorChooser chooser) {
            this.colorChooser = chooser;
            this.setMinWidth(27.0f);
            this.setTopHeight(-9.0f);
            this.setBottomHeight(-9.0f);
        }

        @Override
        public void draw(Batch batch, float x, float y, float width, float height) {
            if (height != this.lastHeight) {
                this.lastHeight = height;
                int pixelWidth = (int)width;
                Pixmap pixmap = new Pixmap(pixelWidth, (int)height, Format.RGBA8888);
                int mode = this.colorChooser.colorPickerSquare.mode;
                if (mode == 0 || mode == 1 || mode == 2) {
                    if (mode == 0) {
                        for (int row = 0; row < height; ++row) {
                            float hue = row / height;
                            pixmap.setColor(ColorChooser.hsvToRgba(hue, 1.0f, 1.0f));
                            pixmap.drawLine(0, row, pixelWidth, row);
                        }
                    } else if (mode == 2) {
                        for (int row = 0; row < height; ++row) {
                            float saturation = 1.0f - row / height;
                            pixmap.setColor(ColorChooser.hsvToRgba(this.colorChooser.colorPickerSquare.hue, saturation, this.colorChooser.colorPickerSquare.brightness));
                            pixmap.drawLine(0, row, pixelWidth, row);
                        }
                    } else {
                        for (int row = 0; row < height; ++row) {
                            float brightness = 1.0f - row / height;
                            pixmap.setColor(ColorChooser.hsvToRgba(this.colorChooser.colorPickerSquare.hue, this.colorChooser.colorPickerSquare.saturation, brightness));
                            pixmap.drawLine(0, row, pixelWidth, row);
                        }
                    }
                } else if (mode == 3) {
                    for (int row = 0; row < height; ++row) {
                        int red = 255 - (int)(row * 255 / height + 0.49);
                        pixmap.setColor((red << 24) + (this.colorChooser.colorPickerSquare.green << 16) + (this.colorChooser.colorPickerSquare.blue << 8) + 255);
                        pixmap.drawLine(0, row, pixelWidth, row);
                    }
                } else if (mode == 4) {
                    for (int row = 0; row < height; ++row) {
                        int green = 255 - (int)(row * 255 / height + 0.49);
                        pixmap.setColor((this.colorChooser.colorPickerSquare.red << 24) + (green << 16) + (this.colorChooser.colorPickerSquare.blue << 8) + 255);
                        pixmap.drawLine(0, row, pixelWidth, row);
                    }
                } else if (mode == 5) {
                    for (int row = 0; row < height; ++row) {
                        int blue = 255 - (int)(row * 255 / height + 0.49);
                        pixmap.setColor((this.colorChooser.colorPickerSquare.red << 24) + (this.colorChooser.colorPickerSquare.green << 16) + (blue << 8) + 255);
                        pixmap.drawLine(0, row, pixelWidth, row);
                    }
                }
                if (this.texture != null) {
                    this.texture.dispose();
                }
                this.texture = new Texture(pixmap);
                pixmap.dispose();
            }
            batch.draw(this.texture, x, y, width, height);
            this.colorChooser.frameDrawable.draw(batch, x, y, width, height);
        }
    }
}
