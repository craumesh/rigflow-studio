package com.ownProject.rigflow.editor.packer;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Texture.TextureWrap;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.TextureAtlasData;
import com.badlogic.gdx.graphics.g2d.TextureAtlas.TextureAtlasData.Region;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.export.encoder.ColorBleedEffect;
import com.ownProject.rigflow.editor.images.InputImage;
import com.ownProject.rigflow.editor.tool.RectAlias;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.Iterator;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;

public class TexturePacker {
    String rootDir;
    private final RigflowPackerSettings settings;
    private Packer packer;
    public final ImageProcessor imageProcessor;
    private final Array<InputImage> inputImages = new Array<>();
    public ProgressTracker progressTracker;

    public TexturePacker(File rootDir, RigflowPackerSettings settings) {
        this.settings = settings;
        settings.validate();
        this.packer = settings.packing == PackingMode.grid ? new Packer() {
            @Override
            public Array<Page> pack(ProgressTracker progressTracker, Array<Rect> rects) {
                if (!settings.silent) {
                    EditorGlobals.logInfo("Packing...");
                }
                int paddingX = settings.paddingX;
                int paddingY = settings.paddingY;
                int maxWidth = paddingX;
                int maxHeight = paddingY;
                if (settings.edgePadding) {
                    if (settings.duplicatePadding) {
                        maxWidth -= paddingX;
                        maxHeight -= paddingY;
                    } else {
                        maxWidth -= paddingX << 1;
                        maxHeight -= paddingY << 1;
                    }
                }
                maxWidth = settings.maxWidth + maxWidth;
                maxHeight = settings.maxHeight + maxHeight;
                int rectCount = rects.size;
                int cellWidth = 0;
                int cellHeight = 0;
                for (int j = 0; j < rectCount; ++j) {
                    Rect item = rects.get(j);
                    cellWidth = Math.max(cellWidth, item.width);
                    cellHeight = Math.max(cellHeight, item.height);
                }
                cellWidth += paddingX;
                cellHeight += paddingY;
                rects.reverse();
                Array<Page> pages = new Array<>();
                while (rects.size > 0) {
                    progressTracker.count = rectCount - rects.size + 1;
                    if (progressTracker.update(progressTracker.count, rectCount)) break;
                    int pageMaxHeight = maxHeight;
                    int pageMaxWidth = maxWidth;
                    int rowHeight = cellHeight;
                    int columnWidth = cellWidth;
                    Page page = new Page();
                    page.outputRects = new Array<>();
                    int rectIndex = rects.size;
                    int cellX = 0;
                    int cellY = 0;
                    --rectIndex;
                    Rect rect;
                    while (rectIndex >= 0) {
                        if (cellX + columnWidth > pageMaxWidth) {
                            if ((cellY += rowHeight) > pageMaxHeight - rowHeight) break;
                            cellX = 0;
                        }
                        rect = rects.removeIndex(rectIndex);
                        rect.x = cellX;
                        rect.y = cellY;
                        rect.width += settings.paddingX;
                        rect.height += settings.paddingY;
                        page.outputRects.add(rect);
                        page.width = Math.max(page.width, cellX += columnWidth);
                        page.height = Math.max(page.height, cellY + rowHeight);
                        --rectIndex;
                    }
                    for (rectIndex = page.outputRects.size - 1; rectIndex >= 0; --rectIndex) {
                        rect = page.outputRects.get(rectIndex);
                        rect.y = page.height - rect.y - rect.height;
                    }
                    page.width -= paddingX;
                    page.height -= paddingY;
                    pages.add(page);
                }
                return pages;
            }
        } : new MaxRectsPacker(settings);
        this.imageProcessor = this.newImageProcessor(settings);
        this.setRootDir(rootDir);
    }

    protected ImageProcessor newImageProcessor(RigflowPackerSettings settings) {
        return new ImageProcessor(settings);
    }

    public final void setRootDir(File rootDir) {
        if (rootDir == null) {
            this.rootDir = null;
            return;
        }
        try {
            this.rootDir = rootDir.getCanonicalPath();
        }
        catch (IOException e) {
            this.rootDir = rootDir.getAbsolutePath();
        }
        this.rootDir = this.rootDir.replace('\\', '/');
        if (!this.rootDir.endsWith("/")) {
            this.rootDir += "/";
        }
    }

