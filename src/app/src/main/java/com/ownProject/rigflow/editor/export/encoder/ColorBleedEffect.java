package com.ownProject.rigflow.editor.export.encoder;

import java.awt.image.BufferedImage;

public final class ColorBleedEffect {
    private static final int[] OFFSETS = new int[]{-1, -1, 0, -1, 1, -1, -1, 0, 1, 0, -1, 1, 0, 1, 1, 1};

    public BufferedImage processImage(BufferedImage image, int maxIterations) {
        int width = image.getWidth();
        int height = image.getHeight();
        BufferedImage processedImage = image.getType() == BufferedImage.TYPE_INT_ARGB ? image : new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        int[] rgb = image.getRGB(0, 0, width, height, null, 0, width);
        ColorBleedMask mask = new ColorBleedMask(rgb);
        int lastPending = -1;
        for (int j = 0; mask.pendingSize > 0 && mask.pendingSize != lastPending && j < maxIterations; ++j) {
            lastPending = mask.pendingSize;
            this.bleedPass(rgb, mask, width, height);
        }
        processedImage.setRGB(0, 0, width, height, rgb, 0, width);
        return processedImage;
    }

    private void bleedPass(int[] rgb, ColorBleedMask mask, int width, int height) {
        ColorBleedMaskIterator iterator = new ColorBleedMaskIterator(mask);
        while (iterator.index < iterator.mask.pendingSize) {
            int pendingIndex = iterator.mask.pending[iterator.index++];
            int x = pendingIndex % width;
            int y = pendingIndex / width;
            int red = 0;
            int green = 0;
            int blue = 0;
            int count = 0;
            int offsetCount = OFFSETS.length;
            for (int j = 0; j < offsetCount; j += 2) {
                int neighborX = x + OFFSETS[j];
                int neighborY = y + OFFSETS[j + 1];
                if (neighborX < 0 || neighborX >= width || neighborY < 0 || neighborY >= height) {
                    continue;
                }
                int neighborIndex = neighborY * width + neighborX;
                if (mask.blank[neighborIndex]) continue;
                int argb = rgb[neighborIndex];
                red += argb >> 16 & 0xFF;
                green += argb >> 8 & 0xFF;
                blue += argb & 0xFF;
                ++count;
            }
            if (count == 0) continue;
            int newBlue = blue / count;
            int newGreen = green / count;
            int newRed = red / count;
            int alpha = 0;
            if (alpha < 0 || alpha > 255 || newRed < 0 || newRed > 255 || newGreen < 0 || newGreen > 255 || newBlue < 0 || newBlue > 255) {
                throw new IllegalArgumentException("Invalid RGBA: " + newRed + ", " + newGreen + "," + newBlue + "," + alpha);
            }
            rgb[pendingIndex] = (alpha & 0xFF) << 24 | (newRed & 0xFF) << 16 | (newGreen & 0xFF) << 8 | newBlue & 0xFF;
            --iterator.index;
            int removeIndex = iterator.index;
            ColorBleedMask pendingMask = iterator.mask;
            if (removeIndex >= pendingMask.pendingSize) {
                throw new IndexOutOfBoundsException(String.valueOf(removeIndex));
            }
            int removed = pendingMask.pending[removeIndex];
            --pendingMask.pendingSize;
            pendingMask.pending[removeIndex] = pendingMask.pending[pendingMask.pendingSize];
            iterator.mask.changing[iterator.mask.changingSize] = removed;
            ++iterator.mask.changingSize;
        }
        iterator.reset();
    }

    static final class ColorBleedMaskIterator {
        int index;
        final ColorBleedMask mask;

        ColorBleedMaskIterator(ColorBleedMask state) {
            this.mask = state;
        }

         void reset() {
            this.index = 0;
            int count = this.mask.changingSize;
            for (int j = 0; j < count; ++j) {
                this.mask.blank[this.mask.changing[j]] = false;
            }
            this.mask.changingSize = 0;
        }
    }
}
