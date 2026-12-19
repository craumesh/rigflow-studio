package com.ownProject.rigflow.editor.packer;
import com.badlogic.gdx.utils.Array;

final class MaxRects {
    int binWidth;
    int binHeight;
    final Array<Rect> usedRectangles = new Array<>();
    final Array<Rect> freeRectangles = new Array<>();
    private MaxRectsPacker maxRectsPacker;

    MaxRects(MaxRectsPacker packer) {
        this.maxRectsPacker = packer;
    }

    public Page getResult() {
        int width = 0;
        int height = 0;
        for (int j = 0; j < this.usedRectangles.size; ++j) {
            Rect rect = this.usedRectangles.get(j);
            width = Math.max(width, rect.x + rect.width);
            height = Math.max(height, rect.y + rect.height);
        }
        Page page = new Page();
        page.outputRects = new Array<>(this.usedRectangles);
        page.occupancy = this.getBoundingArea();
        page.width = width;
        page.height = height;
        return page;
    }

    Rect scoreRect(Rect rect, int method) {
        int width = rect.width;
        int height = rect.height;
        int rotatedWidth = height - this.maxRectsPacker.settings.paddingY + this.maxRectsPacker.settings.paddingX;
        int rotatedHeight = width - this.maxRectsPacker.settings.paddingX + this.maxRectsPacker.settings.paddingY;
        boolean rotate = rect.canRotate && this.maxRectsPacker.settings.rotation;
        Rect newNode = null;
        switch (method) {
            case FreeRectChoiceHeuristic.BEST_SHORT_SIDE_FIT:
                newNode = this.findPositionForNewNodeBestShortSideFit(width, height, rotatedWidth, rotatedHeight, rotate);
                break;
            case FreeRectChoiceHeuristic.BOTTOM_LEFT_RULE:
                newNode = this.findPositionForNewNodeBottomLeft(width, height, rotatedWidth, rotatedHeight, rotate);
                break;
            case FreeRectChoiceHeuristic.CONTACT_POINT_RULE:
                newNode = this.findPositionForNewNodeContactPoint(width, height, rotatedWidth, rotatedHeight, rotate);
                newNode.score1 = -newNode.score1;
                break;
            case FreeRectChoiceHeuristic.BEST_LONG_SIDE_FIT:
                newNode = this.findPositionForNewNodeBestLongSideFit(width, height, rotatedWidth, rotatedHeight, rotate);
                break;
            case FreeRectChoiceHeuristic.BEST_AREA_FIT:
                newNode = this.findPositionForNewNodeBestAreaFit(width, height, rotatedWidth, rotatedHeight, rotate);
                break;
        }
        if (newNode.height == 0) {
            newNode.score1 = Integer.MAX_VALUE;
            newNode.score2 = Integer.MAX_VALUE;
        }
        return newNode;
    }

    private int getBoundingArea() {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (int j = 0; j < this.usedRectangles.size; ++j) {
            Rect rect = this.usedRectangles.get(j);
            minX = Math.min(minX, rect.x);
            minY = Math.min(minY, rect.y);
            maxX = Math.max(maxX, rect.x + rect.width);
            maxY = Math.max(maxY, rect.y + rect.height);
        }
        return (maxX - minX) * (maxY - minY);
    }

    private Rect findPositionForNewNodeBottomLeft(int width, int height, int rotatedWidth, int rotatedHeight, boolean rotate) {
        Rect bestNode = new Rect();
        bestNode.score1 = Integer.MAX_VALUE;
        for (int j = 0; j < this.freeRectangles.size; ++j) {
            if (this.freeRectangles.get(j).width >= width && this.freeRectangles.get(j).height >= height) {
                int topSideY = this.freeRectangles.get(j).y + height;
                if (topSideY < bestNode.score1 || topSideY == bestNode.score1 && this.freeRectangles.get(j).x < bestNode.score2) {
                    bestNode.x = this.freeRectangles.get(j).x;
                    bestNode.y = this.freeRectangles.get(j).y;
                    bestNode.width = width;
                    bestNode.height = height;
                    bestNode.score1 = topSideY;
                    bestNode.score2 = this.freeRectangles.get(j).x;
                    bestNode.rotation = 0;
                }
            }
            if (rotate && this.freeRectangles.get(j).width >= rotatedWidth && this.freeRectangles.get(j).height >= rotatedHeight) {
                int topSideY = this.freeRectangles.get(j).y + rotatedHeight;
                if (topSideY < bestNode.score1 || topSideY == bestNode.score1 && this.freeRectangles.get(j).x < bestNode.score2) {
                    bestNode.x = this.freeRectangles.get(j).x;
                    bestNode.y = this.freeRectangles.get(j).y;
                    bestNode.width = rotatedWidth;
                    bestNode.height = rotatedHeight;
                    bestNode.score1 = topSideY;
                    bestNode.score2 = this.freeRectangles.get(j).x;
                    bestNode.rotation = 90;
                }
            }
        }
        return bestNode;
    }