    public void addImage(File file) {
        InputImage inputImage = new InputImage();
        inputImage.file = file;
        inputImage.rootPath = this.rootDir;
        this.inputImages.add(inputImage);
    }

    public final void setPacker(Packer packer) {
        this.packer = packer;
    }

    public void pack(File outputDir, String packFileName) {
        if (packFileName.endsWith(this.settings.atlasExtension)) {
            packFileName = packFileName.substring(0, packFileName.length() - this.settings.atlasExtension.length());
        }
        outputDir.mkdirs();
        if (this.progressTracker == null) {
            this.progressTracker = new ProgressTracker() {
                @Override
                public void progress(float progress) {
                }
            };
        }
        this.progressTracker.start(1.0f);
        int scaleCount = this.settings.scale.length;
        for (int j = 0; j < scaleCount; ++j) {
            this.progressTracker.start(1.0f / scaleCount);
            float scale = this.settings.scale[j];
            this.imageProcessor.scale = scale;
            if (this.settings.scaleResampling != null && this.settings.scaleResampling.length > j && this.settings.scaleResampling[j] != null) {
                ResamplingFilter resampling = this.settings.scaleResampling[j];
                this.imageProcessor.resamplingFilter = resampling;
            }
            this.progressTracker.start(0.35f);
            this.progressTracker.count = 0;
            this.progressTracker.total = this.inputImages.size;
            int imgIndex = 0;
            int imgCount = this.inputImages.size;
            while (imgIndex < imgCount) {
                InputImage currentState = this.inputImages.get(imgIndex);
                if (currentState.file != null) {
                    this.imageProcessor.addImage(currentState.file, currentState.rootPath);
                } else {
                    this.imageProcessor.addImage(currentState.image, currentState.name);
                }
                if (this.progressTracker.update(imgIndex + 1, imgCount)) {
                    return;
                }
                ++imgIndex;
                ++this.progressTracker.count;
            }
            this.progressTracker.end();
            this.progressTracker.start(0.19f);
            this.progressTracker.count = 0;
            this.progressTracker.total = this.imageProcessor.rects.size;
            Array<Page> pages = this.packer.pack(this.progressTracker, this.imageProcessor.rects);
            if (this.progressTracker.isCancelled()) {
                return;
            }
            this.progressTracker.end();
            this.progressTracker.start(0.45f);
            this.progressTracker.count = 0;
            this.progressTracker.total = pages.size;
            String scaledPackFileName = this.settings.getScaledAtlasName(packFileName, j);
            File file = new File(outputDir, scaledPackFileName);
            File parentFile = file.getParentFile();
            String name = file.getName();
            int fileIndex = 0;
            int pageCount = pages.size;
            pageLoop: for (int k = 0; k < pageCount; ++k) {
                Page page = pages.get(k);
                int width = page.width;
                int height = page.height;
                int edgePadX = 0;
                int edgePadY = 0;
                if (this.settings.edgePadding) {
                    edgePadX = this.settings.paddingX;
                    edgePadY = this.settings.paddingY;
                    if (this.settings.duplicatePadding) {
                        edgePadX /= 2;
                        edgePadY /= 2;
                    }
                    page.x = edgePadX;
                    page.y = edgePadY;
                    width += edgePadX << 1;
                    height += edgePadY << 1;
                }
                if (this.settings.pot) {
                    width = MathUtils.nextPowerOfTwo(width);
                    height = MathUtils.nextPowerOfTwo(height);
                }
                if (this.settings.multipleOfFour) {
                    width = width % 4 == 0 ? width : width + 4 - width % 4;
                    height = height % 4 == 0 ? height : height + 4 - height % 4;
                }
                width = Math.max(this.settings.minWidth, width);
                height = Math.max(this.settings.minHeight, height);
                page.imageWidth = width;
                page.imageHeight = height;
                File outputFile;
                do {
                    outputFile = new File(parentFile, name + (fileIndex++ == 0 ? "" : fileIndex) + "." + this.settings.outputFormat);
                } while (outputFile.exists());
                new FileHandle(outputFile).parent().mkdirs();
                page.imageName = outputFile.getName();
                int bufferedImageType;
                switch (this.settings.format) {
                    case RGBA8888:
                    case RGBA4444:
                        bufferedImageType = BufferedImage.TYPE_INT_ARGB;
                        break;
                    case RGB565:
                    case RGB888:
                        bufferedImageType = BufferedImage.TYPE_INT_RGB;
                        break;
                    case Alpha:
                        bufferedImageType = BufferedImage.TYPE_BYTE_GRAY;
                        break;
                    default:
                        throw new RuntimeException("Unsupported format: " + this.settings.format);
                }
                BufferedImage bufferedImage = new BufferedImage(width, height, bufferedImageType);
                Graphics2D graphics = (Graphics2D)bufferedImage.getGraphics();
                if (!this.settings.silent) {
                    EditorGlobals.logInfo("Writing " + bufferedImage.getWidth() + "x" + bufferedImage.getHeight() + ": " + EditorGlobals.canonicalPath(outputFile));
                }
                this.progressTracker.start(1.0f / pageCount);
                int rectCount = page.outputRects.size;
                for (int rectIndex = 0; rectIndex < rectCount; ++rectIndex) {
                    Rect rect = page.outputRects.get(rectIndex);
                    BufferedImage regionImage = rect.getImage(this.imageProcessor);
                    int imgWidth = regionImage.getWidth();
                    int imgHeight = regionImage.getHeight();
                    int rectX = page.x + rect.x;
                    int rectY = page.y + page.height - rect.y - (rect.height - this.settings.paddingY);
                    if (rect.vertices == null && this.settings.duplicatePadding) {
                        int padX = this.settings.paddingX / 2;
                        int padY = this.settings.paddingY / 2;
                        if (rect.rotation == 90) {
                            for (int px = 1; px <= padX; ++px) {
                                for (int py = 1; py <= padY; ++py) {
                                    TexturePacker.plot(bufferedImage, rectX - py, rectY + imgWidth - 1 + px, regionImage.getRGB(0, 0));
                                    TexturePacker.plot(bufferedImage, rectX + imgHeight - 1 + py, rectY + imgWidth - 1 + px, regionImage.getRGB(0, imgHeight - 1));
                                    TexturePacker.plot(bufferedImage, rectX - py, rectY - px, regionImage.getRGB(imgWidth - 1, 0));
                                    TexturePacker.plot(bufferedImage, rectX + imgHeight - 1 + py, rectY - px, regionImage.getRGB(imgWidth - 1, imgHeight - 1));
                                }
                            }
                            for (int px = 1; px <= padY; ++px) {
                                for (int py = 0; py < imgWidth; ++py) {
                                    TexturePacker.plot(bufferedImage, rectX - px, rectY + imgWidth - 1 - py, regionImage.getRGB(py, 0));
                                    TexturePacker.plot(bufferedImage, rectX + imgHeight - 1 + px, rectY + imgWidth - 1 - py, regionImage.getRGB(py, imgHeight - 1));
                                }
                            }
                            for (int px = 1; px <= padX; ++px) {
                                for (int py = 0; py < imgHeight; ++py) {
                                    TexturePacker.plot(bufferedImage, rectX + py, rectY - px, regionImage.getRGB(imgWidth - 1, py));
                                    TexturePacker.plot(bufferedImage, rectX + py, rectY + imgWidth - 1 + px, regionImage.getRGB(0, py));
                                }
                            }
                        } else {
                            for (int px = 1; px <= padX; ++px) {
                                for (int py = 1; py <= padY; ++py) {
                                    TexturePacker.plot(bufferedImage, rectX - px, rectY - py, regionImage.getRGB(0, 0));
                                    TexturePacker.plot(bufferedImage, rectX - px, rectY + imgHeight - 1 + py, regionImage.getRGB(0, imgHeight - 1));
                                    TexturePacker.plot(bufferedImage, rectX + imgWidth - 1 + px, rectY - py, regionImage.getRGB(imgWidth - 1, 0));
                                    TexturePacker.plot(bufferedImage, rectX + imgWidth - 1 + px, rectY + imgHeight - 1 + py, regionImage.getRGB(imgWidth - 1, imgHeight - 1));
                                }
                            }
                            for (int px = 1; px <= padY; ++px) {
                                TexturePacker.copyImage(regionImage, 0, 0, imgWidth, 1, bufferedImage, rectX, rectY - px, rect);
                                TexturePacker.copyImage(regionImage, 0, imgHeight - 1, imgWidth, 1, bufferedImage, rectX, rectY + imgHeight - 1 + px, rect);
                            }
                            for (int px = 1; px <= padX; ++px) {
                                TexturePacker.copyImage(regionImage, 0, 0, 1, imgHeight, bufferedImage, rectX - px, rectY, rect);
                                TexturePacker.copyImage(regionImage, imgWidth - 1, 0, 1, imgHeight, bufferedImage, rectX + imgWidth - 1 + px, rectY, rect);
                            }
                        }
                    }
                    TexturePacker.copyImage(regionImage, 0, 0, imgWidth, imgHeight, bufferedImage, rectX, rectY, rect);
                    if (this.settings.debug) {
                        graphics.setColor(Color.magenta);
                        if (rect.vertices == null) {
                            graphics.drawRect(rectX, rectY, rect.width - this.settings.paddingX - 1, rect.height - this.settings.paddingY - 1);
                        } else {
                            int maxPad = Math.max(this.settings.paddingX, this.settings.paddingY);
                            graphics.setStroke(new BasicStroke(1.0f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10.0f, null, 0.0f));
                            TexturePacker.drawDebugPolygon(graphics, rect, rectX, rectY, maxPad, maxPad);
                        }
                    }
                    if (this.progressTracker.update(rectIndex + 1, rectCount)) break pageLoop;
                }
                this.progressTracker.end();
                if (this.settings.bleed && !this.settings.premultiplyAlpha && !this.settings.outputFormat.equalsIgnoreCase("jpg") && !this.settings.outputFormat.equalsIgnoreCase("jpeg")) {
                    bufferedImage = new ColorBleedEffect().processImage(bufferedImage, this.settings.bleedIterations);
                    graphics = (Graphics2D)bufferedImage.getGraphics();
                }
                if (this.settings.debug) {
                    graphics.setColor(Color.magenta);
                    graphics.drawRect(0, 0, width - 1, height - 1);
                }
                ImageInputStream ios = null;
                try {
                    if (this.settings.outputFormat.equalsIgnoreCase("jpg") || this.settings.outputFormat.equalsIgnoreCase("jpeg")) {
                        BufferedImage rgbCanvas = new BufferedImage(bufferedImage.getWidth(), bufferedImage.getHeight(), BufferedImage.TYPE_3BYTE_BGR);
                        rgbCanvas.getGraphics().drawImage(bufferedImage, 0, 0, null);
                        Iterator<ImageWriter> imageWritersByFormatName = ImageIO.getImageWritersByFormatName("jpg");
                        ImageWriter imageWriter = imageWritersByFormatName.next();
                        ImageWriteParam imageWriteParam = imageWriter.getDefaultWriteParam();
                        imageWriteParam.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                        imageWriteParam.setCompressionQuality(this.settings.jpegQuality);
                        ios = ImageIO.createImageOutputStream(outputFile);
                        imageWriter.setOutput(ios);
                        imageWriter.write(null, new IIOImage(rgbCanvas, null, null), imageWriteParam);
                    } else {
                        if (this.settings.premultiplyAlpha) {
                            bufferedImage.getColorModel().coerceData(bufferedImage.getRaster(), true);
                        }
                        ImageIO.write(bufferedImage, "png", outputFile);
                    }
                }
                catch (IOException e) {
                    throw new RuntimeException("Error writing file: " + outputFile, e);
                }
                finally {
                    if (ios != null) {
                        try {
                            ios.close();
                        }
                        catch (Exception ignored) {
                            // the page image is already written; a failed close leaves nothing to recover
                        }
                    }
                }
                if (this.progressTracker.update(k + 1, pageCount)) break;
                ++this.progressTracker.count;
            }
            this.progressTracker.end();
            this.progressTracker.start(0.01f);
            try {
                this.writePackFile(outputDir, scaledPackFileName, pages);
            }
            catch (IOException e) {
                throw new RuntimeException("Error writing pack file.", e);
            }
            this.imageProcessor.rects.clear();
            this.imageProcessor.rectsByHash.clear();
            this.progressTracker.end();
            this.progressTracker.end();
            if (!this.progressTracker.update(j + 1, scaleCount)) continue;
            return;
        }
        this.progressTracker.end();
    }

