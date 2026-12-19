package com.ownProject.rigflow.editor.packer;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Sort;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import java.util.Comparator;

final class MaxRectsPacker implements Packer {
    final RigflowPackerSettings settings;
    private final int[] methods = FreeRectChoiceHeuristic.values();
    private final MaxRects maxRects = new MaxRects(this);
    private final Sort sort = new Sort();
    private final Comparator<Rect> rectComparator = new Comparator<Rect>() {
        @Override
        public int compare(Rect rect, Rect secondRect) {
            return Rect.getAtlasName(rect.name, settings.flattenPaths).compareTo(Rect.getAtlasName(secondRect.name, settings.flattenPaths));
        }
    };

    public MaxRectsPacker(RigflowPackerSettings settings) {
        this.settings = settings;
        if (settings.minWidth > settings.maxWidth) {
            throw new RuntimeException("Page min width cannot be higher than max width.");
        }
        if (settings.minHeight > settings.maxHeight) {
            throw new RuntimeException("Page min height cannot be higher than max height.");
        }
    }

    @Override
    public Array<Page> pack(ProgressTracker progress, Array<Rect> inputRects) {
        Array<Rect> remainingRects = inputRects;
        int totalRects = remainingRects.size;
        for (int j = 0; j < totalRects; ++j) {
            Rect rect = remainingRects.get(j);
            rect.width += this.settings.paddingX;
            rect.height += this.settings.paddingY;
        }
        if (this.settings.fast) {
            if (this.settings.rotation) {
                this.sort.sort(remainingRects, new Comparator<Rect>() {
                    @Override
                    public int compare(Rect rect, Rect secondRect) {
                        int firstMaxSide = rect.width > rect.height ? rect.width : rect.height;
                        int secondMaxSide = secondRect.width > secondRect.height ? secondRect.width : secondRect.height;
                        return secondMaxSide - firstMaxSide;
                    }
                });
            } else {
                this.sort.sort(remainingRects, new Comparator<Rect>() {
                    @Override
                    public int compare(Rect rect, Rect secondRect) {
                        return secondRect.width - rect.width;
                    }
                });
            }
        }
        Array<Page> pages = new Array<>();
        while (remainingRects.size > 0) {
            progress.count = totalRects - remainingRects.size + 1;
            if (progress.update(progress.count, totalRects)) break;
            Page packedPage = this.packPage(progress, remainingRects);
            if (progress.isCancelled()) {
                return null;
            }
            pages.add(packedPage);
            remainingRects = packedPage.remainingRects;
        }
        return pages;
    }

