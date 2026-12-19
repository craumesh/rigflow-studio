package com.ownProject.rigflow.editor.lib.gif;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.MathUtils;
import com.ownProject.rigflow.editor.export.ImageExportOperation;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;

public final class GifEncoder {
    public static final float[] DITHER_MATRIX = new float[]{0.40625f, 0.59375f, 0.34375f, 0.640625f, 0.390625f, 0.578125f, 0.328125f, 0.0f, 0.7619048f, 0.1904762f, 0.95238096f, 0.04761905f, 0.8095238f, 0.23809524f, 1.0f, 0.50793654f, 0.25396827f, 0.6984127f, 0.44444445f, 0.5555556f, 0.3015873f, 0.74603176f, 0.4920635f, 0.12698413f, 0.8888889f, 0.06349207f, 0.82539684f, 0.17460318f, 0.93650794f, 0.11111111f, 0.8730159f, 0.63492066f, 0.3809524f, 0.5714286f, 0.31746033f, 0.6825397f, 0.42857143f, 0.61904764f, 0.36507937f, 0.031746034f, 0.7936508f, 0.22222222f, 0.984127f, 0.015873017f, 0.7777778f, 0.20634921f, 0.96825397f, 0.53968257f, 0.2857143f, 0.73015875f, 0.47619048f, 0.52380955f, 0.26984128f, 0.71428573f, 0.46031746f, 0.15873016f, 0.9206349f, 0.0952381f, 0.85714287f, 0.14285715f, 0.9047619f, 0.07936508f, 0.84126985f, 0.6666667f};
    public ImageExportOperation imageExportOperation;
    public int width;
    public int height;
    public int speed;
    public int repeat;
    public float colorDither;
    public boolean isTransparent;
    public Color backgroundColor;
    private int frameCount;
    public int frameDelay;
    public final int[] alphaThresholds = new int[DITHER_MATRIX.length];
    public final GifWriter gifWriter = new GifWriter();
    public byte[] indexedPixels;
    private int transparentIndex;
    public byte[] importanceMap;
    public GifFrame previousFrame;
    public GifFrame currentFrame;
    public GifFrame nextFrame;
    /** Builds each frame's palette (null once the encoder is closed). */
    public ColorQuantizer quantizer = new ColorQuantizer();

    public void applyAlpha(ByteBuffer pixels) throws IOException {
        int[] thresholds = this.alphaThresholds;
        Color color = this.backgroundColor;
        int red = 0;
        int green = 0;
        int blue = 0;
        if (color != null) {
            red = (int)(color.r * 255.0f);
            green = (int)(color.g * 255.0f);
            blue = (int)(color.b * 255.0f);
        }
        boolean transparentMode = this.isTransparent;
        int alphaIndex = 3;
        int rows = this.height;
        int columns = this.width;
        for (int j = 0; j < rows; ++j) {
            int column = 0;
            while (column < columns) {
                int alpha = pixels.get(alphaIndex) & 0xFF;
                if (alpha != 255) {
                    if (alpha == 0 || alpha < thresholds[((j & 7) << 3) + (column & 7)]) {
                        if (transparentMode) {
                            pixels.put(alphaIndex, (byte)0);
                        } else {
                            pixels.put(alphaIndex - 3, (byte)red);
                            pixels.put(alphaIndex - 2, (byte)green);
                            pixels.put(alphaIndex - 1, (byte)blue);
                            pixels.put(alphaIndex, (byte)-1);
                        }
                    } else {
                        if (color != null) {
                            float alphaFactor = alpha / 255.0f;
                            float inverseAlpha = 1.0f - alphaFactor;
                            pixels.put(alphaIndex - 3, (byte)((pixels.get(alphaIndex - 3) & 0xFF) * alphaFactor + red * inverseAlpha));
                            pixels.put(alphaIndex - 2, (byte)((pixels.get(alphaIndex - 2) & 0xFF) * alphaFactor + green * inverseAlpha));
                            pixels.put(alphaIndex - 1, (byte)((pixels.get(alphaIndex - 1) & 0xFF) * alphaFactor + blue * inverseAlpha));
                        }
                        pixels.put(alphaIndex, (byte)-1);
                    }
                }
                ++column;
                alphaIndex += 4;
            }
        }
    }