    private Rect findPositionForNewNodeBestShortSideFit(int width, int height, int rotatedWidth, int rotatedHeight, boolean rotate) {
        Rect bestNode = new Rect();
        bestNode.score1 = Integer.MAX_VALUE;
        for (int j = 0; j < this.freeRectangles.size; ++j) {
            int shortSideFit;
            int leftoverVert;
            int leftoverHoriz;
            if (this.freeRectangles.get(j).width >= width && this.freeRectangles.get(j).height >= height) {
                leftoverHoriz = Math.abs(this.freeRectangles.get(j).width - width);
                leftoverVert = Math.abs(this.freeRectangles.get(j).height - height);
                shortSideFit = Math.min(leftoverHoriz, leftoverVert);
                leftoverHoriz = Math.max(leftoverHoriz, leftoverVert);
                if (shortSideFit < bestNode.score1 || shortSideFit == bestNode.score1 && leftoverHoriz < bestNode.score2) {
                    bestNode.x = this.freeRectangles.get(j).x;
                    bestNode.y = this.freeRectangles.get(j).y;
                    bestNode.width = width;
                    bestNode.height = height;
                    bestNode.score1 = shortSideFit;
                    bestNode.score2 = leftoverHoriz;
                    bestNode.rotation = 0;
                }
            }
            if (!rotate || this.freeRectangles.get(j).width < rotatedWidth || this.freeRectangles.get(j).height < rotatedHeight) continue;
            leftoverHoriz = Math.abs(this.freeRectangles.get(j).width - rotatedWidth);
            leftoverVert = Math.abs(this.freeRectangles.get(j).height - rotatedHeight);
            shortSideFit = Math.min(leftoverHoriz, leftoverVert);
            leftoverHoriz = Math.max(leftoverHoriz, leftoverVert);
            if (shortSideFit >= bestNode.score1 && (shortSideFit != bestNode.score1 || leftoverHoriz >= bestNode.score2)) continue;
            bestNode.x = this.freeRectangles.get(j).x;
            bestNode.y = this.freeRectangles.get(j).y;
            bestNode.width = rotatedWidth;
            bestNode.height = rotatedHeight;
            bestNode.score1 = shortSideFit;
            bestNode.score2 = leftoverHoriz;
            bestNode.rotation = 90;
        }
        return bestNode;
    }

    private Rect findPositionForNewNodeBestLongSideFit(int width, int height, int rotatedWidth, int rotatedHeight, boolean rotate) {
        Rect bestNode = new Rect();
        bestNode.score2 = Integer.MAX_VALUE;
        for (int j = 0; j < this.freeRectangles.size; ++j) {
            int shortSideFit;
            int leftoverVert;
            int leftoverHoriz;
            if (this.freeRectangles.get(j).width >= width && this.freeRectangles.get(j).height >= height) {
                leftoverHoriz = Math.abs(this.freeRectangles.get(j).width - width);
                leftoverVert = Math.abs(this.freeRectangles.get(j).height - height);
                shortSideFit = Math.min(leftoverHoriz, leftoverVert);
                leftoverHoriz = Math.max(leftoverHoriz, leftoverVert);
                if (leftoverHoriz < bestNode.score2 || leftoverHoriz == bestNode.score2 && shortSideFit < bestNode.score1) {
                    bestNode.x = this.freeRectangles.get(j).x;
                    bestNode.y = this.freeRectangles.get(j).y;
                    bestNode.width = width;
                    bestNode.height = height;
                    bestNode.score1 = shortSideFit;
                    bestNode.score2 = leftoverHoriz;
                    bestNode.rotation = 0;
                }
            }
            if (!rotate || this.freeRectangles.get(j).width < rotatedWidth || this.freeRectangles.get(j).height < rotatedHeight) continue;
            leftoverHoriz = Math.abs(this.freeRectangles.get(j).width - rotatedWidth);
            leftoverVert = Math.abs(this.freeRectangles.get(j).height - rotatedHeight);
            shortSideFit = Math.min(leftoverHoriz, leftoverVert);
            leftoverHoriz = Math.max(leftoverHoriz, leftoverVert);
            if (leftoverHoriz >= bestNode.score2 && (leftoverHoriz != bestNode.score2 || shortSideFit >= bestNode.score1)) continue;
            bestNode.x = this.freeRectangles.get(j).x;
            bestNode.y = this.freeRectangles.get(j).y;
            bestNode.width = rotatedWidth;
            bestNode.height = rotatedHeight;
            bestNode.score1 = shortSideFit;
            bestNode.score2 = leftoverHoriz;
            bestNode.rotation = 90;
        }
        return bestNode;
    }

