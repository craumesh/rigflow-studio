package com.ownProject.rigflow.editor.export.encoder;

import com.ownProject.rigflow.editor.export.ExportOperation;
import java.io.IOException;
import java.nio.ByteBuffer;

/**
 * Writes the frames of an animated PNG so that a decoder shows each frame exactly as it was rendered.
 * <p>
 * A frame is disposed with NONE when the next frame can be drawn over it (the next frame is the same, or is opaque wherever
 * this one is not transparent); the next frame is then written as a delta: only the pixels that changed, blended OVER the
 * frame still shown. Otherwise the frame is disposed with BACKGROUND over a region that covers all of its content, so the
 * next frame starts from a transparent canvas.
 */
public final class ApngFrameWriter {
    private static final int MIN_RUN_LENGTH = 32;
    public final PngEncoder pngEncoder = new PngEncoder();
    /** The frame shown when the current frame is a delta: the previous frame, all four channels. */
    public ApngFrameData canvas;
    public ApngFrameData currentFrame;
    public ApngFrameData nextFrame;
    public ExportOperation exportOperation;
    public int width;
    public int height;
    private int lastDisposeOp;
    private final int[] bounds = new int[4];
    private final int[] contentBounds = new int[4];

    public void writeFrame() throws IOException {
        if (this.exportOperation.isCancelled()) {
            return;
        }
        boolean lastFrame = !this.nextFrame.hasData();
        ByteBuffer canvasPixels = this.canvas.pixels;
        ByteBuffer currentPixels = this.currentFrame.pixels;
        // Decided, and the content measured, before the delta below clears the unchanged pixels of the current frame.
        int disposeOp = lastFrame && this.lastDisposeOp != 0 ? this.lastDisposeOp : ApngDisposeOp.BACKGROUND;
        if (this.canSkipDispose() || this.isSameFrame(this.currentFrame, this.nextFrame)) {
            disposeOp = ApngDisposeOp.NONE;
            this.nextFrame.isDelta = true;
        }
        if (disposeOp == ApngDisposeOp.BACKGROUND) {
            this.alphaBounds(currentPixels, this.contentBounds);
        }
        if (this.currentFrame.isDelta) {
            // The previous frame is still shown and stays where this frame has the same pixel: such pixels are cleared,
            // which is drawn OVER as no change. Opaque or transparent ones are cleared in runs only (better compression);
            // translucent ones always, as drawing one OVER itself would change it.
            int runLength = 0;
            int capacity = canvasPixels.capacity();
            for (int i = 0; i < capacity; i += 4) {
                byte red = currentPixels.get(i);
                byte green = currentPixels.get(i + 1);
                byte blue = currentPixels.get(i + 2);
                byte alpha = currentPixels.get(i + 3);
                if (canvasPixels.get(i) == red && canvasPixels.get(i + 1) == green && canvasPixels.get(i + 2) == blue && canvasPixels.get(i + 3) == alpha) {
                    if (++runLength == MIN_RUN_LENGTH) {
                        for (int j = i - (MIN_RUN_LENGTH - 1 << 2); j < i; j += 4) {
                            ApngFrameWriter.clearPixel(currentPixels, j);
                        }
                        ApngFrameWriter.clearPixel(currentPixels, i);
                    } else if (runLength > MIN_RUN_LENGTH || alpha != 0 && alpha != -1) {
                        ApngFrameWriter.clearPixel(currentPixels, i);
                    }
                    continue;
                }
                runLength = 0;
                canvasPixels.put(i, red);
                canvasPixels.put(i + 1, green);
                canvasPixels.put(i + 2, blue);
                canvasPixels.put(i + 3, alpha);
            }
            if (this.exportOperation.isCancelled()) {
                return;
            }
        } else if (this.nextFrame.isDelta) {
            canvasPixels.position(0);
            currentPixels.position(0);
            canvasPixels.put(currentPixels);
        }
        int[] region = this.bounds;
        this.alphaBounds(currentPixels, region);
        if (disposeOp == ApngDisposeOp.BACKGROUND) {
            // BACKGROUND clears only the frame's region: it must cover all of the frame's content, also where a delta
            // frame did not change anything.
            int[] content = this.contentBounds;
            if (content[2] > content[0] && content[3] > content[1]) {
                if (region[2] > region[0] && region[3] > region[1]) {
                    region[0] = Math.min(region[0], content[0]);
                    region[1] = Math.min(region[1], content[1]);
                    region[2] = Math.max(region[2], content[2]);
                    region[3] = Math.max(region[3], content[3]);
                } else {
                    System.arraycopy(content, 0, region, 0, 4);
                }
            }
        }
        int left = region[0];
        int top = region[1];
        int right = region[2];
        int bottom = region[3];
        if (right <= left) {
            // Nothing to draw: a frame needs at least one pixel.
            left = 0;
            right = 1;
        }
        if (bottom <= top) {
            top = 0;
            bottom = 1;
        }
        if (this.exportOperation.isCancelled()) {
            return;
        }
        // A delta is drawn OVER the frame still shown. Otherwise the canvas is transparent where the frame is drawn.
        int blendOp = !this.currentFrame.isDelta && disposeOp == ApngDisposeOp.BACKGROUND ? ApngFrameBuffer.SOURCE : ApngFrameBuffer.OVER;
        this.pngEncoder.writeFrame(currentPixels, left, top, right - left, bottom - top, disposeOp, blendOp, this.currentFrame.delay, 1000);
        this.lastDisposeOp = disposeOp;
    }