    public boolean writeCurrentFrame() throws IOException {
        this.imageExportOperation.setFrameProgress(0.05f);
        GifFrame current = this.currentFrame;
        GifFrame next = this.nextFrame;
        boolean isDuplicate;
        if (!current.hasPixels() || !next.hasPixels()) {
            isDuplicate = false;
        } else {
            ByteBuffer framePixels = current.pixels;
            ByteBuffer nextFramePixels = next.pixels;
            int capacity = framePixels.capacity();
            isDuplicate = true;
            for (int i = 0; i < capacity; ++i) {
                if (nextFramePixels.get(i) != framePixels.get(i)) {
                    isDuplicate = false;
                    break;
                }
            }
        }
        if (isDuplicate) {
            this.nextFrame.delay += this.currentFrame.delay;
            ++this.frameCount;
            return true;
        }
        if (this.imageExportOperation.isCancelled()) {
            return false;
        }
        if (this.speed <= 9) {
            ByteBuffer currentPixels = this.currentFrame.pixels;
            byte[] importance = this.importanceMap;
            if (!this.nextFrame.hasPixels()) {
                Arrays.fill(importance, (byte)-1);
            } else {
                ByteBuffer comparePixels = this.nextFrame.pixels;
                int pixel = 0;
                int capacity = currentPixels.capacity();
                for (int byteIndex = 0; byteIndex < capacity; byteIndex += 4) {
                    int nextRed = comparePixels.get(byteIndex) & 255;
                    int nextGreen = comparePixels.get(byteIndex + 1) & 255;
                    int nextBlue = comparePixels.get(byteIndex + 2) & 255;
                    int nextAlpha = comparePixels.get(byteIndex + 3) & 255;
                    int currentRed = currentPixels.get(byteIndex) & 255;
                    int currentGreen = currentPixels.get(byteIndex + 1) & 255;
                    int currentBlue = currentPixels.get(byteIndex + 2) & 255;
                    int currentAlpha = currentPixels.get(byteIndex + 3) & 255;
                    importance[pixel] = (byte)(255 - this.colorDistance(nextRed, nextGreen, nextBlue, nextAlpha, currentRed, currentGreen, currentBlue, currentAlpha) / 2295);
                    ++pixel;
                }
            }
            if (this.currentFrame.coversPrevious && this.previousFrame.hasPixels() && this.speed <= 8) {
                ByteBuffer comparePixels = this.previousFrame.pixels;
                int pixel = 0;
                int capacity = currentPixels.capacity();
                for (int byteIndex = 0; byteIndex < capacity; byteIndex += 4) {
                    int previousRed = comparePixels.get(byteIndex) & 255;
                    int previousGreen = comparePixels.get(byteIndex + 1) & 255;
                    int distance = this.colorDistance(previousRed, previousGreen, comparePixels.get(byteIndex + 2) & 255, comparePixels.get(byteIndex + 3) & 255, currentPixels.get(byteIndex) & 255, currentPixels.get(byteIndex + 1) & 255, currentPixels.get(byteIndex + 2) & 255, currentPixels.get(byteIndex + 3) & 255);
                    if (distance < 80) {
                        importance[pixel] = 0;
                    } else {
                        int weight = distance / 32;
                        importance[pixel] = (byte)(Math.min(256, weight * weight) * (importance[pixel] & 255) / 256);
                    }
                    ++pixel;
                }
            }
        }
        if (this.imageExportOperation.isCancelled()) {
            return false;
        }
        this.imageExportOperation.setFrameProgress(0.1f);
        GifFrame frameToUpdate = this.nextFrame;
        boolean nextCoversCurrent;
        if (this.speed > 8) {
            nextCoversCurrent = false;
        } else if (!this.nextFrame.hasPixels()) {
            nextCoversCurrent = true;
        } else {
            ByteBuffer currentAlphaPixels = this.currentFrame.pixels;
            ByteBuffer nextAlphaPixels = this.nextFrame.pixels;
            int capacity = currentAlphaPixels.capacity();
            nextCoversCurrent = true;
            for (int alphaOffset = 3; alphaOffset < capacity; alphaOffset += 4) {
                if (nextAlphaPixels.get(alphaOffset) != -1 && currentAlphaPixels.get(alphaOffset) != 0) {
                    nextCoversCurrent = false;
                    break;
                }
            }
        }
        frameToUpdate.coversPrevious = nextCoversCurrent;
        int disposal = this.nextFrame.coversPrevious ? GifDisposalMode.DO_NOT_DISPOSE : GifDisposalMode.RESTORE_TO_BACKGROUND;
        if (this.imageExportOperation.isCancelled()) {
            return false;
        }
        byte[] palette = this.quantize(this.imageExportOperation);
        byte[] indexed = this.indexedPixels;
        int frameTransparentIndex = this.isTransparent || this.currentFrame.coversPrevious ? this.transparentIndex : -1;
        if (this.imageExportOperation.isCancelled()) {
            return false;
        }
        int frameWidth = this.width;
        int frameHeight = this.height;
        int top = 0;
        int bottom = frameHeight;
        int left = 0;
        int right = frameWidth;
        if (this.speed <= 8 && frameTransparentIndex != -1) {
            // crop the transparent rows and columns around the frame
            int row = 0;
            int index = 0;
            topRowScan: while (row < frameHeight) {
                int rowEnd = index + frameWidth;
                while (index < rowEnd) {
                    if ((indexed[index] & 0xFF) != frameTransparentIndex) break topRowScan;
                    ++index;
                }
                ++row;
                ++top;
            }
            row = frameHeight;
            index = indexed.length - 1;
            bottomRowScan: while (--row >= top) {
                int rowEnd = index - frameWidth;
                while (index > rowEnd) {
                    if ((indexed[index] & 0xFF) != frameTransparentIndex) break bottomRowScan;
                    --index;
                }
                --bottom;
            }
            int column = 0;
            leftColumnScan: while (column < frameWidth) {
                for (int y = top; y < bottom; ++y) {
                    if ((indexed[y * frameWidth + column] & 0xFF) != frameTransparentIndex) break leftColumnScan;
                }
                ++column;
                ++left;
            }
            column = frameWidth;
            rightColumnScan: while (--column >= left) {
                for (int y = top; y < bottom; ++y) {
                    if ((indexed[y * frameWidth + column] & 0xFF) != frameTransparentIndex) break rightColumnScan;
                }
                --right;
            }
            if (right == left) {
                if (left > 0) {
                    --left;
                } else {
                    ++right;
                }
            }
            if (bottom == top) {
                if (top > 0) {
                    --top;
                } else {
                    ++bottom;
                }
            }
            if (this.imageExportOperation.isCancelled()) {
                return false;
            }
        }
        this.gifWriter.writeFrame(indexed, left, top, right - left, bottom - top, palette, frameTransparentIndex, disposal, this.currentFrame.delay);
        if (this.currentFrame.quantizedOutput != null) {
            ByteBuffer output = this.currentFrame.quantizedOutput;
            byte[] indexedBytes = this.indexedPixels;
            int transparent = this.transparentIndex;
            int pixelCount = indexedBytes.length;
            for (int i = 0; i < pixelCount; ++i) {
                int colorIndex = indexedBytes[i] & 255;
                if (colorIndex == transparent) {
                    output.put((byte)0);
                    output.put((byte)0);
                    output.put((byte)0);
                    output.put((byte)0);
                    continue;
                }
                int paletteOffset = colorIndex * 3;
                output.put(palette[paletteOffset]);
                output.put(palette[paletteOffset + 1]);
                output.put(palette[paletteOffset + 2]);
                output.put((byte)-1);
            }
            output.position(0);
            this.currentFrame.quantizedOutput = null;
        }
        ++this.frameCount;
        return false;
    }