    private Page packPage(ProgressTracker progress, Array<Rect> pageInputRects) {
        int paddingX = this.settings.paddingX;
        int paddingY = this.settings.paddingY;
        float maxWidth = this.settings.maxWidth;
        float maxHeight = this.settings.maxHeight;
        boolean edgePadX = false;
        boolean edgePadY = false;
        if (this.settings.edgePadding) {
            if (this.settings.duplicatePadding) {
                maxWidth -= (float)paddingX;
                maxHeight -= (float)paddingY;
            } else {
                maxWidth -= (float)(paddingX << 1);
                maxHeight -= (float)(paddingY << 1);
            }
            edgePadX = paddingX > 0;
            edgePadY = paddingY > 0;
        }
        int minWidth = Integer.MAX_VALUE;
        int minHeight = Integer.MAX_VALUE;
        int rectCount = pageInputRects.size;
        for (int j = 0; j < rectCount; ++j) {
            Rect rect = pageInputRects.get(j);
            int rectWidth = rect.width - paddingX;
            int rectHeight = rect.height - paddingY;
            minWidth = Math.min(minWidth, rectWidth);
            minHeight = Math.min(minHeight, rectHeight);
            if (this.settings.rotation) {
                if ((rectWidth > maxWidth || rectHeight > maxHeight) && (rectWidth > maxHeight || rectHeight > maxWidth)) {
                    String edgePaddingInfo = edgePadX || edgePadY ? " and edge padding " + paddingX + "*2," + paddingY + "*2" : "";
                    throw new RuntimeException("Image does not fit within max page size " + this.settings.maxWidth + "x" + this.settings.maxHeight + edgePaddingInfo + ": " + rect.name + "[" + rectWidth + "," + rectHeight + "]");
                }
            } else {
                if (rectWidth > maxWidth) {
                    String edgePaddingXInfo = edgePadX ? " and X edge padding " + paddingX + "*2" : "";
                    throw new RuntimeException("Image does not fit within max page width " + this.settings.maxWidth + edgePaddingXInfo + ": " + rect.name + "[" + rectWidth + "," + rectHeight + "]");
                }
                if (rectHeight > maxHeight && (!this.settings.rotation || rectWidth > maxHeight)) {
                    String edgePaddingYInfo = edgePadY ? " and Y edge padding " + paddingY + "*2" : "";
                    throw new RuntimeException("Image does not fit within max page height " + this.settings.maxHeight + edgePaddingYInfo + ": " + rect.name + "[" + rectWidth + "," + rectHeight + "]");
                }
            }
        }
        minWidth = Math.max(minWidth, this.settings.minWidth);
        minHeight = Math.max(minHeight, this.settings.minHeight);
        int adjustX = paddingX;
        int adjustY = paddingY;
        if (this.settings.edgePadding) {
            if (this.settings.duplicatePadding) {
                adjustX -= paddingX;
                adjustY -= paddingY;
            } else {
                adjustX -= paddingX << 1;
                adjustY -= paddingY << 1;
            }
        }
        if (!this.settings.silent) {
            System.out.print("Packing");
        }
        Page page = null;
        if (this.settings.square) {
            int minSize = Math.max(minWidth, minHeight);
            int maxSize = Math.min(this.settings.maxWidth, this.settings.maxHeight);
            MaxRectsBinarySearch sizeSearch = new MaxRectsBinarySearch(minSize, maxSize, this.settings.fast ? 25 : 15, this.settings.pot, this.settings.multipleOfFour);
            int size = sizeSearch.reset();
            int attempts = 0;
            while (size != -1) {
                Page sizeResult = this.packAtSize(progress, true, size + adjustX, size + adjustY, pageInputRects);
                if (progress.isCancelled()) {
                    return null;
                }
                if (!this.settings.silent) {
                    if (++attempts % 70 == 0) {
                        EditorGlobals.logInfo("");
                    }
                    System.out.print(".");
                }
                page = this.getBest(page, sizeResult);
                size = sizeSearch.next(sizeResult == null);
            }
            if (!this.settings.silent) {
                EditorGlobals.logInfo("");
            }
            if (page == null) {
                page = this.packAtSize(progress, false, maxSize + adjustX, maxSize + adjustY, pageInputRects);
            }
            if (progress.isCancelled()) {
                return null;
            }
            this.sort.sort(page.outputRects, this.rectComparator);
            int squareWidth = Math.max(page.width, page.height) - paddingX;
            int squareHeight = Math.max(page.width, page.height) - paddingY;
            page.width = squareWidth;
            page.height = squareHeight;
            return page;
        }
        MaxRectsBinarySearch widthSearch = new MaxRectsBinarySearch(minWidth, this.settings.maxWidth, this.settings.fast ? 25 : 15, this.settings.pot, this.settings.multipleOfFour);
        MaxRectsBinarySearch heightSearch = new MaxRectsBinarySearch(minHeight, this.settings.maxHeight, this.settings.fast ? 25 : 15, this.settings.pot, this.settings.multipleOfFour);
        int width = widthSearch.reset();
        int attempts = 0;
        int height = this.settings.square ? width : heightSearch.reset();
        while (true) {
            Page bestWidthResult = null;
            while (width != -1) {
                Page widthResult = this.packAtSize(progress, true, width + adjustX, height + adjustY, pageInputRects);
                if (progress.isCancelled()) {
                    return null;
                }
                if (!this.settings.silent) {
                    if (++attempts % 70 == 0) {
                        EditorGlobals.logInfo("");
                    }
                    System.out.print(".");
                }
                bestWidthResult = this.getBest(bestWidthResult, widthResult);
                width = widthSearch.next(widthResult == null);
                if (this.settings.square) {
                    height = width;
                }
            }
            page = this.getBest(page, bestWidthResult);
            if (this.settings.square) {
                break;
            }
            height = heightSearch.next(bestWidthResult == null);
            if (height == -1) {
                break;
            }
            width = widthSearch.reset();
        }
        if (!this.settings.silent) {
            EditorGlobals.logInfo("");
        }
        if (page == null) {
            page = this.packAtSize(progress, false, this.settings.maxWidth + adjustX, this.settings.maxHeight + adjustY, pageInputRects);
        }
        if (progress.isCancelled()) {
            return null;
        }
        this.sort.sort(page.outputRects, this.rectComparator);
        page.width -= paddingX;
        page.height -= paddingY;
        return page;
    }