    private static void clearPixel(ByteBuffer pixels, int index) {
        pixels.put(index, (byte)0);
        pixels.put(index + 1, (byte)0);
        pixels.put(index + 2, (byte)0);
        pixels.put(index + 3, (byte)0);
    }

    /** Sets left, top, right and bottom (exclusive) of the pixels whose alpha is not 0. Empty: right <= left. */
    private void alphaBounds(ByteBuffer pixels, int[] out) {
        int frameWidth = this.width;
        int frameHeight = this.height;
        int top = 0;
        rows: while (top < frameHeight) {
            for (int offset = (top * frameWidth << 2) + 3, end = offset + (frameWidth << 2); offset < end; offset += 4) {
                if (pixels.get(offset) != 0) break rows;
            }
            ++top;
        }
        if (top == frameHeight) {
            out[0] = 0;
            out[1] = 0;
            out[2] = 0;
            out[3] = 0;
            return;
        }
        int bottom = frameHeight;
        rows: while (bottom - 1 > top) {
            for (int offset = ((bottom - 1) * frameWidth << 2) + 3, end = offset + (frameWidth << 2); offset < end; offset += 4) {
                if (pixels.get(offset) != 0) break rows;
            }
            --bottom;
        }
        int left = 0;
        columns: while (left < frameWidth) {
            for (int row = top; row < bottom; ++row) {
                if (pixels.get((row * frameWidth + left << 2) + 3) != 0) break columns;
            }
            ++left;
        }
        int right = frameWidth;
        columns: while (right - 1 > left) {
            for (int row = top; row < bottom; ++row) {
                if (pixels.get((row * frameWidth + right - 1 << 2) + 3) != 0) break columns;
            }
            --right;
        }
        out[0] = left;
        out[1] = top;
        out[2] = right;
        out[3] = bottom;
    }

    private boolean canSkipDispose() {
        if (!this.nextFrame.hasData()) {
            return true;
        }
        ByteBuffer currentPixels = this.currentFrame.pixels;
        ByteBuffer nextPixels = this.nextFrame.pixels;
        int size = currentPixels.capacity();
        for (int j = 3; j < size; j += 4) {
            if (nextPixels.get(j) == -1 || currentPixels.get(j) == 0) continue;
            return false;
        }
        return true;
    }

    private boolean isSameFrame(ApngFrameData first, ApngFrameData second) {
        if (!first.hasData() || !second.hasData()) {
            return false;
        }
        ByteBuffer firstPixels = first.pixels;
        ByteBuffer secondPixels = second.pixels;
        int size = firstPixels.capacity();
        for (int j = 0; j < size; ++j) {
            if (secondPixels.get(j) == firstPixels.get(j)) continue;
            return false;
        }
        return true;
    }
}
