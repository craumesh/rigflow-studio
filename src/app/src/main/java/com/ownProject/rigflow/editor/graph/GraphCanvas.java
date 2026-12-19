package com.ownProject.rigflow.editor.graph;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.dopesheet.DopesheetKeyCanvas;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.viewport.LineRenderer;

public class GraphCanvas extends Widget {
    private static final Color SELECTED_HANDLE_LINE_COLOR = new Color(UiTheme.OBSIDIAN.textSecondary);
    private static final Color UNSELECTED_KEY_COLOR = new Color(UiTheme.OBSIDIAN.graph.unselectedKey);
    private static final Color GRID_COLOR = new Color(UiTheme.OBSIDIAN.graph.gridLine);
    private static final Color MAJOR_GRID_COLOR = new Color(UiTheme.OBSIDIAN.graph.majorGridLine);
    private static final Color BORDER_COLOR = new Color(UiTheme.OBSIDIAN.graph.border);
    private static final Color LABEL_COLOR = new Color(UiTheme.OBSIDIAN.graph.axisLabel);
    private static final Color RANGE_FILL_COLOR = new Color(UiTheme.OBSIDIAN.graph.rangeFill);
    private Drawable bgGraphDrawable;
    private Drawable graphHandleArrowDownDrawable;
    private Drawable graphHandleArrowUpDrawable;
    private Drawable graphHandleDisabledDrawable;
    private Drawable graphHandleOverDrawable;
    private Drawable graphHandleUpDrawable;
    private Drawable whiteDrawable;
    Array<AnimationKey> selectedKeys = new Array<>();
    float firstHandleX;
    float firstHandleY;
    float secondHandleX;
    float secondHandleY;
    float[] dragStartCurve = new float[4];
    AnimationKey firstHandleKey;
    AnimationKey secondHandleKey;
    AnimationKey hoverKey;
    AnimationKey dragKey;
    int hoverHandle = -1;
    int dragHandle;
    float dragX;
    float dragY;
    float dragOffsetX;
    float dragOffsetY;
    public float zoomDelay;
    private float autoScrollDelay;
    private float autoScrollTime;
    private float graphWidth;
    private float graphHeight;
    private float viewMin = -999.0f;
    private float viewMax;
    private float viewRange;
    private float curveMin;
    private float curveMax;
    private float topPadding = 15.0f;
    float bottomPadding = 15.0f;
    private float rightPadding = 15.0f;
    float bottomInset = 0.0f;
    float leftPadding = EditorGlobals.scaleCeil(44.0f);

