package com.ownProject.rigflow.editor.packer;

import com.badlogic.gdx.graphics.g2d.TextureAtlas.TextureAtlasData;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.TextureAtlasData.Page;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.TextureAtlasData.Region;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.AffineTransformOp;
import java.awt.image.BufferedImage;
import java.awt.image.WritableRaster;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;

public final class TextureAtlasUnpacker {
    private boolean quiet = true;
    public boolean unpremultiplyAlpha;

    public void splitAtlas(TextureAtlasData atlas, String outputDir) {
        File file = new File(outputDir);
        if (!file.exists()) {
            file.mkdirs();
            if (!this.quiet) {
                EditorGlobals.logInfo("Creating directory: " + EditorGlobals.canonicalPath(file));
            }
        }
        for (Page page : atlas.getPages()) {
            File pageFile = page.textureFile.file();
            if (!pageFile.exists()) {
                throw new RuntimeException("Unable to find atlas image: " + pageFile.getAbsolutePath());
            }
            BufferedImage pageImage = null;
            try {
                pageImage = ImageIO.read(pageFile);
            }
            catch (IOException e) {
                throw new RuntimeException(e);
            }
            if (this.unpremultiplyAlpha) {
                if (pageImage.getType() == BufferedImage.TYPE_4BYTE_ABGR && pageImage.getRaster().getTransferType() == 0) {
                    TextureAtlasUnpacker.unpremultiplyAlphaByteAbgr(pageImage);
                } else if (pageImage.getType() == BufferedImage.TYPE_INT_ARGB && pageImage.getRaster().getTransferType() == 3) {
                    TextureAtlasUnpacker.unpremultiplyAlphaIntArgb(pageImage);
                }
            }
            for (Region region : atlas.getRegions()) {
                if (!this.quiet) {
                    EditorGlobals.logInfo(String.format("Processing image for %s: x[%s] y[%s] w[%s] h[%s], rotate[%d]", region.name, region.left, region.top, region.width, region.height, region.degrees));
                }
                if (region.page != page) continue;
                String extension;
                BufferedImage splitImage;
                if (region.findValue("split") == null) {
                    splitImage = this.extractImage(pageImage, region, 0);
                    if (region.width != region.originalWidth || region.height != region.originalHeight) {
                        BufferedImage outputImage = new BufferedImage(region.originalWidth, region.originalHeight, pageImage.getType());
                        Graphics2D graphics = outputImage.createGraphics();
                        graphics.drawImage(splitImage, (int)region.offsetX, (int)((region.originalHeight - region.height) - region.offsetY), null);
                        graphics.dispose();
                        splitImage = outputImage;
                    }
                    extension = "png";
                } else {
                    splitImage = this.extractNinePatch(pageImage, region);
                    extension = String.format("9.%s", "png");
                }
                File regionFile = new File(file, String.format("%s.%s", region.index == -1 ? region.name : region.name + "_" + region.index, extension));
                File parentFile = regionFile.getParentFile();
                if (!parentFile.exists()) {
                    if (!this.quiet) {
                        EditorGlobals.logInfo("Creating directory: " + EditorGlobals.canonicalPath(parentFile));
                    }
                    parentFile.mkdirs();
                }
                try {
                    ImageIO.write(splitImage, "png", regionFile);
                }
                catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
        }
    }

    private BufferedImage extractImage(BufferedImage pageImage, Region region, int padding) {
        BufferedImage tempImage;
        BufferedImage splitImage;
        if (region.degrees != 0) {
            tempImage = null;
            splitImage = new BufferedImage(region.width, region.height, pageImage.getType());
            AffineTransform transform = new AffineTransform();
            if (region.degrees == 90) {
                tempImage = pageImage.getSubimage(region.left, region.top, region.height, region.width);
                transform.translate(region.width, 0.0);
                transform.quadrantRotate(1);
            } else if (region.degrees == 180) {
                tempImage = pageImage.getSubimage(region.left, region.top, region.width, region.height);
                transform.translate(region.width, region.height);
                transform.quadrantRotate(2);
            } else if (region.degrees == 270) {
                tempImage = pageImage.getSubimage(region.left, region.top, region.height, region.width);
                transform.translate(0.0, region.height);
                transform.quadrantRotate(-1);
            }
            AffineTransformOp affineTransformOp = new AffineTransformOp(transform, AffineTransformOp.TYPE_BILINEAR);
            affineTransformOp.filter(tempImage, splitImage);
        } else {
            splitImage = pageImage.getSubimage(region.left, region.top, region.width, region.height);
        }
        if (padding > 0) {
            tempImage = new BufferedImage(splitImage.getWidth() + (padding << 1), splitImage.getHeight() + (padding << 1), pageImage.getType());
            Graphics2D graphics2D = tempImage.createGraphics();
            graphics2D.drawImage(splitImage, padding, padding, null);
            graphics2D.dispose();
            return tempImage;
        }
        return splitImage;
    }

    private BufferedImage extractNinePatch(BufferedImage pageImage, Region region) {
        BufferedImage ninePatchImage = this.extractImage(pageImage, region, 1);
        Graphics g = ninePatchImage.createGraphics();
        g.setColor(Color.BLACK);
        int startX = region.findValue("split")[0] + 1;
        int endX = region.width - region.findValue("split")[1] + 1 - 1;
        int startY = region.findValue("split")[2] + 1;
        int endY = region.height - region.findValue("split")[3] + 1 - 1;
        if (endX >= startX) {
            g.drawLine(startX, 0, endX, 0);
        }
        if (endY >= startY) {
            g.drawLine(0, startY, 0, endY);
        }
        if (region.findValue("pad") != null) {
            int padStartX = region.findValue("pad")[0] + 1;
            int padEndX = region.width - region.findValue("pad")[1] + 1 - 1;
            int padStartY = region.findValue("pad")[2] + 1;
            int padEndY = region.height - region.findValue("pad")[3] + 1 - 1;
            g.drawLine(padStartX, ninePatchImage.getHeight() - 1, padEndX, ninePatchImage.getHeight() - 1);
            g.drawLine(ninePatchImage.getWidth() - 1, padStartY, ninePatchImage.getWidth() - 1, padEndY);
        }
        g.dispose();
        return ninePatchImage;
    }

    private static void unpremultiplyAlphaByteAbgr(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        WritableRaster raster = image.getRaster();
        byte[] rowBytes = new byte[width << 2];
        for (int j = 0; j < height; ++j) {
            raster.getDataElements(0, j, width, 1, rowBytes);
            int byteCount = rowBytes.length;
            for (int k = 0; k < byteCount; k += 4) {
                int alpha = rowBytes[k + 3] & 0xFF;
                if (alpha == 0 || alpha == 255) continue;
                int r = rowBytes[k] & 0xFF;
                int g = rowBytes[k + 1] & 0xFF;
                int b = rowBytes[k + 2] & 0xFF;
                float invAlpha = 255.0f / alpha;
                r = (int)(r * invAlpha);
                g = (int)(g * invAlpha);
                b = (int)(b * invAlpha);
                if (r > 255) {
                    r = 255;
                }
                if (g > 255) {
                    g = 255;
                }
                if (b > 255) {
                    b = 255;
                }
                rowBytes[k] = (byte)r;
                rowBytes[k + 1] = (byte)g;
                rowBytes[k + 2] = (byte)b;
            }
            raster.setDataElements(0, j, width, 1, rowBytes);
        }
    }

    private static void unpremultiplyAlphaIntArgb(BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        WritableRaster raster = image.getRaster();
        int[] rowPixels = new int[width];
        for (int j = 0; j < height; ++j) {
            raster.getDataElements(0, j, width, 1, rowPixels);
            for (int k = 0; k < rowPixels.length; ++k) {
                int argb = rowPixels[k];
                int alpha = argb >>> 24;
                int r = argb >> 16 & 0xFF;
                int g = argb >> 8 & 0xFF;
                argb &= 0xFF;
                if (alpha == 0 || alpha == 255) continue;
                float invAlpha = 255.0f / alpha;
                r = (int)(r * invAlpha);
                g = (int)(g * invAlpha);
                argb = (int)(argb * invAlpha);
                if (r > 255) {
                    r = 255;
                }
                if (g > 255) {
                    g = 255;
                }
                if (argb > 255) {
                    argb = 255;
                }
                rowPixels[k] = alpha << 24 | r << 16 | g << 8 | argb;
            }
            raster.setDataElements(0, j, width, 1, rowPixels);
        }
    }
}