    private static void plot(BufferedImage dst, int x, int y, int argb) {
        if (x >= 0 && x < dst.getWidth() && y >= 0 && y < dst.getHeight()) {
            dst.setRGB(x, y, argb);
        }
    }

    private static void copyImage(BufferedImage src, int srcX, int srcY, int width, int height, BufferedImage dst, int dstX, int dstY, Rect rect) {
        if (rect.vertices == null) {
            if (rect.rotation == 90) {
                for (int j = 0; j < width; ++j) {
                    for (int k = 0; k < height; ++k) {
                        TexturePacker.plot(dst, dstX + k, dstY + width - j - 1, src.getRGB(srcX + j, srcY + k));
                    }
                }
            } else {
                for (int j = 0; j < width; ++j) {
                    for (int k = 0; k < height; ++k) {
                        TexturePacker.plot(dst, dstX + j, dstY + k, src.getRGB(srcX + j, srcY + k));
                    }
                }
            }
        } else {
            float[] vertices = rect.vertices.items;
            int vertexCount = rect.vertices.size;
            int origHeight = rect.originalHeight;
            int baseX = srcX + rect.offsetX;
            int baseY = srcY + rect.offsetY;
            if (rect.rotation == 90) {
                for (int j = 0; j < width; ++j) {
                    for (int k = 0; k < height; ++k) {
                        if (!Intersector.isPointInPolygon(vertices, 0, vertexCount, baseX + j, origHeight - (baseY + k))) continue;
                        TexturePacker.plot(dst, dstX + k, dstY + width - j - 1, src.getRGB(srcX + j, srcY + k));
                    }
                }
            } else if (rect.rotation == 180) {
                for (int j = 0; j < width; ++j) {
                    for (int k = 0; k < height; ++k) {
                        if (!Intersector.isPointInPolygon(vertices, 0, vertexCount, baseX + j, origHeight - (baseY + k))) continue;
                        TexturePacker.plot(dst, dstX + width - j - 1, dstY + height - k - 1, src.getRGB(srcX + j, srcY + k));
                    }
                }
            } else if (rect.rotation == 270) {
                for (int j = 0; j < width; ++j) {
                    for (int k = 0; k < height; ++k) {
                        if (!Intersector.isPointInPolygon(vertices, 0, vertexCount, baseX + j, origHeight - (baseY + k))) continue;
                        TexturePacker.plot(dst, dstX + height - k - 1, dstY + j, src.getRGB(srcX + j, srcY + k));
                    }
                }
            } else {
                for (int j = 0; j < width; ++j) {
                    for (int k = 0; k < height; ++k) {
                        if (!Intersector.isPointInPolygon(vertices, 0, vertexCount, baseX + j, origHeight - (baseY + k))) continue;
                        TexturePacker.plot(dst, dstX + j, dstY + k, src.getRGB(srcX + j, srcY + k));
                    }
                }
            }
        }
    }