    public GraphCanvas() {
        this.bgGraphDrawable = EditorGlobals.skin.getDrawable("bg-graph");
        this.graphHandleArrowDownDrawable = EditorGlobals.skin.getDrawable("graphHandle-arrowDown");
        this.graphHandleArrowUpDrawable = EditorGlobals.skin.getDrawable("graphHandle-arrowUp");
        this.graphHandleDisabledDrawable = EditorGlobals.skin.getDrawable("graphHandle-disabled");
        this.graphHandleOverDrawable = EditorGlobals.skin.getDrawable("graphHandle-over");
        this.graphHandleUpDrawable = EditorGlobals.skin.getDrawable("graphHandle-up");
        this.whiteDrawable = EditorGlobals.skin.getDrawable("white");
        this.addListener(new InputListener() {
            @Override
            public boolean mouseMoved(InputEvent inputEvent, float x, float y) {
                hoverKey = null;
                float closestDistance = Integer.MAX_VALUE;
                float graphX = x - leftPadding;
                float graphY = y - (bottomPadding + bottomInset);
                float distance = EditorGlobals.tempVec2(firstHandleX, firstHandleY).dst(graphX, graphY);
                if (distance < 16.0f && firstHandleKey != null) {
                    hoverHandle = 0;
                    hoverKey = firstHandleKey;
                    closestDistance = distance;
                }
                distance = EditorGlobals.tempVec2(secondHandleX, secondHandleY).dst(graphX, graphY);
                if (distance < 16.0f && secondHandleKey != null && distance < closestDistance) {
                    hoverHandle = 1;
                    hoverKey = secondHandleKey;
                }
                return true;
            }

            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                if (hoverKey == null) {
                    return false;
                }
                UndoManager.beginGroup();
                dragKey = hoverKey;
                dragHandle = hoverHandle;
                dragOffsetX = (dragHandle == 0 ? firstHandleX : secondHandleX) - x + leftPadding;
                dragOffsetY = (dragHandle == 0 ? firstHandleY : secondHandleY) - y + bottomInset + bottomPadding;
                this.touchDragged(inputEvent, x, y, pointer);
                dragKey.getCurve(dragStartCurve);
                return true;
            }

            @Override
            public void touchDragged(InputEvent inputEvent, float x, float y, int pointer) {
                if (dragKey == null) {
                    return;
                }
                dragX = x - leftPadding + dragOffsetX;
                dragY = y - bottomInset + dragOffsetY - bottomPadding;
            }

            @Override
            public void touchUp(InputEvent inputEvent, float x, float y, int pointer, int button) {
                if (dragKey != null) {
                    onDragEnd();
                }
                dragKey = null;
                this.mouseMoved(inputEvent, x, y);
            }
        });
    }

    protected void onDragEnd() {
    }

    @Override
    public void draw(Batch gdxBatch, float delta) {
        super.draw(gdxBatch, delta);
        LineRenderer lineRenderer = (LineRenderer)gdxBatch;
        this.bgGraphDrawable.draw(lineRenderer, this.getX(), this.getY(), this.getWidth(), this.getHeight());
        if (this.selectedKeys.isEmpty()) {
            return;
        }
        float frameDelta = EditorGlobals.editor.frameDelta;
        float playhead = -1.0f;
        float segmentStart = -1.0f;
        float segmentEnd = -1.0f;
        for (int j = 0; j < this.selectedKeys.size; ++j) {
            AnimationKey key = this.selectedKeys.get(j);
            AnimationKey nextKey = null;
            for (int k = 0; k < key.timeline.keys.size; ++k) {
                AnimationKey candidateKey = key.timeline.keys.get(k);
                if (candidateKey.time > key.time) {
                    nextKey = candidateKey;
                    break;
                }
            }
            if (nextKey == null || segmentStart != -1.0f && key.time != segmentStart || segmentEnd != -1.0f && nextKey.time != segmentEnd) {
                playhead = -1.0f;
                break;
            }
            if (segmentStart != -1.0f) continue;
            segmentStart = key.time;
            segmentEnd = nextKey.time;
            playhead = (EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame - key.time) / (nextKey.time - key.time);
            if (!(playhead < 0.0f) && !(playhead > 1.0f)) continue;
            playhead = -1.0f;
        }
        boolean isAboveRange = false;
        boolean isBelowRange = false;
        if (this.dragKey != null) {
            this.zoomDelay = 0.9f;
            float viewMinY = this.viewMin / this.viewRange * this.graphHeight;
            float viewMaxY = this.viewMax / this.viewRange * this.graphHeight;
            float dragValueY = this.dragY + viewMinY;
            int handleIndex = this.dragHandle == 0 ? 0 : 2;
            for (AnimationKey selectedKey : this.selectedKeys) {
                UndoManager.record(selectedKey);
                selectedKey.curveType = this.dragKey.curveType;
                float curveX = MathUtils.clamp(this.dragX / this.graphWidth, 0.0f, 1.0f);
                float curveY = MathUtils.clamp(dragValueY * this.viewRange / this.graphHeight, this.viewMin, this.viewMax);
                if (handleIndex == 0) {
                    selectedKey.cx1 = curveX;
                    selectedKey.cy1 = curveY;
                } else {
                    selectedKey.cx2 = curveX;
                    selectedKey.cy2 = curveY;
                }
                EditorGlobals.editor.updateSkeleton(selectedKey.timeline.timelineGroup.animation.skeleton);
                if (!EditorGlobals.ui.graphControlsPanel.matchButton.isChecked()) {
                    break;
                }
            }
            if (this.autoScrollDelay < 0.0f) {
                this.autoScrollTime = Math.min(this.autoScrollTime + frameDelta, 2.0f);
            }
            float scrollSpeed = Interpolation.pow2In.apply(0.3f, 6.0f, this.autoScrollTime / 2.0f) * frameDelta;
            if (dragValueY < viewMinY) {
                isBelowRange = true;
                if (this.autoScrollDelay < 0.0f) {
                    this.viewMin -= scrollSpeed;
                }
            } else if (dragValueY > viewMaxY) {
                isAboveRange = true;
                if (this.autoScrollDelay < 0.0f) {
                    this.viewMax += scrollSpeed;
                }
            }
            if (!isAboveRange && !isBelowRange) {
                this.autoScrollDelay = 0.8f;
                this.autoScrollTime = 0.0f;
            } else {
                this.autoScrollDelay -= frameDelta;
                Gdx.graphics.requestRendering();
            }
        }
        lineRenderer.end();
        ShapeRenderer shapes = EditorGlobals.viewport.shapeRenderer;
        SpriteBatch spriteBatch = (SpriteBatch)lineRenderer;
        shapes.setTransformMatrix(spriteBatch.getTransformMatrix());
        shapes.translate(0.375f, 0.375f, 0.0f);
        shapes.setProjectionMatrix(spriteBatch.getProjectionMatrix());
        if (!this.clipBegin(this.getX(), this.getY() + this.bottomInset + 1.0f, this.getWidth(), this.getHeight() - this.bottomInset - 1.0f)) {
            lineRenderer.begin();
            return;
        }
        this.graphWidth = this.getWidth() - this.leftPadding - this.rightPadding - 2.0f;
        this.graphHeight = this.getHeight() - this.bottomPadding - this.topPadding - this.bottomInset - 1.0f;
        float originX = this.getX() + 1.0f + this.leftPadding;
        float originY = this.getY() + this.bottomPadding + this.bottomInset;
        shapes.translate(originX, originY, 0.0f);
        this.curveMin = 0.0f;
        this.curveMax = 1.0f;
        int keyCount = this.selectedKeys.size;
        for (int k = 0; k < keyCount; ++k) {
            AnimationKey curveKey = this.selectedKeys.get(k);
            if (curveKey.curveType != CurveType.curve) continue;
            float cy1 = curveKey.cy1;
            float cy2 = curveKey.cy2;
            this.curveMin = Math.min(this.curveMin, Math.min(cy1, cy2));
            this.curveMax = Math.max(this.curveMax, Math.max(cy1, cy2));
        }
        if (this.viewMin == -999.0f) {
            this.viewMin = this.curveMin;
            this.viewMax = this.curveMax;
        } else {
            float zoomSpeed = 7.6f;
            if (this.viewMax - this.viewMin > this.curveMax - this.curveMin) {
                if (EditorGlobals.isEqual(this.viewMin, this.curveMin, 0.001f)) {
                    this.viewMin = this.curveMin;
                }
                if (EditorGlobals.isEqual(this.viewMax, this.curveMax, 0.001f)) {
                    this.viewMax = this.curveMax;
                }
                this.zoomDelay -= frameDelta;
                zoomSpeed = this.zoomDelay > 0.0f ? 0.0f : 7.6f;
                Gdx.graphics.requestRendering();
            } else {
                this.zoomDelay = 0.9f;
            }
            float zoomDelta = (this.curveMin - this.viewMin) * frameDelta * zoomSpeed;
            this.viewMin += Math.min(0.07f / frameDelta * zoomSpeed, Math.abs(zoomDelta)) * Math.signum(zoomDelta);
            zoomDelta = (this.curveMax - this.viewMax) * frameDelta * zoomSpeed;
            this.viewMax += Math.min(0.07f / frameDelta * zoomSpeed, Math.abs(zoomDelta)) * Math.signum(zoomDelta);
        }
        this.viewRange = this.viewMax - this.viewMin;
        float zeroY = (0.0f - this.viewMin) / this.viewRange * this.graphHeight;
        float oneY = (1.0f - this.viewMin) / this.viewRange * this.graphHeight;
        shapes.setColor(RANGE_FILL_COLOR);
        shapes.begin(ShapeType.Filled);
        shapes.rect(0.0f, zeroY, this.graphWidth, oneY - zeroY);
        shapes.end();
        shapes.setColor(GRID_COLOR);
        shapes.begin(ShapeType.Line);
        float columnCount = Math.min(EditorGlobals.floorSnap(this.graphWidth / 15.0f), 13.0f);
        float columnWidth = (this.graphWidth + 2.0f) / columnCount;
        for (float lineX = 0.0f; lineX <= this.graphWidth; lineX += columnWidth) {
            shapes.line((int)lineX, -this.bottomPadding, (int)lineX, this.graphHeight + this.topPadding);
        }
        float rowCount = Math.min(EditorGlobals.floorSnap((oneY - zeroY) / 20.0f), 10.0f);
        rowCount += rowCount % 2.0f;
        float gridStep = (oneY - zeroY) / rowCount;
        if (rowCount == 0.0f) {
            gridStep = 20.0f;
        }
        for (float lineY = zeroY + gridStep; lineY < oneY - gridStep / 2.0f; lineY += gridStep) {
            shapes.line(-this.leftPadding, (int)lineY, this.graphWidth + this.rightPadding, (int)lineY);
        }
        for (float lineY = zeroY - gridStep; lineY > -this.bottomPadding; lineY -= gridStep) {
            shapes.line(-this.leftPadding, (int)lineY, this.graphWidth + this.rightPadding, (int)lineY);
        }
        for (float lineY = oneY + gridStep; lineY < this.graphHeight + this.topPadding; lineY += gridStep) {
            shapes.line(-this.leftPadding, (int)lineY, this.graphWidth + this.rightPadding, (int)lineY);
        }
        shapes.setColor(MAJOR_GRID_COLOR);
        shapes.line(-this.leftPadding, zeroY, this.graphWidth + this.rightPadding, zeroY);
        shapes.line(-this.leftPadding, oneY, this.graphWidth + this.rightPadding, oneY);
        shapes.setColor(BORDER_COLOR);
        shapes.line(0.0f, -(this.bottomPadding + this.bottomInset), 0.0f, this.graphHeight + this.bottomInset + this.topPadding);
        shapes.line(this.graphWidth + 1.0f, -(this.bottomPadding + this.bottomInset), this.graphWidth + 1.0f, this.graphHeight + this.bottomInset + this.topPadding);
        if (playhead != -1.0f) {
            shapes.setColor(UiTheme.current().dopesheet.playheadNeedle);
            shapes.line((int)(this.graphWidth * playhead), -this.bottomPadding, (int)(this.graphWidth * playhead), this.graphHeight + this.topPadding);
        }
        shapes.end();
        float leftX = originX;
        float rightX = originX + this.graphWidth;
        lineRenderer.begin();
        lineRenderer.setColor(MAJOR_GRID_COLOR);
        lineRenderer.drawLine(leftX, originY + zeroY, rightX, originY + oneY, 1.5f, true);
        if (this.dragKey != null) {
            float dragCx1 = originX + this.dragStartCurve[0] * this.graphWidth;
            float dragCy1 = this.dragStartCurve[1];
            float dragCx2 = originX + this.dragStartCurve[2] * this.graphWidth;
            float dragCy2 = this.dragStartCurve[3];
            dragCy1 = originY + (dragCy1 - this.viewMin) / this.viewRange * this.graphHeight;
            dragCy2 = originY + (dragCy2 - this.viewMin) / this.viewRange * this.graphHeight;
            float dragStartY = originY + (0.0f - this.viewMin) / this.viewRange * this.graphHeight;
            float dragEndY = originY + (1.0f - this.viewMin) / this.viewRange * this.graphHeight;
            lineRenderer.setColor(UiTheme.current().textDisabled);
            lineRenderer.drawLine(leftX, dragStartY, dragCx1, dragCy1, 2.5f, false);
            lineRenderer.drawLine(rightX + 1.0f, dragEndY, dragCx2, dragCy2, 2.5f, false);
            lineRenderer.drawCurve(leftX, dragStartY, dragCx1, dragCy1, dragCx2, dragCy2, rightX, dragEndY, 32, 2.5f);
            lineRenderer.setColor(Color.WHITE);
            this.graphHandleDisabledDrawable.draw(lineRenderer, dragCx1 - 3.0f, dragCy1 - 3.0f, 7.0f, 7.0f);
            this.graphHandleDisabledDrawable.draw(lineRenderer, dragCx2 - 3.0f, dragCy2 - 3.0f, 7.0f, 7.0f);
        }
        this.firstHandleKey = null;
        this.secondHandleKey = null;
        for (int keyIndex = this.selectedKeys.size - 1; keyIndex >= 0; --keyIndex) {
            AnimationKey selectedKey = this.selectedKeys.get(keyIndex);
            float keyStartY = originY + (0.0f - this.viewMin) / this.viewRange * this.graphHeight;
            float keyEndY = originY + (1.0f - this.viewMin) / this.viewRange * this.graphHeight;
            Color keyColor = keyIndex != 0 ? UNSELECTED_KEY_COLOR : EditorGlobals.ui.dopesheet.dopesheet.keyCanvas.keyTypeColors[DopesheetKeyCanvas.getTimelineTypeIndex(selectedKey.timeline)];
            if (selectedKey.curveType == CurveType.linear) {
                lineRenderer.setColor(keyColor);
                this.whiteDrawable.draw(lineRenderer, leftX - 3.0f, keyStartY - 2.0f, 5.0f, 5.0f);
                this.whiteDrawable.draw(lineRenderer, rightX - 2.0f, keyEndY - 2.0f, 5.0f, 5.0f);
                lineRenderer.setColor(keyColor);
                lineRenderer.drawLine(leftX, keyStartY, rightX, keyEndY, 3.0f, false);
                continue;
            }
            if (selectedKey.curveType == CurveType.stepped) {
                lineRenderer.setColor(keyColor);
                this.whiteDrawable.draw(lineRenderer, leftX - 2.0f, keyStartY - 2.0f, 5.0f, 5.0f);
                this.whiteDrawable.draw(lineRenderer, rightX - 1.0f, keyEndY - 2.0f, 5.0f, 5.0f);
                lineRenderer.setColor(keyColor);
                lineRenderer.drawLine(leftX, keyStartY, rightX + 1.0f, keyStartY, 3.0f, false);
                lineRenderer.drawLine(rightX + 1.0f, keyStartY, rightX + 1.0f, keyEndY, 3.0f, false);
                continue;
            }
            if (selectedKey.curveType != CurveType.curve) continue;
            float cx1 = originX + selectedKey.cx1 * this.graphWidth;
            float cy1 = selectedKey.cy1;
            float cx2 = originX + selectedKey.cx2 * this.graphWidth;
            float cy2 = selectedKey.cy2;
            cy1 = originY + (cy1 - this.viewMin) / this.viewRange * this.graphHeight;
            cy2 = originY + (cy2 - this.viewMin) / this.viewRange * this.graphHeight;
            if (keyIndex == 0) {
                this.firstHandleKey = selectedKey;
                this.firstHandleX = cx1 - originX;
                this.firstHandleY = cy1 - originY;
                this.secondHandleKey = selectedKey;
                this.secondHandleX = cx2 - originX;
                this.secondHandleY = cy2 - originY;
            }
            lineRenderer.setColor(keyIndex != 0 ? UiTheme.current().textMuted : SELECTED_HANDLE_LINE_COLOR);
            lineRenderer.drawLine(leftX, keyStartY, cx1, cy1, 3.0f, false);
            lineRenderer.drawLine(rightX + 1.0f, keyEndY, cx2, cy2, 3.0f, false);
            lineRenderer.setColor(keyColor);
            this.whiteDrawable.draw(lineRenderer, leftX - 3.0f, keyStartY - 2.0f, 5.0f, 5.0f);
            this.whiteDrawable.draw(lineRenderer, rightX - 2.0f, keyEndY - 2.0f, 5.0f, 5.0f);
            lineRenderer.setColor(keyColor);
            lineRenderer.drawCurve(leftX, keyStartY, cx1, cy1, cx2, cy2, rightX, keyEndY, 32, 3.0f);
            float handleOffset = 0.0f;
            Drawable firstHandle;
            if (keyIndex != 0) {
                firstHandle = this.graphHandleDisabledDrawable;
            } else if (isAboveRange && this.dragHandle == 0) {
                firstHandle = this.graphHandleArrowUpDrawable;
                handleOffset = 4.0f;
            } else if (isBelowRange && this.dragHandle == 0) {
                firstHandle = this.graphHandleArrowDownDrawable;
                handleOffset = -4.0f;
            } else {
                firstHandle = this.hoverKey != null && this.hoverHandle == 0 ? this.graphHandleOverDrawable : this.graphHandleUpDrawable;
            }
            lineRenderer.setColor(Color.WHITE);
            firstHandle.draw(lineRenderer, Math.round(cx1 - ((int)(firstHandle.getMinWidth() / 2.0f))), Math.round(cy1 - ((int)(firstHandle.getMinHeight() / 2.0f)) + handleOffset), firstHandle.getMinWidth(), firstHandle.getMinHeight());
            handleOffset = 0.0f;
            Drawable secondHandle;
            if (keyIndex != 0) {
                secondHandle = this.graphHandleDisabledDrawable;
            } else if (isAboveRange && this.dragHandle == 1) {
                secondHandle = this.graphHandleArrowUpDrawable;
                handleOffset = 4.0f;
            } else if (isBelowRange && this.dragHandle == 1) {
                secondHandle = this.graphHandleArrowDownDrawable;
                handleOffset = -4.0f;
            } else {
                secondHandle = this.hoverKey != null && this.hoverHandle == 1 ? this.graphHandleOverDrawable : this.graphHandleUpDrawable;
            }
            secondHandle.draw(lineRenderer, Math.round(cx2 - ((int)(secondHandle.getMinWidth() / 2.0f))), Math.round(cy2 - ((int)(secondHandle.getMinHeight() / 2.0f)) + handleOffset), secondHandle.getMinWidth(), secondHandle.getMinHeight());
        }
        float labelOriginY = this.getY() + 8.0f;
        int labelRows = (int)EditorGlobals.floorSnap((oneY - gridStep / 2.0f - zeroY) / gridStep);
        if (labelRows > 2) {
            gridStep *= 2.0f;
        }
        float percentStep = gridStep / (oneY - zeroY) * 100.0f;
        EditorGlobals.defaultFont.setColor(LABEL_COLOR);
        float percent = percentStep;
        float labelX = this.getX();
        float labelY = zeroY + gridStep;
        float labelWidth = this.leftPadding - 5.0f;
        while (labelY < oneY - gridStep / 2.0f) {
            EditorGlobals.defaultFont.draw(lineRenderer, Math.round(percent) + "%", labelX, ((int)labelY) + this.bottomPadding + this.bottomInset + labelOriginY, labelWidth, Align.right, false);
            labelY += gridStep;
            percent += percentStep;
        }
        percent = -percentStep;
        labelY = zeroY - gridStep;
        while (labelY > -this.bottomPadding + 5.0f) {
            EditorGlobals.defaultFont.draw(lineRenderer, Math.round(percent) + "%", labelX, ((int)labelY) + this.bottomPadding + this.bottomInset + labelOriginY, labelWidth, Align.right, false);
            labelY -= gridStep;
            percent -= percentStep;
        }
        percent = percentStep + 100.0f;
        labelY = oneY + gridStep;
        while (labelY < this.graphHeight + this.topPadding - 4.0f) {
            EditorGlobals.defaultFont.draw(lineRenderer, Math.round(percent) + "%", labelX, ((int)labelY) + this.bottomPadding + this.bottomInset + labelOriginY, labelWidth, Align.right, false);
            labelY += gridStep;
            percent += percentStep;
        }
        EditorGlobals.defaultFont.draw(lineRenderer, "0%", labelX, this.bottomPadding + this.bottomInset + zeroY + labelOriginY, labelWidth, Align.right, false);
        EditorGlobals.defaultFont.draw(lineRenderer, "100%", labelX, this.bottomPadding + this.bottomInset + oneY + labelOriginY, labelWidth, Align.right, false);
        this.clipEnd();
    }
}