    private Page packAtSize(ProgressTracker progressTracker, boolean fully, int width, int height, Array<Rect> inputRects) {
        Page bestResult = null;
        int methodCount = this.methods.length;
        for (int j = 0; j < methodCount; ++j) {
            int method = this.methods[j];
            MaxRects maxRects = this.maxRects;
            maxRects.binWidth = width;
            maxRects.binHeight = height;
            maxRects.usedRectangles.clear();
            maxRects.freeRectangles.clear();
            Rect freeRect = new Rect();
            freeRect.x = 0;
            freeRect.y = 0;
            freeRect.width = width;
            freeRect.height = height;
            maxRects.freeRectangles.add(freeRect);
            Page page;
            if (!this.settings.fast) {
                Array<Rect> remainingRects = new Array<>(inputRects);
                boolean cancelled = false;
                while (remainingRects.size > 0) {
                    if (progressTracker.isCancelled()) {
                        cancelled = true;
                        break;
                    }
                    int bestIndex = -1;
                    Rect bestNode = new Rect();
                    bestNode.score1 = Integer.MAX_VALUE;
                    bestNode.score2 = Integer.MAX_VALUE;
                    for (int k = 0; k < remainingRects.size; ++k) {
                        Rect scoredRect = maxRects.scoreRect(remainingRects.get(k), method);
                        if (scoredRect.score1 >= bestNode.score1 && (scoredRect.score1 != bestNode.score1 || scoredRect.score2 >= bestNode.score2)) continue;
                        bestNode.set(remainingRects.get(k));
                        bestNode.score1 = scoredRect.score1;
                        bestNode.score2 = scoredRect.score2;
                        bestNode.x = scoredRect.x;
                        bestNode.y = scoredRect.y;
                        bestNode.width = scoredRect.width;
                        bestNode.height = scoredRect.height;
                        bestNode.rotation = scoredRect.rotation;
                        bestIndex = k;
                    }
                    if (bestIndex == -1) break;
                    if (progressTracker.isCancelled()) {
                        cancelled = true;
                        break;
                    }
                    int freeCount = maxRects.freeRectangles.size;
                    for (int k = 0; k < freeCount; ++k) {
                        if (!maxRects.splitFreeNode(maxRects.freeRectangles.get(k), bestNode)) continue;
                        maxRects.freeRectangles.removeIndex(k);
                        --k;
                        --freeCount;
                    }
                    maxRects.pruneFreeList();
                    maxRects.usedRectangles.add(bestNode);
                    remainingRects.removeIndex(bestIndex);
                }
                if (cancelled) {
                    page = null;
                } else {
                    Page packedPage = maxRects.getResult();
                    packedPage.remainingRects = remainingRects;
                    page = packedPage;
                }
                if (progressTracker.isCancelled()) {
                    return null;
                }
            } else {
                if (progressTracker.isCancelled()) {
                    return null;
                }
                Array<Rect> remainingRects = new Array<>();
                int rectCount = inputRects.size;
                for (int k = 0; k < rectCount; ++k) {
                    Rect rect = inputRects.get(k);
                    Rect scoredRect = maxRects.scoreRect(rect, method);
                    if (scoredRect.height != 0) {
                        int freeCount = maxRects.freeRectangles.size;
                        for (int freeIndex = 0; freeIndex < freeCount; ++freeIndex) {
                            if (!maxRects.splitFreeNode(maxRects.freeRectangles.get(freeIndex), scoredRect)) continue;
                            maxRects.freeRectangles.removeIndex(freeIndex);
                            --freeIndex;
                            --freeCount;
                        }
                        maxRects.pruneFreeList();
                        Rect inserted = new Rect();
                        inserted.set(rect);
                        inserted.score1 = scoredRect.score1;
                        inserted.score2 = scoredRect.score2;
                        inserted.x = scoredRect.x;
                        inserted.y = scoredRect.y;
                        inserted.width = scoredRect.width;
                        inserted.height = scoredRect.height;
                        inserted.rotation = scoredRect.rotation;
                        maxRects.usedRectangles.add(inserted);
                        continue;
                    }
                    while (k < rectCount) {
                        remainingRects.add(inputRects.get(k++));
                    }
                }
                page = maxRects.getResult();
                page.remainingRects = remainingRects;
            }
            if (fully && page.remainingRects.size > 0 || page.outputRects.size == 0) continue;
            bestResult = this.getBest(bestResult, page);
        }
        return bestResult;
    }

    private Page getBest(Page first, Page second) {
        if (first == null) {
            return second;
        }
        if (second == null) {
            return first;
        }
        return first.occupancy < second.occupancy ? first : second;
    }
}