    private static void drawDebugPolygon(Graphics2D g, Rect rect, int x, int y, int padX, int padY) {
        int pointCount = rect.vertices.size >> 1;
        int[] xPoints = new int[pointCount];
        int[] yPoints = new int[pointCount];
        int ptIdx = 0;
        int coordIdx = 0;
        while (ptIdx < pointCount) {
            xPoints[ptIdx] = (int)rect.vertices.items[coordIdx];
            yPoints[ptIdx] = (int)(rect.originalHeight - rect.vertices.items[coordIdx + 1]);
            ++ptIdx;
            coordIdx += 2;
        }
        AffineTransform transform = new AffineTransform();
        transform.translate(x, y);
        if (rect.rotation == 90) {
            transform.translate(0.0, rect.height - padY);
            transform.rotate(Math.toRadians(-rect.rotation));
        } else if (rect.rotation == 180) {
            transform.translate(-padX, rect.height - padY);
            transform.translate(rect.width, 0.0);
            transform.rotate(Math.toRadians(-rect.rotation));
        } else if (rect.rotation == 270) {
            transform.translate(rect.width - padX, 0.0);
            transform.rotate(Math.toRadians(-rect.rotation));
        }
        transform.translate(-rect.offsetX, -rect.offsetY);
        AffineTransform oldTransform = g.getTransform();
        g.setTransform(transform);
        g.drawPolygon(xPoints, yPoints, pointCount);
        g.setTransform(oldTransform);
    }

