package com.ownProject.rigflow.editor.dopesheet;

import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKey;

final class DopesheetSelectionBox {
    float startTime = -1.0f;
    float startY;
    float endTime;
    float endY;
    float canvasHeight;
    float boxLeft;
    float boxRight;
    float boxBottom;
    float boxTop;
    boolean hasNewSelection;
    final Array<AnimationKey> keys = new Array<>();
    final Array<AnimationKey> originalKeys = new Array<>();
    float originalStartTime;
    float originalEndTime;
    final DopesheetKeyCanvas keyCanvas;

    DopesheetSelectionBox(DopesheetKeyCanvas canvas) {
        this.keyCanvas = canvas;
    }

    public void updateSelectionBox(float x, float y) {
        float itemHeight = EditorGlobals.advancedPrefs.dopesheetItemHeight;
        y = Math.max(y, 1.0f);
        this.endTime = Math.max(x - this.keyCanvas.dopesheetTimeline.frameOffsetX - this.keyCanvas.dopesheetTimeline.scrollX, 0.0f) / this.keyCanvas.dopesheetTimeline.frameWidth;
        if (!EditorGlobals.isShiftDown() || EditorGlobals.isCtrlDown()) {
            this.endTime = Math.round(this.endTime);
        }
        this.endY = y - itemHeight - (y - this.keyCanvas.getHeight() + 1.0f) % itemHeight;
        if (this.endY > this.startY) {
            this.endY += itemHeight;
        } else if (Math.abs(this.endY - this.startY) < 1.0E-5f) {
            this.endY = this.startY + itemHeight;
        }
        float boxBottom = Math.round(this.startY + this.keyCanvas.getY());
        float boxTop = Math.round(boxBottom + this.endY - this.startY);
        if (boxBottom > boxTop) {
            float swap = boxTop;
            boxTop = boxBottom;
            boxBottom = swap;
        }
        if (this.endY > this.startY) {
            boxBottom -= itemHeight;
        }
        if (boxTop > this.keyCanvas.getHeight() - 1.0f) {
            boxTop = this.keyCanvas.getHeight() - 1.0f;
        }
        if (Math.abs(boxBottom - boxTop) < 1.0E-5f) {
            boxBottom -= itemHeight;
        }
        if (!this.keyCanvas.dopesheet.scrollPane.isScrollY()) {
            boxBottom -= 1.0f;
            boxTop -= 1.0f;
        }
        float minTime;
        float maxTime;
        if (this.startTime > this.endTime) {
            minTime = this.endTime;
            maxTime = this.startTime;
        } else {
            minTime = this.startTime;
            maxTime = this.endTime;
        }
        this.originalStartTime = this.startTime;
        this.originalEndTime = this.endTime;
        this.originalKeys.clear();
        this.keys.clear();
        boolean selectionChanged = false;
        int selectedCountBefore = this.keyCanvas.selectedKeys.size;
        int keyCount = this.keyCanvas.visibleKeys.size;
        for (int j = 0; j < keyCount; ++j) {
            AnimationKey key = this.keyCanvas.visibleKeys.get(j);
            if (!(key.time >= minTime) || !(key.time <= maxTime) || !(key.canvasY >= boxBottom) || !(key.canvasY < boxTop)) continue;
            if (key.isSummaryKey()) {
                if (key.childKeys.isEmpty()) continue;
                this.keyCanvas.selectedGroupKeys.add(new SelectedGroupKey(key));
                for (AnimationKey linkedKey : key.childKeys) {
                    if (!this.keyCanvas.dopesheet.itemList.timelineGroups.contains(linkedKey.timelineGroupModel, true)) continue;
                    if (this.keyCanvas.selectKey(linkedKey)) {
                        selectionChanged = true;
                    }
                    if (this.keys.contains(linkedKey, true)) continue;
                    this.keys.add(linkedKey);
                    this.originalKeys.add(new AnimationKey(linkedKey, linkedKey.timelineGroupModel, linkedKey.timeline));
                }
                continue;
            }
            if (this.keyCanvas.selectKey(key)) {
                selectionChanged = true;
            }
            if (this.keys.contains(key, true)) continue;
            this.keys.add(key);
            this.originalKeys.add(new AnimationKey(key, key.timelineGroupModel, key.timeline));
        }
        this.hasNewSelection = this.keyCanvas.selectedKeys.size > selectedCountBefore;
        if (selectionChanged) {
            this.keyCanvas.syncItemListSelection();
        }
    }
}

