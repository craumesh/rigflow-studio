package com.ownProject.rigflow.editor.packer;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.tool.RectAlias;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.awt.image.WritableRaster;
import java.io.File;
import java.io.IOException;
import java.math.BigInteger;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

public class ImageProcessor {
    private static final BufferedImage emptyImage = new BufferedImage(1, 1, BufferedImage.TYPE_4BYTE_ABGR);
    private static Pattern indexPattern = Pattern.compile("(.+)_(\\d+)$");
    private final RigflowPackerSettings settings;
    final HashMap<String, Rect> rectsByHash = new HashMap<>();
    final Array<Rect> rects = new Array<>();
    public float scale = 1.0f;
    ResamplingFilter resamplingFilter = ResamplingFilter.bicubic;

    public ImageProcessor(RigflowPackerSettings rigflowPackerSettings) {
        this.settings = rigflowPackerSettings;
    }

    public final Rect addImage(File file, String rootPath) {
        BufferedImage image;
        try {
            image = ImageIO.read(file);
        }
        catch (IOException e) {
            throw new RuntimeException("Error reading image: " + file, e);
        }
        if (image == null) {
            throw new RuntimeException("Unable to read image: " + file);
        }
        String name;
        try {
            name = file.getCanonicalPath();
        }
        catch (IOException e) {
            name = file.getAbsolutePath();
        }
        name = name.replace('\\', '/');
        if (rootPath != null) {
            if (!name.startsWith(rootPath)) {
                throw new RuntimeException("Path '" + name + "' does not start with root: " + rootPath);
            }
            name = name.substring(rootPath.length());
        }
        int dotIndex = name.lastIndexOf('.');
        if (dotIndex != -1) {
            name = name.substring(0, dotIndex);
        }
        Rect rect = this.addImage(image, name);
        if (rect != null && this.settings.limitMemory) {
            rect.file = file;
            rect.image = null;
        }
        return rect;
    }

    public final Rect addImage(BufferedImage image, String name) {
        Rect rect = this.processImage(image, name);
        if (rect == null) {
            if (!this.settings.silent && this.settings.debug) {
                EditorGlobals.logInfo("Ignoring blank input image: " + name);
            }
            return null;
        }
        if (this.settings.alias) {
            String hash = ImageProcessor.hash(rect.getImage(this));
            Rect existing = this.rectsByHash.get(hash);
            if (existing != null) {
                if (!this.settings.silent && this.settings.debug) {
                    String rectName = rect.name + (rect.index != -1 ? "_" + rect.index : "");
                    String existingName = existing.name + (existing.index != -1 ? "_" + existing.index : "");
                    EditorGlobals.logInfo(rectName + " (alias of " + existingName + ")");
                }
                existing.aliases.add(new RectAlias(rect));
                return null;
            }
            this.rectsByHash.put(hash, rect);
        }
        this.rects.add(rect);
        return rect;
    }

    public final float getScale() {
        return this.scale;
    }