    private void writePackFile(File outputDir, String packFileName, Array<Page> pages) throws IOException {
        File packFile = new File(outputDir, packFileName + this.settings.atlasExtension);
        packFile.getParentFile().mkdirs();
        if (packFile.exists()) {
            TextureAtlas.TextureAtlasData textureAtlasData = new TextureAtlasData(new FileHandle(packFile), new FileHandle(packFile), false);
            for (Page page : pages) {
                for (Rect existingRect : page.outputRects) {
                    String regionName = Rect.getAtlasName(existingRect.name, this.settings.flattenPaths);
                    for (TextureAtlas.TextureAtlasData.Region regionData : textureAtlasData.getRegions()) {
                        if (!regionData.name.equals(regionName)) continue;
                        throw new GdxRuntimeException("A region with the name \"" + regionName + "\" has already been packed: " + existingRect.name);
                    }
                }
            }
        }
        Writer writer = new OutputStreamWriter(new FileOutputStream(packFile, true), "UTF-8");
        for (Page page : pages) {
            writer.write("\n" + page.imageName + "\n");
            writer.write("size: " + page.imageWidth + "," + page.imageHeight + "\n");
            writer.write("format: " + this.settings.format + "\n");
            writer.write("filter: " + this.settings.filterMin + "," + this.settings.filterMag + "\n");
            writer.write("repeat: " + (this.settings.wrapX == TextureWrap.Repeat && this.settings.wrapY == TextureWrap.Repeat ? "xy" : (this.settings.wrapX == TextureWrap.Repeat && this.settings.wrapY == TextureWrap.ClampToEdge ? "x" : (this.settings.wrapX == TextureWrap.ClampToEdge && this.settings.wrapY == TextureWrap.Repeat ? "y" : "none"))) + "\n");
            page.outputRects.sort();
            for (Rect primaryRect : page.outputRects) {
                this.writeRect(writer, page, primaryRect, primaryRect.name);
                Array<RectAlias> aliases = new Array(primaryRect.aliases.toArray());
                aliases.sort();
                for (RectAlias alias : aliases) {
                    Rect aliasRect = new Rect();
                    aliasRect.set(primaryRect);
                    aliasRect.name = alias.name;
                    aliasRect.index = alias.index;
                    aliasRect.splits = alias.splits;
                    aliasRect.pads = alias.pads;
                    aliasRect.offsetX = alias.offsetX;
                    aliasRect.offsetY = alias.offsetY;
                    aliasRect.originalWidth = alias.originalWidth;
                    aliasRect.originalHeight = alias.originalHeight;
                    this.writeRect(writer, page, aliasRect, alias.name);
                }
            }
        }
        writer.close();
    }

