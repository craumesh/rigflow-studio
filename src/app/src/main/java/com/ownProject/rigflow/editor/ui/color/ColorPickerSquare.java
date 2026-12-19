package com.ownProject.rigflow.editor.ui.color;

import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Pixmap.Format;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.scenes.scene2d.utils.Disableable;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.ownProject.rigflow.editor.app.EditorGlobals;

public class ColorPickerSquare extends Widget implements Disableable {
    float hue = -1.0f;
    float saturation = -1.0f;
    float brightness = -1.0f;
    int red = -1;
    int green = -1;
    int blue = -1;
    int mode = 1;
    private Texture texture;
    private Drawable selectorDrawable;
    private float selectorX;
    private float selectorY;
    private int squareSize = ColorChooserDialog.maxSquareSize;
    private ColorChooser chooser;

    public ColorPickerSquare(ColorChooser colorChooser, Drawable selector) {
        this.chooser = colorChooser;
        this.selectorDrawable = selector;
        this.addListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                if (mode == 1 || mode == 2 || mode == 0) {
                    float[] picked = getHsvAt(x, y);
                    setHsv(picked[0], picked[1], picked[2]);
                } else {
                    int[] rgbAt = getRgbAt(x, y);
                    setRgb(rgbAt[0], rgbAt[1], rgbAt[2]);
                }
                return true;
            }