    protected final Rect processImage(BufferedImage image, String name) {
        if (this.scale <= 0.0f) {
            throw new IllegalArgumentException("scale cannot be <= 0: " + this.scale);
        }
        int width = image.getWidth();
        int height = image.getHeight();
        if (image.getType() != BufferedImage.TYPE_4BYTE_ABGR) {
            BufferedImage converted = new BufferedImage(width, height, BufferedImage.TYPE_4BYTE_ABGR);
            converted.getGraphics().drawImage(image, 0, 0, null);
            image = converted;
        }
        boolean isNinePatch = name.endsWith(".9");
        int[] splits = null;
        int[] pads = null;
        if (isNinePatch) {
            name = name.substring(0, name.length() - 2);
            splits = this.getSplits(image, name);
            pads = this.getPads(image, name, splits);
            BufferedImage cropped = new BufferedImage(width -= 2, height -= 2, BufferedImage.TYPE_4BYTE_ABGR);
            cropped.getGraphics().drawImage(image, 0, 0, width, height, 1, 1, width + 1, height + 1, null);
            image = cropped;
        }
        if (this.scale != 1.0f) {
            width = Math.max(1, Math.round(width * this.scale));
            height = Math.max(1, Math.round(height * this.scale));
            BufferedImage scaled = new BufferedImage(width, height, BufferedImage.TYPE_4BYTE_ABGR);
            if (this.scale < 1.0f && this.resamplingFilter != ResamplingFilter.nearest) {
                scaled.getGraphics().drawImage(image.getScaledInstance(width, height, Image.SCALE_AREA_AVERAGING), 0, 0, null);
            } else {
                Graphics2D graphics = (Graphics2D)scaled.getGraphics();
                graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, this.resamplingFilter.value);
                graphics.drawImage(image, 0, 0, width, height, null);
            }
            image = scaled;
        }
        int index = -1;
        if (this.settings.useIndexes) {
            Matcher matcher = indexPattern.matcher(name);
            if (matcher.matches()) {
                name = matcher.group(1);
                index = Integer.parseInt(matcher.group(2));
            }
        }
        Rect rect;
        if (isNinePatch) {
            rect = new Rect(image, 0, 0, width, height, true);
            rect.splits = splits;
            rect.pads = pads;
            rect.canRotate = false;
        } else {
            rect = this.stripWhitespace(name, image);
            if (rect == null) {
                return null;
            }
        }
        rect.name = name;
        rect.index = index;
        return rect;
    }

    protected Rect stripWhitespace(String name, BufferedImage source) {
        Raster raster = source.getAlphaRaster();
        if (raster == null || !this.settings.stripWhitespaceX && !this.settings.stripWhitespaceY) {
            return new Rect(source, 0, 0, source.getWidth(), source.getHeight(), false);
        }
        byte[] alphaPixel = new byte[1];
        int top = 0;
        int bottom = source.getHeight();
        if (this.settings.stripWhitespaceY) {
            scanTopRows: for (int y = 0; y < source.getHeight(); ++y) {
                for (int x = 0; x < source.getWidth(); ++x) {
                    raster.getDataElements(x, y, alphaPixel);
                    int alpha = alphaPixel[0];
                    if (alpha < 0) {
                        alpha += 256;
                    }
                    if (alpha > this.settings.alphaThreshold) break scanTopRows;
                }
                ++top;
            }
            int y = source.getHeight();
            scanBottomRows: while (--y >= top) {
                for (int x = 0; x < source.getWidth(); ++x) {
                    raster.getDataElements(x, y, alphaPixel);
                    int alpha = alphaPixel[0];
                    if (alpha < 0) {
                        alpha += 256;
                    }
                    if (alpha > this.settings.alphaThreshold) break scanBottomRows;
                }
                --bottom;
            }
            if (this.settings.duplicatePadding) {
                if (top > 0) {
                    --top;
                }
                if (bottom < source.getHeight()) {
                    ++bottom;
                }
            }
        }
        int left = 0;
        int right = source.getWidth();
        if (this.settings.stripWhitespaceX) {
            scanLeftColumns: for (int x = 0; x < source.getWidth(); ++x) {
                for (int y = top; y < bottom; ++y) {
                    raster.getDataElements(x, y, alphaPixel);
                    int alpha = alphaPixel[0];
                    if (alpha < 0) {
                        alpha += 256;
                    }
                    if (alpha > this.settings.alphaThreshold) break scanLeftColumns;
                }
                ++left;
            }
            int x = source.getWidth();
            scanRightColumns: while (--x >= left) {
                for (int y = top; y < bottom; ++y) {
                    raster.getDataElements(x, y, alphaPixel);
                    int alpha = alphaPixel[0];
                    if (alpha < 0) {
                        alpha += 256;
                    }
                    if (alpha > this.settings.alphaThreshold) break scanRightColumns;
                }
                --right;
            }
            if (this.settings.duplicatePadding) {
                if (left > 0) {
                    --left;
                }
                if (right < source.getWidth()) {
                    ++right;
                }
            }
        }
        int newWidth = right - left;
        int newHeight = bottom - top;
        if (newWidth <= 0 || newHeight <= 0) {
            if (this.settings.ignoreBlankImages) {
                return null;
            }
            return new Rect(emptyImage, 0, 0, 1, 1, false);
        }
        return new Rect(source, left, top, newWidth, newHeight, false);
    }

    private static String splitError(int x, int y, int[] rgba, String name) {
        throw new RuntimeException("Invalid " + name + " ninepatch split pixel at " + x + ", " + y + ", rgba: " + rgba[0] + ", " + rgba[1] + ", " + rgba[2] + ", " + rgba[3]);
    }

    private int[] getSplits(BufferedImage image, String name) {
        WritableRaster raster = image.getRaster();
        int startX = ImageProcessor.getSplitPoint(raster, name, 1, 0, true, true);
        int endX = ImageProcessor.getSplitPoint(raster, name, startX, 0, false, true);
        int startY = ImageProcessor.getSplitPoint(raster, name, 0, 1, true, false);
        int endY = ImageProcessor.getSplitPoint(raster, name, 0, startY, false, false);
        ImageProcessor.getSplitPoint(raster, name, endX + 1, 0, true, true);
        ImageProcessor.getSplitPoint(raster, name, 0, endY + 1, true, false);
        if (startX == 0 && endX == 0 && startY == 0 && endY == 0) {
            return null;
        }
        if (startX != 0) {
            --startX;
            endX = raster.getWidth() - 2 - (endX - 1);
        } else {
            endX = raster.getWidth() - 2;
        }
        if (startY != 0) {
            --startY;
            endY = raster.getHeight() - 2 - (endY - 1);
        } else {
            endY = raster.getHeight() - 2;
        }
        if (this.scale != 1.0f) {
            startX = Math.round(startX * this.scale);
            endX = Math.round(endX * this.scale);
            startY = Math.round(startY * this.scale);
            endY = Math.round(endY * this.scale);
        }
        return new int[]{startX, endX, startY, endY};
    }

    private int[] getPads(BufferedImage image, String name, int[] splits) {
        WritableRaster raster = image.getRaster();
        int bottom = raster.getHeight() - 1;
        int right = raster.getWidth() - 1;
        int startX = ImageProcessor.getSplitPoint(raster, name, 1, bottom, true, true);
        int startY = ImageProcessor.getSplitPoint(raster, name, right, 1, true, false);
        int endX = 0;
        int endY = 0;
        if (startX != 0) {
            endX = ImageProcessor.getSplitPoint(raster, name, startX + 1, bottom, false, true);
        }
        if (startY != 0) {
            endY = ImageProcessor.getSplitPoint(raster, name, right, startY + 1, false, false);
        }
        ImageProcessor.getSplitPoint(raster, name, endX + 1, bottom, true, true);
        ImageProcessor.getSplitPoint(raster, name, right, endY + 1, true, false);
        if (startX == 0 && endX == 0 && startY == 0 && endY == 0) {
            return null;
        }
        if (startX == 0 && endX == 0) {
            startX = -1;
            endX = -1;
        } else if (startX > 0) {
            --startX;
            endX = raster.getWidth() - 2 - (endX - 1);
        } else {
            endX = raster.getWidth() - 2;
        }
        if (startY == 0 && endY == 0) {
            startY = -1;
            endY = -1;
        } else if (startY > 0) {
            --startY;
            endY = raster.getHeight() - 2 - (endY - 1);
        } else {
            endY = raster.getHeight() - 2;
        }
        if (this.scale != 1.0f) {
            startX = Math.round(startX * this.scale);
            endX = Math.round(endX * this.scale);
            startY = Math.round(startY * this.scale);
            endY = Math.round(endY * this.scale);
        }
        int[] pads = new int[]{startX, endX, startY, endY};
        if (splits != null && Arrays.equals(pads, splits)) {
            return null;
        }
        return pads;
    }

    private static int getSplitPoint(WritableRaster raster, String name, int startX, int startY, boolean startPoint, boolean xAxis) {
        int[] rgba = new int[4];
        int next = xAxis ? startX : startY;
        int end = xAxis ? raster.getWidth() : raster.getHeight();
        int breakAlpha = startPoint ? 255 : 0;
        int x = startX;
        int y = startY;
        while (next != end) {
            if (xAxis) {
                x = next;
            } else {
                y = next;
            }
            raster.getPixel(x, y, rgba);
            if (rgba[3] == breakAlpha) {
                return next;
            }
            if (!(startPoint || rgba[0] == 0 && rgba[1] == 0 && rgba[2] == 0 && rgba[3] == 255)) {
                ImageProcessor.splitError(x, y, rgba, name);
            }
            ++next;
        }
        return 0;
    }

    private static String hash(BufferedImage image) {
        BufferedImage current = image;
        try {
            MessageDigest messageDigest = MessageDigest.getInstance("SHA1");
            int width = current.getWidth();
            int height = current.getHeight();
            if (current.getType() != BufferedImage.TYPE_INT_ARGB) {
                BufferedImage converted = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                converted.getGraphics().drawImage(current, 0, 0, null);
                current = converted;
            }
            WritableRaster raster = current.getRaster();
            int[] row = new int[width];
            for (int y = 0; y < height; ++y) {
                raster.getDataElements(0, y, width, 1, row);
                for (int x = 0; x < width; ++x) {
                    ImageProcessor.hashInt(messageDigest, row[x]);
                }
            }
            ImageProcessor.hashInt(messageDigest, width);
            ImageProcessor.hashInt(messageDigest, height);
            return new BigInteger(1, messageDigest.digest()).toString(16);
        }
        catch (NoSuchAlgorithmException ex) {
            throw new RuntimeException(ex);
        }
    }

    private static void hashInt(MessageDigest messageDigest, int value) {
        messageDigest.update((byte)(value >> 24));
        messageDigest.update((byte)(value >> 16));
        messageDigest.update((byte)(value >> 8));
        messageDigest.update((byte)value);
    }
}