    private Rect findPositionForNewNodeBestAreaFit(int width, int height, int rotatedWidth, int rotatedHeight, boolean rotate) {
        Rect bestNode = new Rect();
        bestNode.score1 = Integer.MAX_VALUE;
        for (int j = 0; j < this.freeRectangles.size; ++j) {
            int areaFit = this.freeRectangles.get(j).width * this.freeRectangles.get(j).height - width * height;
            int leftoverHoriz;
            int leftoverVert;
            if (this.freeRectangles.get(j).width >= width && this.freeRectangles.get(j).height >= height) {
                leftoverHoriz = Math.abs(this.freeRectangles.get(j).width - width);
                leftoverVert = Math.abs(this.freeRectangles.get(j).height - height);
                leftoverHoriz = Math.min(leftoverHoriz, leftoverVert);
                if (areaFit < bestNode.score1 || areaFit == bestNode.score1 && leftoverHoriz < bestNode.score2) {
                    bestNode.x = this.freeRectangles.get(j).x;
                    bestNode.y = this.freeRectangles.get(j).y;
                    bestNode.width = width;
                    bestNode.height = height;
                    bestNode.score2 = leftoverHoriz;
                    bestNode.score1 = areaFit;
                    bestNode.rotation = 0;
                }
            }
            if (!rotate || this.freeRectangles.get(j).width < rotatedWidth || this.freeRectangles.get(j).height < rotatedHeight) continue;
            leftoverHoriz = Math.abs(this.freeRectangles.get(j).width - rotatedWidth);
            leftoverVert = Math.abs(this.freeRectangles.get(j).height - rotatedHeight);
            leftoverHoriz = Math.min(leftoverHoriz, leftoverVert);
            if (areaFit >= bestNode.score1 && (areaFit != bestNode.score1 || leftoverHoriz >= bestNode.score2)) continue;
            bestNode.x = this.freeRectangles.get(j).x;
            bestNode.y = this.freeRectangles.get(j).y;
            bestNode.width = rotatedWidth;
            bestNode.height = rotatedHeight;
            bestNode.score2 = leftoverHoriz;
            bestNode.score1 = areaFit;
            bestNode.rotation = 90;
        }
        return bestNode;
    }

    private int commonIntervalLength(int aStart, int aEnd, int bStart, int bEnd) {
        if (aEnd < bStart || bEnd < aStart) {
            return 0;
        }
        return Math.min(aEnd, bEnd) - Math.max(aStart, bStart);
    }

    private int contactPointScoreNode(int x, int y, int width, int height) {
        int score = 0;
        if (x == 0 || x + width == this.binWidth) {
            score += height;
        }
        if (y == 0 || y + height == this.binHeight) {
            score += width;
        }
        Array<Rect> usedRects = this.usedRectangles;
        int usedCount = usedRects.size;
        for (int j = 0; j < usedCount; ++j) {
            Rect usedRect = usedRects.get(j);
            if (usedRect.x == x + width || usedRect.x + usedRect.width == x) {
                score += this.commonIntervalLength(usedRect.y, usedRect.y + usedRect.height, y, y + height);
            }
            if (usedRect.y != y + height && usedRect.y + usedRect.height != y) continue;
            score += this.commonIntervalLength(usedRect.x, usedRect.x + usedRect.width, x, x + width);
        }
        return score;
    }

