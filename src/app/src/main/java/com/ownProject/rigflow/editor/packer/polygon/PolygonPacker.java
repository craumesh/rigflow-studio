package com.ownProject.rigflow.editor.packer.polygon;

import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.packer.EditorTexturePacker;
import com.ownProject.rigflow.editor.packer.Packer;
import com.ownProject.rigflow.editor.packer.Page;
import com.ownProject.rigflow.editor.packer.ProgressTracker;
import com.ownProject.rigflow.editor.packer.Rect;
import java.util.Comparator;

public final class PolygonPacker implements Packer {
    private EditorTexturePacker editorTexturePacker;

    public PolygonPacker(EditorTexturePacker texturePacker) {
        this.editorTexturePacker = texturePacker;
    }

    @Override
    public Array<Page> pack(ProgressTracker progress, Array<Rect> rects) {
        Array<PackerPolygon> polygons = new Array<>();
        float scale = this.editorTexturePacker.imageProcessor.scale;
        for (Rect rectItem : rects) {
            FloatArray outline = this.editorTexturePacker.polygonsByName.get(rectItem.name);
            if (outline == null) {
                outline = FloatArray.with(0.0f, 0.0f, rectItem.width, 0.0f, rectItem.width, rectItem.height, 0.0f, rectItem.height);
                polygons.add(new PackerPolygon(outline, 0.0f, 0.0f, 0, rectItem.name, rectItem));
                continue;
            }
            rectItem.vertices = new FloatArray(outline);
            FloatArray scaledItems = rectItem.vertices;
            float[] scaledValues = scaledItems.items;
            int index = 0;
            int count = scaledItems.size;
            while (index < count) {
                int coordIdx = index++;
                scaledValues[coordIdx] = scaledValues[coordIdx] * scale;
            }
            PackerPolygon packerPolygon = new PackerPolygon(outline, 0.0f, 0.0f, 0, rectItem.name, rectItem);
            int outlineSize = packerPolygon.vertices.size;
            FloatArray scaledOutline = new FloatArray(outlineSize);
            scaledOutline.setSize(outlineSize);
            float[] sourceValues = packerPolygon.vertices.items;
            float[] targetValues = scaledOutline.items;
            for (int valueIndex = 0; valueIndex < outlineSize; ++valueIndex) {
                targetValues[valueIndex] = sourceValues[valueIndex] * scale;
            }
            polygons.add(new PackerPolygon(packerPolygon, scaledOutline));
        }
        PolygonBinPacker binPacker = new PolygonBinPacker(this.editorTexturePacker.packerSettings);
        Array<PackerPolygon> remaining = polygons;
        binPacker.progressTracker = progress;
        remaining = new Array<>(remaining);
        binPacker.sort.sort(remaining, new Comparator() {
            public int compare(Object first, Object second) {
                PackerPolygon secondPolygon = (PackerPolygon)second;
                PackerPolygon packerPolygon = (PackerPolygon)first;
                return packerPolygon.name.compareTo(secondPolygon.name);
            }
        });
        long startTime = System.currentTimeMillis();
        Array<Page> pages = new Array<>();
        int totalCount = remaining.size;
        while (remaining.size > 0) {
            int step = totalCount - remaining.size + 1;
            progress.count = step;
            if (progress.update(progress.count, totalCount)) {
                return pages;
            }
            Array<PackerPolygon> pagePolygons = remaining;
            int paddingX = binPacker.settings.paddingX;
            int paddingY = binPacker.settings.paddingY;
            float maxWidth = binPacker.settings.maxWidth;
            float maxHeight = binPacker.settings.maxHeight;
            boolean padEdgesX = false;
            boolean padEdgesY = false;
            if (binPacker.settings.edgePadding) {
                if (binPacker.settings.duplicatePadding) {
                    maxWidth -= (float)paddingX;
                    maxHeight -= (float)paddingY;
                } else {
                    maxWidth -= (float)(paddingX << 1);
                    maxHeight -= (float)(paddingY << 1);
                }
                padEdgesX = paddingX > 0;
                padEdgesY = paddingY > 0;
            }
            int padding = Math.max(paddingX, paddingY);
            int minSize = Integer.MAX_VALUE;
            int polygonIndex = 0;
            int polygonCount = pagePolygons.size;
            while (polygonIndex < polygonCount) {
                PackerPolygon polygon = pagePolygons.get(polygonIndex);
                int polygonWidth = (int)Math.ceil(polygon.width) - padding;
                int polygonHeight = (int)Math.ceil(polygon.height) - padding;
                minSize = Math.min(minSize, polygonWidth);
                minSize = Math.min(minSize, polygonHeight);
                if ((polygonWidth > maxWidth || polygonHeight > maxHeight) && (polygonWidth > maxHeight || polygonHeight > maxWidth)) {
                    String paddingInfo = padEdgesX || padEdgesY ? " and edge padding " + paddingX + "*2," + paddingY + "*2" : "";
                    throw new RuntimeException("Polygon does not fit within max page size " + binPacker.settings.maxWidth + "x" + binPacker.settings.maxHeight + paddingInfo + ": " + polygon.name + " " + polygonWidth + "x" + polygonHeight);
                }
                ++polygonIndex;
            }
            polygonIndex = Math.max(minSize, binPacker.settings.minWidth);
            Math.max(minSize, binPacker.settings.minHeight);
            int extraWidth = paddingX;
            int extraHeight = paddingY;
            if (binPacker.settings.edgePadding) {
                if (binPacker.settings.duplicatePadding) {
                    extraWidth -= paddingX;
                    extraHeight -= paddingY;
                } else {
                    extraWidth -= paddingX << 1;
                    extraHeight -= paddingY << 1;
                }
            }
            if (!binPacker.settings.silent) {
                EditorGlobals.logInfo("Packing...");
            }
            PackerPolygonFileNameComparator comparator = new PackerPolygonFileNameComparator(binPacker);
            PolygonBinPackerPage page;
            if (binPacker.settings.square) {
                int squareSize = Math.min(binPacker.settings.maxWidth, binPacker.settings.maxHeight);
                PolygonBinPackerPage squarePage = binPacker.packPage(true, squareSize + extraWidth, squareSize + extraHeight, padding, pagePolygons);
                boolean cancelled = binPacker.progressTracker.isCancelled();
                if (!cancelled && squarePage == null) {
                    squarePage = binPacker.packPage(false, squareSize + extraWidth, squareSize + extraHeight, padding, pagePolygons);
                    cancelled = binPacker.progressTracker.isCancelled();
                }
                if (cancelled) {
                    page = null;
                } else {
                    binPacker.sort.sort(squarePage.placedPolygons, comparator);
                    int pageWidth = Math.max(squarePage.width, squarePage.height) - paddingX;
                    int pageHeight = Math.max(squarePage.width, squarePage.height) - paddingY;
                    squarePage.width = pageWidth;
                    squarePage.height = pageHeight;
                    page = squarePage;
                }
            } else {
                PolygonBinPackerPage fullPage = binPacker.packPage(true, binPacker.settings.maxWidth + extraWidth, binPacker.settings.maxHeight + extraHeight, padding, pagePolygons);
                boolean cancelled = binPacker.progressTracker.isCancelled();
                if (!cancelled && fullPage == null) {
                    fullPage = binPacker.packPage(false, binPacker.settings.maxWidth + extraWidth, binPacker.settings.maxHeight + extraHeight, padding, pagePolygons);
                    cancelled = binPacker.progressTracker.isCancelled();
                }
                if (cancelled) {
                    page = null;
                } else {
                    binPacker.sort.sort(fullPage.placedPolygons, comparator);
                    fullPage.width -= paddingX;
                    fullPage.height -= paddingY;
                    page = fullPage;
                }
            }
            if (progress.isCancelled()) {
                return pages;
            }
            pages.add(page);
            int finalWidth = page.width;
            int finalHeight = page.height;
            int edgePadX = 0;
            int edgePadY = 0;
            if (binPacker.settings.edgePadding) {
                edgePadX = binPacker.settings.paddingX;
                edgePadY = binPacker.settings.paddingY;
                if (binPacker.settings.duplicatePadding) {
                    edgePadX /= 2;
                    edgePadY /= 2;
                }
                page.x = edgePadX;
                page.y = edgePadY;
                finalWidth += edgePadX << 1;
                finalHeight += edgePadY << 1;
            }
            if (binPacker.settings.pot) {
                finalWidth = MathUtils.nextPowerOfTwo(finalWidth);
                finalHeight = MathUtils.nextPowerOfTwo(finalHeight);
            }
            if (binPacker.settings.multipleOfFour) {
                finalWidth = finalWidth % 4 == 0 ? finalWidth : finalWidth + 4 - finalWidth % 4;
                finalHeight = finalHeight % 4 == 0 ? finalHeight : finalHeight + 4 - finalHeight % 4;
            }
            finalWidth = Math.max(binPacker.settings.minWidth, finalWidth);
            finalHeight = Math.max(binPacker.settings.minHeight, finalHeight);
            page.imageWidth = finalWidth;
            page.imageHeight = finalHeight;
            remaining = page.unplacedPolygons;
        }
        for (Page pageItem : pages) {
            PolygonBinPackerPage resultPage = (PolygonBinPackerPage)pageItem;
            for (PackerPolygon polygonItem : resultPage.placedPolygons) {
                Rect placedRect = polygonItem.rect;
                if (placedRect == null) continue;
                placedRect.x = (int)polygonItem.x;
                placedRect.y = (int)polygonItem.y;
                placedRect.width = (int)polygonItem.width;
                placedRect.height = (int)polygonItem.height;
                placedRect.rotation = polygonItem.rotation;
                resultPage.outputRects.add(placedRect);
            }
        }
        PolygonBinPacker.log(PolygonPackerLogLevel.info, "Placement completed in %g seconds", (System.currentTimeMillis() - startTime) / 1000.0);
        return pages;
    }

    static final class PackerPolygonFileNameComparator implements Comparator {
        private PolygonBinPacker packer;

        PackerPolygonFileNameComparator(PolygonBinPacker binPacker) {
            this.packer = binPacker;
        }

        public int compare(Object first, Object second) {
            PackerPolygon secondPolygon = (PackerPolygon)second;
            PackerPolygon packerPolygon = (PackerPolygon)first;
            return Rect.getAtlasName(packerPolygon.name, this.packer.settings.flattenPaths).compareTo(Rect.getAtlasName(secondPolygon.name, this.packer.settings.flattenPaths));
        }
    }
}