            @Override
            public void touchDragged(InputEvent inputEvent, float x, float y, int pointer) {
                this.touchDown(inputEvent, x, y, pointer, Input.Buttons.LEFT);
            }
        });
    }

    @Override
    public final void layout() {
        int size = (int)Math.min(this.getWidth(), this.getHeight());
        if (this.squareSize != size) {
            this.squareSize = Math.min(ColorChooserDialog.maxSquareSize, size);
            this.rebuildTexture();
        }
        this.updateSelector();
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        this.validate();
        Color tint = this.getColor();
        batch.setColor(tint.r, tint.g, tint.b, tint.a * parentAlpha);
        float drawX = Math.round(this.getX() + (this.getWidth() - this.squareSize) / 2.0f);
        float drawY = Math.round(this.getY() + (this.getHeight() - this.squareSize) / 2.0f);
        if (this.texture == null) {
            this.rebuildTexture();
        }
        batch.draw(this.texture, drawX, drawY, this.squareSize, this.squareSize);
        if (this.mode != 1 && this.mode != 2) {
            this.chooser.frameDrawable.draw(batch, drawX, drawY, this.squareSize, this.squareSize);
        }
        this.selectorDrawable.draw(batch, this.getX() + this.selectorX - 8.0f, this.getY() + this.selectorY - 8.0f, 17.0f, 17.0f);
    }

    public final void setMode(int newMode) {
        if (newMode != 0 && newMode != 2 && newMode != 1 && newMode != 3 && newMode != 4 && newMode != 5) {
            throw new IllegalArgumentException("The mode must be HUE, SAT, BRI, RED, GREEN, or BLUE.");
        }
        if (this.mode == newMode) {
            return;
        }
        this.mode = newMode;
        this.rebuildTexture();
        this.updateSelector();
        this.colorChanged();
    }

    protected void colorChanged() {
    }

    public final void setRgb(int newRed, int newGreen, int newBlue) {
        newRed = MathUtils.clamp(newRed, 0, 255);
        newGreen = MathUtils.clamp(newGreen, 0, 255);
        newBlue = MathUtils.clamp(newBlue, 0, 255);
        if (this.red == newRed && this.green == newGreen && this.blue == newBlue) {
            return;
        }
        Actor keyboardFocus = EditorGlobals.stage.getKeyboardFocus();
        boolean isRgbFieldFocused = keyboardFocus == this.chooser.redTable.textField || keyboardFocus == this.chooser.greenTable.textField || keyboardFocus == this.chooser.blueTable.textField;
        float[] hsv = new float[3];
        ColorChooser.rgbToHsv(newRed, newGreen, newBlue, hsv);
        if (isRgbFieldFocused || this.mode == 3 || this.mode == 4 || this.mode == 5) {
            int oldRed = this.red;
            int oldGreen = this.green;
            int oldBlue = this.blue;
            this.red = newRed;
            this.green = newGreen;
            this.blue = newBlue;
            this.hue = hsv[0];
            this.saturation = hsv[1];
            this.brightness = hsv[2];
            if (this.mode == 3) {
                if (oldRed != newRed) {
                    this.rebuildTexture();
                }
            } else if (this.mode == 4) {
                if (oldGreen != newGreen) {
                    this.rebuildTexture();
                }
            } else if (this.mode == 5 && oldBlue != newBlue) {
                this.rebuildTexture();
            }
        } else {
            this.setHsv(hsv[0], hsv[1], hsv[2]);
            return;
        }
        this.updateSelector();
        this.colorChanged();
    }

    public final void setHsv(float newHue, float newSaturation, float newBrightness) {
        newHue -= (float)Math.floor(newHue);
        newSaturation = MathUtils.clamp(newSaturation, 0.0f, 1.0f);
        newBrightness = MathUtils.clamp(newBrightness, 0.0f, 1.0f);
        if (MathUtils.isEqual(this.hue, newHue) && MathUtils.isEqual(this.saturation, newSaturation) && MathUtils.isEqual(this.brightness, newBrightness)) {
            return;
        }
        Actor keyboardFocus = EditorGlobals.stage.getKeyboardFocus();
        boolean isRgbFieldFocused = keyboardFocus == this.chooser.redTable.textField || keyboardFocus == this.chooser.greenTable.textField || keyboardFocus == this.chooser.blueTable.textField;
        Color color = new Color();
        Color.rgba8888ToColor(color, ColorChooser.hsvToRgba(newHue, newSaturation, newBrightness));
        if (isRgbFieldFocused || this.mode == 0 || this.mode == 1 || this.mode == 2) {
            float oldHue = this.hue;
            float oldBrightness = this.brightness;
            float oldSaturation = this.saturation;
            this.hue = newHue;
            this.saturation = newSaturation;
            this.brightness = newBrightness;
            this.red = Math.round(color.r * 255.0f);
            this.green = Math.round(color.g * 255.0f);
            this.blue = Math.round(color.b * 255.0f);
            if (this.mode == 0) {
                if (!MathUtils.isEqual(oldHue, this.hue)) {
                    this.rebuildTexture();
                }
            } else if (this.mode == 2) {
                if (!MathUtils.isEqual(oldSaturation, this.saturation)) {
                    this.rebuildTexture();
                }
            } else if (this.mode == 1 && !MathUtils.isEqual(oldBrightness, this.brightness)) {
                this.rebuildTexture();
            }
        } else {
            this.setRgb(Math.round(color.r * 255.0f), Math.round(color.g * 255.0f), Math.round(color.b * 255.0f));
            return;
        }
        this.updateSelector();
        this.colorChanged();
    }

    public final float[] getHsvAt(float x, float y) {
        if (this.mode == 3 || this.mode == 4 || this.mode == 5) {
            int[] rgb = this.getRgbAt(x, y);
            float[] hsv = new float[3];
            return ColorChooser.rgbToHsv(rgb[0], rgb[1], rgb[2], hsv);
        }
        x -= this.getWidth() / 2.0f - this.squareSize / 2.0f;
        y -= this.getHeight() / 2.0f - this.squareSize / 2.0f;
        if (this.mode == 1 || this.mode == 2) {
            y += this.getHeight() - this.squareSize;
            y = this.getHeight() - y;
            float radius = this.squareSize / 2.0f;
            float dx = x - this.squareSize / 2.0f;
            float dy = y - this.squareSize / 2.0f;
            double distance = Math.sqrt(dx * dx + dy * dy) / radius;
            double angle = Math.atan2(dy, dx) / (Math.PI * 2);
            if (distance > 1.0) {
                distance = 1.0;
            }
            if (this.mode == 1) {
                return new float[]{(float)(angle + 0.25), (float)distance, this.brightness};
            }
            return new float[]{(float)(angle + 0.25), this.saturation, (float)distance};
        }
        float sat = x / this.squareSize;
        float bri = y / this.squareSize;
        if (sat < 0.0f) {
            sat = 0.0f;
        }
        if (sat > 1.0f) {
            sat = 1.0f;
        }
        if (bri < 0.0f) {
            bri = 0.0f;
        }
        if (bri > 1.0f) {
            bri = 1.0f;
        }
        return new float[]{this.hue, sat, bri};
    }

    public final int[] getRgbAt(float x, float y) {
        if (this.mode == 1 || this.mode == 2 || this.mode == 0) {
            float[] hsv = this.getHsvAt(x, y);
            int rgba = ColorChooser.hsvToRgba(hsv[0], hsv[1], hsv[2]);
            int r = rgba >> 16 & 0xFF;
            int g = rgba >> 8 & 0xFF;
            return new int[]{r, g, rgba & 0xFF};
        }
        y -= this.getHeight() / 2.0f - this.squareSize / 2.0f;
        y += this.getHeight() - this.squareSize;
        y = this.getHeight() - y;
        x -= this.getWidth() / 2.0f - this.squareSize / 2.0f;
        int horizontal = (int)(x * 255.0f / this.squareSize);
        int vertical = (int)(y * 255.0f / this.squareSize);
        if (horizontal < 0) {
            horizontal = 0;
        }
        if (horizontal > 255) {
            horizontal = 255;
        }
        if (vertical < 0) {
            vertical = 0;
        }
        if (vertical > 255) {
            vertical = 255;
        }
        if (this.mode == 3) {
            return new int[]{this.red, horizontal, vertical};
        }
        if (this.mode == 4) {
            return new int[]{horizontal, this.green, vertical};
        }
        return new int[]{horizontal, vertical, this.blue};
    }

    private void updateSelector() {
        if (this.mode == 0 || this.mode == 2 || this.mode == 1) {
            double angle;
            if (this.mode == 0) {
                this.selectorX = (int)(this.saturation * this.squareSize + 0.5f);
                this.selectorY = this.squareSize - (int)(this.brightness * this.squareSize + 0.5f);
            } else if (this.mode == 2) {
                angle = (this.hue * 2.0f) * Math.PI - 1.5707963267948966;
                if (angle < 0.0) {
                    angle += Math.PI * 2;
                }
                double brightnessRadius = this.brightness * this.squareSize / 2.0f;
                this.selectorX = (int)(brightnessRadius * Math.cos(angle) + 0.5 + this.squareSize / 2.0);
                this.selectorY = (int)(brightnessRadius * Math.sin(angle) + 0.5 + this.squareSize / 2.0);
            } else if (this.mode == 1) {
                angle = (this.hue * 2.0f) * Math.PI - 1.5707963267948966;
                if (angle < 0.0) {
                    angle += Math.PI * 2;
                }
                double saturationRadius = this.saturation * this.squareSize / 2.0f;
                this.selectorX = (int)(saturationRadius * Math.cos(angle) + 0.5 + this.squareSize / 2.0);
                this.selectorY = (int)(saturationRadius * Math.sin(angle) + 0.5 + this.squareSize / 2.0);
            }
        } else if (this.mode == 3) {
            this.selectorX = (int)((this.green * this.squareSize) / 255.0f + 0.49f);
            this.selectorY = (int)((this.blue * this.squareSize) / 255.0f + 0.49f);
        } else if (this.mode == 4) {
            this.selectorX = (int)((this.red * this.squareSize) / 255.0f + 0.49f);
            this.selectorY = (int)((this.blue * this.squareSize) / 255.0f + 0.49f);
        } else if (this.mode == 5) {
            this.selectorX = (int)((this.red * this.squareSize) / 255.0f + 0.49f);
            this.selectorY = (int)((this.green * this.squareSize) / 255.0f + 0.49f);
        }
        this.selectorY = this.squareSize - this.selectorY;
        float offsetX = Math.round(this.getWidth() - this.squareSize) / 2;
        float offsetY = Math.round(this.getHeight() - this.squareSize) / 2;
        this.selectorX += offsetX;
        this.selectorY += offsetY;
    }

    private void rebuildTexture() {
        if (this.getStage() == null) {
            return;
        }
        int pixmapSize = this.squareSize;
        Pixmap pixmap = new Pixmap(pixmapSize, pixmapSize, Format.RGBA8888);
        if (this.mode == 1 || this.mode == 2) {
            float bri = this.brightness;
            float sat = this.saturation;
            float radius = pixmapSize / 2.0f;
            float edgeWidth = 1.2f;
            for (int j = 0; j < pixmapSize; ++j) {
                float dy = j - pixmapSize / 2.0f;
                for (int k = 0; k < pixmapSize; ++k) {
                    float dx = k - pixmapSize / 2.0f;
                    double angle = Math.atan2(dy, dx) - 4.71238898038469;
                    if (angle < 0.0) {
                        angle += Math.PI * 2;
                    }
                    double distance = Math.sqrt(dx * dx + dy * dy);
                    if (distance <= radius) {
                        float pixelHue = (float)(angle / (Math.PI * 2));
                        if (this.mode == 1) {
                            sat = (float)(distance / radius);
                        } else {
                            bri = (float)(distance / radius);
                        }
                        int rgba = ColorChooser.hsvToRgba(pixelHue, sat, bri);
                        if (distance > (radius - edgeWidth)) {
                            int alpha = (int)(255.0 - 255.0 * (distance - radius + edgeWidth) / edgeWidth);
                            if (alpha < 0) {
                                alpha = 0;
                            }
                            if (alpha > 255) {
                                alpha = 255;
                            }
                            rgba = rgba & 0xFFFFFF00 | alpha;
                        }
                        pixmap.drawPixel(k, j, rgba);
                    } else {
                        pixmap.drawPixel(k, j, 0);
                    }
                }
            }
        } else if (this.mode == 0) {
            float fixedHue = this.hue;
            for (int j = 0; j < pixmapSize; ++j) {
                float rowBrightness = (float)j / (float)pixmapSize;
                for (int k = 0; k < pixmapSize; ++k) {
                    float columnSaturation = (float)k / (float)pixmapSize;
                    int hsvRgba = ColorChooser.hsvToRgba(fixedHue, columnSaturation, rowBrightness);
                    pixmap.drawPixel(k, pixmapSize - j, hsvRgba);
                }
            }
        } else {
            int r = this.red;
            int g = this.green;
            int b = this.blue;
            for (int j = 0; j < pixmapSize; ++j) {
                float rowValue = (float)j / (float)pixmapSize;
                for (int k = 0; k < pixmapSize; ++k) {
                    float columnValue = (float)k / (float)pixmapSize;
                    if (this.mode == 3) {
                        g = (int)((columnValue * 255.0f) + 0.49);
                        b = (int)((rowValue * 255.0f) + 0.49);
                    } else {
                        r = (int)((columnValue * 255.0f) + 0.49);
                        if (this.mode == 4) {
                            b = (int)((rowValue * 255.0f) + 0.49);
                        } else {
                            g = (int)((rowValue * 255.0f) + 0.49);
                        }
                    }
                    int channelRgba = (r << 24) + (g << 16) + (b << 8) + 255;
                    pixmap.drawPixel(k, j, channelRgba);
                }
            }
        }
        if (this.texture != null) {
            this.texture.dispose();
        }
        this.texture = new Texture(pixmap);
        pixmap.dispose();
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