    private Rect findPositionForNewNodeContactPoint(int width, int height, int rotatedWidth, int rotatedHeight, boolean rotate) {
        Rect bestNode = new Rect();
        bestNode.score1 = -1;
        Array<Rect> freeRects = this.freeRectangles;
        int freeCount = freeRects.size;
        for (int j = 0; j < freeCount; ++j) {
            Rect freeRect = freeRects.get(j);
            if (freeRect.width >= width && freeRect.height >= height) {
                int score = this.contactPointScoreNode(freeRect.x, freeRect.y, width, height);
                if (score > bestNode.score1) {
                    bestNode.x = freeRect.x;
                    bestNode.y = freeRect.y;
                    bestNode.width = width;
                    bestNode.height = height;
                    bestNode.score1 = score;
                    bestNode.rotation = 0;
                }
            }
            if (rotate && freeRect.width >= rotatedWidth && freeRect.height >= rotatedHeight) {
                int score = this.contactPointScoreNode(freeRect.x, freeRect.y, rotatedWidth, rotatedHeight);
                if (score > bestNode.score1) {
                    bestNode.x = freeRect.x;
                    bestNode.y = freeRect.y;
                    bestNode.width = rotatedWidth;
                    bestNode.height = rotatedHeight;
                    bestNode.score1 = score;
                    bestNode.rotation = 90;
                }
            }
        }
        return bestNode;
    }

    boolean splitFreeNode(Rect freeNode, Rect usedNode) {
        if (usedNode.x >= freeNode.x + freeNode.width || usedNode.x + usedNode.width <= freeNode.x || usedNode.y >= freeNode.y + freeNode.height || usedNode.y + usedNode.height <= freeNode.y) {
            return false;
        }
        Rect newNode;
        if (usedNode.x < freeNode.x + freeNode.width && usedNode.x + usedNode.width > freeNode.x) {
            if (usedNode.y > freeNode.y && usedNode.y < freeNode.y + freeNode.height) {
                newNode = new Rect(freeNode);
                newNode.height = usedNode.y - newNode.y;
                this.freeRectangles.add(newNode);
            }
            if (usedNode.y + usedNode.height < freeNode.y + freeNode.height) {
                newNode = new Rect(freeNode);
                newNode.y = usedNode.y + usedNode.height;
                newNode.height = freeNode.y + freeNode.height - (usedNode.y + usedNode.height);
                this.freeRectangles.add(newNode);
            }
        }
        if (usedNode.y < freeNode.y + freeNode.height && usedNode.y + usedNode.height > freeNode.y) {
            if (usedNode.x > freeNode.x && usedNode.x < freeNode.x + freeNode.width) {
                newNode = new Rect(freeNode);
                newNode.width = usedNode.x - newNode.x;
                this.freeRectangles.add(newNode);
            }
            if (usedNode.x + usedNode.width < freeNode.x + freeNode.width) {
                newNode = new Rect(freeNode);
                newNode.x = usedNode.x + usedNode.width;
                newNode.width = freeNode.x + freeNode.width - (usedNode.x + usedNode.width);
                this.freeRectangles.add(newNode);
            }
        }
        return true;
    }

    void pruneFreeList() {
        Object[] freeRects = this.freeRectangles.items;
        int freeCount = this.freeRectangles.size;
        for (int j = 0; j < freeCount; ++j) {
            Rect current = (Rect)freeRects[j];
            for (int k = j + 1; k < freeCount; ++k) {
                Rect other = (Rect)freeRects[k];
                if (this.isContainedIn(current, other)) {
                    this.freeRectangles.removeIndex(j);
                    --j;
                    --freeCount;
                    break;
                }
                if (!this.isContainedIn(other, current)) continue;
                this.freeRectangles.removeIndex(k);
                --k;
                --freeCount;
            }
        }
    }

    private boolean isContainedIn(Rect inner, Rect outer) {
        return inner.x >= outer.x && inner.y >= outer.y && inner.x + inner.width <= outer.x + outer.width && inner.y + inner.height <= outer.y + outer.height;
    }
}