    private void writeRect(Writer writer, Page page, Rect rect, String name) throws IOException {
        String rotateStr = rect.rotation == 0 ? "false" : (rect.rotation == 90 ? "true" : Integer.toString(rect.rotation));
        writer.write(Rect.getAtlasName(name, this.settings.flattenPaths) + "\n");
        writer.write("  rotate: " + rotateStr + "\n");
        writer.write("  xy: " + (page.x + rect.x) + ", " + (page.y + page.height - rect.y - (rect.height - this.settings.paddingY)) + "\n");
        writer.write("  size: " + rect.regionWidth + ", " + rect.regionHeight + "\n");
        if (rect.splits != null) {
            writer.write("  split: " + rect.splits[0] + ", " + rect.splits[1] + ", " + rect.splits[2] + ", " + rect.splits[3] + "\n");
        }
        if (rect.pads != null) {
            if (rect.splits == null) {
                writer.write("  split: 0, 0, 0, 0\n");
            }
            writer.write("  pad: " + rect.pads[0] + ", " + rect.pads[1] + ", " + rect.pads[2] + ", " + rect.pads[3] + "\n");
        }
        writer.write("  orig: " + rect.originalWidth + ", " + rect.originalHeight + "\n");
        writer.write("  offset: " + rect.offsetX + ", " + (rect.originalHeight - rect.regionHeight - rect.offsetY) + "\n");
        writer.write("  index: " + rect.index + "\n");
    }
}