    private int colorDistance(int red1, int green1, int blue1, int alpha1, int red2, int green2, int blue2, int alpha2) {
        if (alpha1 == 0 || alpha2 == 0) {
            return 390150;
        }
        return ((red1 - red2) * (red1 - red2) << 1) + (green1 - green2) * (green1 - green2) * 3 + (blue1 - blue2) * (blue1 - blue2);
    }

    private byte[] quantize(final ImageExportOperation operation) throws IOException {
        byte[] importance = null;
        if (this.speed <= 9) {
            for (byte b : this.importanceMap) {
                if (b != 0) {
                    importance = this.importanceMap;
                    break;
                }
            }
        }
        // Drawn over the previous frame (not disposed): unchanged pixels can stay transparent.
        ByteBuffer background = this.currentFrame.coversPrevious && this.previousFrame.hasPixels() && this.speed <= 8 ? this.previousFrame.pixels : null;
        int[] palette = this.quantizer.quantize(this.currentFrame.pixels, this.width, this.height, importance, background, this.colorDither, this.indexedPixels,
            new ColorQuantizer.Cancellation() {
                @Override
                public boolean isCancelled() {
                    return operation.isCancelled();
                }

                @Override
                public void paletteDone() {
                    operation.setFrameProgress(0.54f);
                }
            });
        if (palette == null || operation.isCancelled()) {
            return null;
        }
        operation.setFrameProgress(0.9f);
        int colorCount = palette.length;
        byte[] paletteBytes = new byte[MathUtils.nextPowerOfTwo(Math.max(colorCount, 2)) * 3];
        this.transparentIndex = -1;
        for (int i = 0; i < colorCount; i++) {
            int color = palette[i];
            if ((color & 0xff) == 0) {
                this.transparentIndex = i;
            } else {
                paletteBytes[i * 3] = (byte)(color >>> 24);
                paletteBytes[i * 3 + 1] = (byte)(color >>> 16);
                paletteBytes[i * 3 + 2] = (byte)(color >>> 8);
            }
        }
        return paletteBytes;
    }

    public void setFps(float fps) {
        if (fps < 0.0f) {
            throw new IllegalArgumentException("fps cannot be < 0.");
        }
        this.frameDelay = Math.round(100.0f / fps);
        if (this.frameDelay > 65535) {
            this.frameDelay = 65535;
        }
    }
}

