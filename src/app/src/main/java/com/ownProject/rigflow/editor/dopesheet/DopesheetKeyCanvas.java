package com.ownProject.rigflow.editor.dopesheet;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Widget;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.OrderedSet;
import com.badlogic.gdx.utils.OrderedSet.OrderedSetIterator;
import com.ownProject.rigflow.editor.app.DiagnosticContext;
import com.ownProject.rigflow.editor.app.EditorCursor;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.graph.GraphControlsPanel;
import com.ownProject.rigflow.editor.model.AnimationKey;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.EventKey;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.ModelComparator;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
import com.ownProject.rigflow.editor.runtime.animation.BoneTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CurveTimeline;
import com.ownProject.rigflow.editor.runtime.animation.CurveType;
import com.ownProject.rigflow.editor.runtime.animation.DeformTimeline;
import com.ownProject.rigflow.editor.runtime.animation.DrawOrderTimeline;
import com.ownProject.rigflow.editor.runtime.animation.EventTimeline;
import com.ownProject.rigflow.editor.runtime.animation.IkConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintMixTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintPositionTimeline;
import com.ownProject.rigflow.editor.runtime.animation.PathConstraintSpacingTimeline;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.animation.SlotTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TransformConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;
import com.ownProject.rigflow.editor.utils.UnstableOrderedMap;
import java.util.Iterator;

public final class DopesheetKeyCanvas extends Widget {
    private static final Color keyOutlineColor = new Color(UiTheme.OBSIDIAN.dopesheet.keyOutline);
    private static final Color keySelectedColor = new Color(UiTheme.OBSIDIAN.dopesheet.playheadNeedle);
    private static final Color selectedCurveColor = new Color(UiTheme.OBSIDIAN.dopesheet.selectedCurve.r, UiTheme.OBSIDIAN.dopesheet.selectedCurve.g, UiTheme.OBSIDIAN.dopesheet.selectedCurve.b, 0.90f);
    private static final Color curveColor = new Color(UiTheme.OBSIDIAN.dopesheet.curve);
    static final Color selectionFillColor = new Color(UiTheme.OBSIDIAN.dopesheet.selectionFill);
    static final Color selectionBorderColor = new Color(UiTheme.OBSIDIAN.dopesheet.selectionBorder);
    public static final Color durationLineColor = new Color(UiTheme.OBSIDIAN.dopesheet.durationLine);
    public Dopesheet dopesheet;
    DopesheetTimeline dopesheetTimeline;
    private Drawable keyDrawable;
    private Drawable keySmallDrawable;
    private Drawable keySelectedDrawable;
    private Drawable keySmallSelectedDrawable;
    private Drawable linearLineDrawable;
    private Drawable dopesheetKeyLineDrawable;
    private Drawable dopesheetKeyLineDashedDrawable;
    private final Drawable[] keyTypeDrawables = new Drawable[14];
    private final Drawable emptyAttachmentDrawable;
    public final Color[] keyTypeColors = new Color[14];
    private Drawable mixedKeyDrawable;
    private Drawable dopesheetFadeDrawable;
    private Drawable scrollpaneVertFadeDarkDrawable;
    final Array<AnimationKey> visibleKeys = new Array<>();
    public UnstableOrderedSet<AnimationKey> selectedKeys = new UnstableOrderedSet<>();
    public UnstableOrderedSet<AnimationKey> selectedKeysSwap = new UnstableOrderedSet<>();
    final UnstableOrderedSet<SelectedGroupKey> selectedGroupKeys = new UnstableOrderedSet<>();
    final UnstableOrderedSet<AnimationKey> boxStartSelection = new UnstableOrderedSet<>();
    final UnstableOrderedSet<SelectedGroupKey> boxStartGroupSelection = new UnstableOrderedSet<>();
    AnimationKey hoveredKey;
    final Array<AnimationKey> draggedKeys = new Array<>();
    final Array<AnimationKey> offsetKeys = new Array<>();
    final FloatArray offsetCurves = new FloatArray();
    float offsetFrame;
    float dragFrame;
    DopesheetSelectionBox activeSelectionBox;
    DopesheetSelectionBox resizeEndBox;
    DopesheetSelectionBox resizeStartBox;
    public final Array<DopesheetSelectionBox> selectionBoxes = new Array<>();
    boolean isOverSelectionBox;
    boolean isResizingEnd;
    boolean isResizingStart;
    float pressX;
    float pressY;
    boolean isClickPending;
    boolean hasMovedKeys;
    float dragStartFrame;
    float dragCurrentFrame = Integer.MIN_VALUE;
    UnstableOrderedSet<TimelineModel> touchedTimelines = new UnstableOrderedSet<>();
    boolean shiftEnabledByAlt;
    boolean offsetEnabledByAlt;
    public boolean isOffsetting;
    public boolean isDragCancelled;
    public boolean isShifting;
    float offsetRangeStart;
    float offsetRangeEnd;
    Array<AnimationKey> offsetWrapKeys = new Array<>();

    public DopesheetKeyCanvas(Dopesheet dopesheet) {
        this.dopesheet = dopesheet;
        this.dopesheetTimeline = dopesheet.timeline;
        this.dopesheetFadeDrawable = EditorGlobals.skin.getDrawable("dopesheet-fade");
        this.scrollpaneVertFadeDarkDrawable = EditorGlobals.skin.getDrawable("scrollpane-vert-fadeDark");
        this.keyDrawable = EditorGlobals.skin.newDrawable("dopesheet-key", keyOutlineColor);
        this.keySmallDrawable = EditorGlobals.skin.newDrawable("dopesheet-keySmall", keyOutlineColor);
        this.keySelectedDrawable = EditorGlobals.skin.newDrawable("dopesheet-key", keySelectedColor);
        this.keySmallSelectedDrawable = EditorGlobals.skin.newDrawable("dopesheet-key", keySelectedColor);
        this.mixedKeyDrawable = EditorGlobals.skin.getDrawable("white");
        this.dopesheetKeyLineDrawable = EditorGlobals.skin.getDrawable("dopesheet-keyLine");
        this.linearLineDrawable = EditorGlobals.skin.getDrawable("white");
        this.dopesheetKeyLineDashedDrawable = EditorGlobals.skin.getTiledDrawable("dopesheet-keyLineDashed");
        this.keyTypeColors[2] = new Color(0xF43F5EFF);
        this.keyTypeColors[0] = new Color(0x22C55EFF);
        this.keyTypeColors[1] = new Color(0x38BDF8FF);
        this.keyTypeColors[3] = new Color(0xF59E0BFF);
        this.keyTypeColors[4] = new Color(0x94A3B8FF);
        this.keyTypeColors[5] = new Color(0xEC4899FF);
        this.keyTypeColors[9] = new Color(0xA855F7FF);
        this.keyTypeColors[10] = new Color(0x60A5FAFF);
        this.keyTypeColors[11] = new Color(0x2DD4BFFF);
        this.keyTypeColors[12] = new Color(0xF97316FF);
        this.keyTypeColors[13] = TransformConstraintModel.defaultColor;
        this.keyTypeColors[6] = new Color(0xFB923CFF);
        this.keyTypeColors[7] = new Color(0xFB923CFF);
        this.keyTypeColors[8] = new Color(0xFB923CFF);
        int colorCount = this.keyTypeColors.length;
        for (int j = 0; j < colorCount; ++j) {
            this.keyTypeDrawables[j] = EditorGlobals.skin.newDrawable("white", this.keyTypeColors[j]);
        }
        this.emptyAttachmentDrawable = EditorGlobals.skin.newDrawable("white", UiTheme.OBSIDIAN.dopesheet.emptyAttachment);
        this.addListener(new InputListener() {
            private UnstableOrderedMap<TimelineGroupModel, DopesheetGroupKeysBackup> groupBackups = new UnstableOrderedMap<>();
            private long lastClickTime;
            private AnimationKey lastClickedKey;
            private float pressedKeyTime;

            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                if (button != 0) {
                    return false;
                }
                EditorGlobals.editor.viewportFocused = false;
                EditorGlobals.editor.dopesheetFocused = true;
                EditorGlobals.editor.treeFocused = false;
                isShifting = false;
                shiftEnabledByAlt = false;
                isOffsetting = false;
                offsetEnabledByAlt = false;
                pruneInvalidSelection();
                boolean isPlaying = EditorGlobals.editor.isPlayingAnimation();
                boolean shiftDown = EditorGlobals.isShiftDown();
                boolean ctrlDown = EditorGlobals.isCtrlDown();
                boolean altJustPressed = EditorGlobals.isAltDown();
                boolean isToggleSelect = ctrlDown && !shiftDown && !altJustPressed;
                long now = System.currentTimeMillis();
                if (DopesheetKeyCanvas.this.hoveredKey != null && !isToggleSelect && this.lastClickedKey != null && EditorGlobals.advancedPrefs.doubleClick && now - this.lastClickTime < 400L && this.lastClickedKey.time == DopesheetKeyCanvas.this.hoveredKey.time && this.lastClickedKey.timelineGroupModel == DopesheetKeyCanvas.this.hoveredKey.timelineGroupModel && this.lastClickedKey.timeline == DopesheetKeyCanvas.this.hoveredKey.timeline) {
                    AnimationKey clickedKey = DopesheetKeyCanvas.this.hoveredKey;
                    clearSelection();
                    if (clickedKey.isSummaryKey()) {
                        Array<AnimationKey> childKeys = clickedKey.childKeys;
                        int childCount = childKeys.size;
                        for (int j = 0; j < childCount; ++j) {
                            AnimationKey childKey = childKeys.get(j);
                            if (!dopesheet.itemList.timelineGroups.contains(childKey.timelineGroupModel, true)) continue;
                            selectKey(childKey);
                        }
                    } else {
                        selectKey(clickedKey);
                    }
                    deleteSelectedKeys();
                    this.lastClickTime = now;
                    this.lastClickedKey = null;
                    return true;
                }
                this.lastClickTime = now;
                this.lastClickedKey = DopesheetKeyCanvas.this.hoveredKey;
                this.pressedKeyTime = -1.0f;
                if (DopesheetKeyCanvas.this.hoveredKey != null && !isToggleSelect && !isPlaying) {
                    this.pressedKeyTime = DopesheetKeyCanvas.this.hoveredKey.time;
                    dragStartFrame = this.pressedKeyTime;
                    dragCurrentFrame = this.pressedKeyTime;
                }
                if (DopesheetKeyCanvas.this.hoveredKey == null) {
                    if (!isOverSelectionBox) {
                        this.startSelectionBox(x, y);
                        return true;
                    }
                    dragStartFrame = dopesheetTimeline.xToFrame(x);
                    dragCurrentFrame = dragStartFrame;
                    isResizingStart = resizeStartBox != null;
                    isResizingEnd = resizeEndBox != null;
                } else if (DopesheetKeyCanvas.this.hoveredKey.isSummaryKey()) {
                    isPlaying = false;
                    boolean selectionChanged = false;
                    AnimationKey groupKey = DopesheetKeyCanvas.this.hoveredKey;
                    Array<AnimationKey> groupChildKeys = DopesheetKeyCanvas.this.hoveredKey.childKeys;
                    int groupChildCount = groupChildKeys.size;
                    int childIndex;
                    for (childIndex = 0; childIndex < groupChildCount; ++childIndex) {
                        AnimationKey animKey = groupChildKeys.get(childIndex);
                        if (!selectedKeys.contains(animKey)) {
                            if (!isToggleSelect) {
                                clearSelection();
                            }
                            int allChildCount = groupChildKeys.size;
                            for (int j = 0; j < allChildCount; ++j) {
                                AnimationKey child = groupChildKeys.get(j);
                                if (!dopesheet.itemList.timelineGroups.contains(child.timelineGroupModel, true) || !selectKey(child)) continue;
                                selectionChanged = true;
                            }
                            isPlaying = true;
                            selectedGroupKeys.add(new SelectedGroupKey(groupKey));
                            break;
                        }
                    }
                    if (!isPlaying && isToggleSelect) {
                        selectedGroupKeys.remove(new SelectedGroupKey(groupKey));
                        groupChildCount = groupChildKeys.size;
                        for (childIndex = 0; childIndex < groupChildCount; ++childIndex) {
                            if (!deselectKey(groupChildKeys.get(childIndex))) continue;
                            selectionChanged = true;
                        }
                    }
                    if (selectionChanged) {
                        syncItemListSelection();
                    }
                } else if (!selectedKeys.contains(DopesheetKeyCanvas.this.hoveredKey)) {
                    AnimationKey hoveredKey = DopesheetKeyCanvas.this.hoveredKey;
                    if (!isToggleSelect) {
                        clearSelection();
                    }
                    if (selectKey(hoveredKey)) {
                        syncItemListSelection();
                    }
                } else if (isToggleSelect && deselectKey(DopesheetKeyCanvas.this.hoveredKey)) {
                    syncItemListSelection();
                }
                if (isToggleSelect) {
                    this.startSelectionBox(x, y);
                    refreshKeyState();
                    isClickPending = false;
                    return true;
                }
                dragFrame = dopesheetTimeline.xToFrame(x);
                if (!shiftDown || ctrlDown) {
                    dragFrame = Math.round(dragFrame);
                }
                UndoManager.beginGroup();
                isOffsetting = (!ctrlDown || !shiftDown) && dopesheet.offsetButton.isChecked() || ctrlDown && altJustPressed;
                if (isOffsetting) {
                    offsetEnabledByAlt = !dopesheet.offsetButton.isChecked() && ctrlDown && altJustPressed;
                    if (offsetEnabledByAlt) {
                        boolean fireChangeEvents = false;
                        ImageTextButton imageTextButton = dopesheet.offsetButton;
                        imageTextButton.setProgrammaticChangeEvents(fireChangeEvents);
                        dopesheet.offsetButton.setChecked(true);
                        fireChangeEvents = true;
                        imageTextButton = dopesheet.offsetButton;
                        imageTextButton.setProgrammaticChangeEvents(fireChangeEvents);
                    }
                    offsetRangeStart = EditorGlobals.ui.dopesheet.loopStartFrame;
                    offsetRangeEnd = EditorGlobals.ui.dopesheet.loopEndFrame;
                    if (offsetRangeStart != -1.0f && offsetRangeEnd != -1.0f) {
                        if (offsetRangeStart > offsetRangeEnd) {
                            float swap = offsetRangeStart;
                            offsetRangeStart = offsetRangeEnd;
                            offsetRangeEnd = swap;
                        }
                    } else {
                        offsetRangeStart = 0.0f;
                        offsetRangeEnd = EditorGlobals.editor.getMaxAnimationDuration();
                    }
                    for (AnimationKey selectedKey : selectedKeys) {
                        int timelineKeyCount = selectedKey.timeline.keys.size;
                        for (int j = 0; j < timelineKeyCount; ++j) {
                            AnimationKey rangeKey = selectedKey.timeline.keys.get(j);
                            float keyTime = rangeKey.time;
                            if (!(keyTime >= offsetRangeStart) || !(keyTime <= offsetRangeEnd)) continue;
                            selectedKeysSwap.add(rangeKey);
                        }
                    }
                    UnstableOrderedSet<AnimationKey> swap = selectedKeysSwap;
                    selectedKeysSwap = selectedKeys;
                    selectedKeys = swap;
                    selectedKeysSwap.clear(1024);
                }
                pruneInvalidSelection();
                draggedKeys.clear();
                for (AnimationKey draggedKey : selectedKeys) {
                    draggedKeys.add(draggedKey);
                }
                isDragCancelled = false;
                isOffsetting = isOffsetting && draggedKeys.size > 1;
                if (isOffsetting) {
                    isOffsetting = false;
                    float firstTime = -1.0f;
                    for (AnimationKey timeKey : draggedKeys) {
                        if (firstTime == -1.0f) {
                            firstTime = timeKey.time;
                        }
                        if (firstTime != timeKey.time) {
                            isOffsetting = true;
                            break;
                        }
                    }
                    if (isOffsetting) {
                        touchedTimelines.clear(1024);
                        for (AnimationKey offsetKey : draggedKeys) {
                            touchedTimelines.add(offsetKey.timeline);
                            offsetKey.timeline.previewKey = null;
                            offsetKey.timeline.lastDraggedKey = null;
                        }
                        for (AnimationKey boundsKey : draggedKeys) {
                            TimelineModel keyTimeline = boundsKey.timeline;
                            if (keyTimeline.previewKey == null || boundsKey.time < keyTimeline.previewKey.time) {
                                keyTimeline.previewKey = boundsKey;
                            }
                            if (keyTimeline.lastDraggedKey != null && !(boundsKey.time > keyTimeline.lastDraggedKey.time)) continue;
                            keyTimeline.lastDraggedKey = boundsKey;
                        }
                        boolean offsetEndsMatch = true;
                        for (TimelineModel offsetTimeline : touchedTimelines) {
                            if (!offsetTimeline.previewKey.hasSameValue(offsetTimeline.lastDraggedKey)) {
                                EditorGlobals.ui.showToast(EditorGlobals.localize("To offset, the first and last keys must be the same."));
                                isOffsetting = false;
                                isDragCancelled = true;
                                offsetEndsMatch = false;
                                break;
                            }
                        }
                        if (offsetEndsMatch) {
                            for (TimelineModel endTimeline : touchedTimelines) {
                                if (endTimeline.keys.first().time == 0.0f && endTimeline.keys.peek().time == offsetRangeEnd && !isValueTimeline(endTimeline.timelineClass)) {
                                    EditorGlobals.ui.showToast(EditorGlobals.localize("Keys on the last frame have been removed."));
                                    break;
                                }
                            }
                            if (offsetWrapKeys.notEmpty()) {
                                for (AnimationKey previousOffsetKey : offsetKeys) {
                                    UndoManager.record(previousOffsetKey.timeline.keys);
                                    int keyIndex = previousOffsetKey.timeline.indexOfKeyAtTime(previousOffsetKey.time);
                                    if (keyIndex != -1) {
                                        previousOffsetKey.timeline.keys.removeIndex(keyIndex);
                                    }
                                    selectKey(previousOffsetKey);
                                }
                                draggedKeys.clear();
                                draggedKeys.addAll(offsetKeys);
                            } else {
                                offsetKeys.clear();
                                offsetKeys.addAll(draggedKeys);
                                offsetKeys.sort(ModelComparator.keyTimeComparator);
                                FloatArray curveValues = offsetCurves;
                                curveValues.size = 0;
                                for (AnimationKey sortedKey : offsetKeys) {
                                    offsetCurves.add(sortedKey.cx1);
                                    offsetCurves.add(sortedKey.cy1);
                                    offsetCurves.add(sortedKey.cx2);
                                    offsetCurves.add(sortedKey.cy2);
                                }
                                UndoManager.record(offsetKeys.peek());
                                offsetKeys.peek().curveType = offsetKeys.first().curveType;
                                offsetFrame = 0.0f;
                                for (AnimationKey removedKey : draggedKeys) {
                                    removedKey.timeline.removeKeyAtTime(removedKey.time);
                                }
                            }
                        }
                    }
                } else {
                    if (dopesheet.shiftButton.isChecked() || altJustPressed) {
                        isShifting = true;
                        shiftEnabledByAlt = !dopesheet.shiftButton.isChecked() && altJustPressed;
                        if (shiftEnabledByAlt) {
                            dopesheet.shiftButton.setChecked(true);
                        }
                        touchedTimelines.clear(1024);
                        DopesheetFilterPanel dopesheetFilterPanel = dopesheet.dopesheetFilterPanel;
                        for (SelectedGroupKey groupEntry : selectedGroupKeys) {
                            float entryTime = groupEntry.animationKey.time;
                            if (groupEntry.timelineGroupModel == groupEntry.timelineGroupModel.animation.summaryGroup) {
                                for (int groupIndex = dopesheet.itemList.timelineGroups.size - 1; groupIndex >= 0; --groupIndex) {
                                    TimelineGroupModel group = dopesheet.itemList.timelineGroups.get(groupIndex);
                                    if (group.animation != groupEntry.timelineGroupModel.animation) continue;
                                    for (int j = group.timelines.size - 1; j >= 0; --j) {
                                        TimelineModel groupTimeline = group.timelines.get(j);
                                        if (!groupTimeline.isVisible() || !dopesheetFilterPanel.isTimelineShown(groupTimeline.timelineClass)) continue;
                                        AnimationKey foundKey = groupTimeline.findAnimationKey(entryTime);
                                        if (foundKey == null || !touchedTimelines.add(groupTimeline)) continue;
                                        draggedKeys.add(foundKey);
                                    }
                                }
                                continue;
                            }
                            for (int timelineIndex = groupEntry.timelineGroupModel.timelines.size - 1; timelineIndex >= 0; --timelineIndex) {
                                TimelineModel entryTimeline = groupEntry.timelineGroupModel.timelines.get(timelineIndex);
                                AnimationKey animationKey = entryTimeline.findAnimationKey(entryTime);
                                if (animationKey == null || !touchedTimelines.add(entryTimeline)) continue;
                                draggedKeys.add(animationKey);
                            }
                        }
                        for (AnimationKey shiftKey : draggedKeys) {
                            touchedTimelines.add(shiftKey.timeline);
                            shiftKey.timeline.previewKey = null;
                        }
                        for (AnimationKey firstCandidate : draggedKeys) {
                            TimelineModel candidateTimeline = firstCandidate.timeline;
                            if (candidateTimeline.previewKey != null && !(firstCandidate.time < candidateTimeline.previewKey.time)) continue;
                            candidateTimeline.previewKey = firstCandidate;
                        }
                        draggedKeys.clear();
                        for (TimelineModel shiftTimeline : touchedTimelines) {
                            float shiftStartTime = shiftTimeline.previewKey.time;
                            int shiftKeyCount = shiftTimeline.keys.size;
                            for (int j = 0; j < shiftKeyCount; ++j) {
                                AnimationKey animationKey = shiftTimeline.keys.get(j);
                                if (!(animationKey.time >= shiftStartTime)) continue;
                                draggedKeys.add(animationKey);
                            }
                        }
                    }
                    for (AnimationKey movedKey : draggedKeys) {
                        movedKey.timeline.removeKeyAtTime(movedKey.time);
                    }
                }
                touchedTimelines.clear(1024);
                for (AnimationKey recordedKey : draggedKeys) {
                    UndoManager.record(recordedKey);
                }
                hasMovedKeys = false;
                if (ctrlDown && shiftDown) {
                    for (AnimationKey sourceKey : draggedKeys) {
                        sourceKey.timeline.insertKey(new AnimationKey(sourceKey, sourceKey.timelineGroupModel, sourceKey.timeline), true);
                    }
                }
                for (AnimationKey backupKey : draggedKeys) {
                    if (this.groupBackups.containsKey(backupKey.timelineGroupModel)) continue;
                    DopesheetGroupKeysBackup groupBackup = new DopesheetGroupKeysBackup();
                    groupBackup.timelineGroupModel = backupKey.timelineGroupModel;
                    for (TimelineModel backupTimeline : backupKey.timelineGroupModel.timelines) {
                        TimelineKeysBackup timelineBackup = new TimelineKeysBackup();
                        timelineBackup.timeline = backupTimeline;
                        timelineBackup.keys = new Array<>(backupTimeline.keys);
                        for (AnimationKey originalKey : backupTimeline.keys) {
                            timelineBackup.originalKeys.add(new AnimationKey(originalKey, backupTimeline.timelineGroup, backupTimeline));
                        }
                        groupBackup.timelineBackups.add(timelineBackup);
                    }
                    this.groupBackups.put(backupKey.timelineGroupModel, groupBackup);
                }
                this.restoreKeys();
                refreshKeyState();
                return true;
            }

            @Override
            public void touchDragged(InputEvent inputEvent, float x, float y, int pointer) {
                if (isDragCancelled) {
                    return;
                }
                if (draggedKeys.isEmpty()) {
                    if (isClickPending && (Math.abs(pressX - x) > 10.0f || Math.abs(pressY - y) > 10.0f)) {
                        isClickPending = false;
                    }
                    if (!isClickPending) {
                        dragSelectionBox(x, y);
                    }
                    return;
                }
                float frameDelta = (x - dopesheetTimeline.frameOffsetX - dopesheetTimeline.scrollX) / dopesheetTimeline.frameWidth;
                boolean snapToFrame = !EditorGlobals.isShiftDown() || EditorGlobals.isCtrlDown();
                if (snapToFrame) {
                    frameDelta = Math.round(frameDelta);
                }
                float clampedDelta = frameDelta -= dragFrame;
                if (!isOffsetting && clampedDelta < 0.0f) {
                    for (AnimationKey draggedKey : draggedKeys) {
                        clampedDelta = Math.max(clampedDelta, -draggedKey.time);
                    }
                }
                if (isResizingStart || isResizingEnd) {
                    if (dragCurrentFrame != Integer.MIN_VALUE) {
                        dragCurrentFrame += frameDelta;
                    }
                    dragFrame += frameDelta;
                    for (DopesheetSelectionBox box : selectionBoxes) {
                        if (isResizingStart) {
                            box.startTime += frameDelta;
                        } else {
                            box.endTime += frameDelta;
                        }
                        float scale = (box.endTime - box.startTime) / (box.originalEndTime - box.originalStartTime);
                        boolean isReversed = box.startTime > box.endTime;
                        int boxKeyCount = box.keys.size;
                        int keyIndex;
                        AnimationKey originalKey;
                        for (keyIndex = 0; keyIndex < boxKeyCount; ++keyIndex) {
                            originalKey = box.originalKeys.get(keyIndex);
                            AnimationKey scaledKey = box.keys.get(keyIndex);
                            scaledKey.time = Math.max(0.0f, box.startTime + (originalKey.time - box.originalStartTime) * scale);
                            if (snapToFrame) {
                                scaledKey.time = Math.round(scaledKey.time);
                            }
                            if (isReversed && keyIndex > 0) {
                                scaledKey.copyCurve(box.originalKeys.get(keyIndex - 1));
                                float swap = scaledKey.cx1;
                                scaledKey.cx1 = scaledKey.cy1;
                                scaledKey.cy1 = swap;
                                swap = scaledKey.cx2;
                                scaledKey.cx2 = scaledKey.cy2;
                                scaledKey.cy2 = swap;
                            }
                            scaledKey.snapTime();
                            scaledKey.timeline.insertKey(scaledKey, false);
                        }
                        if (clampedDelta == 0.0f || !isResizingEnd && (!isResizingStart || !(box.startTime > box.endTime))) continue;
                        boxKeyCount = draggedKeys.size;
                        for (keyIndex = box.keys.size; keyIndex < boxKeyCount; ++keyIndex) {
                            originalKey = draggedKeys.get(keyIndex);
                            this.moveKey(originalKey, clampedDelta, false);
                            if (originalKey.time == this.pressedKeyTime) continue;
                            this.pressedKeyTime = -1.0f;
                        }
                    }
                } else {
                    offsetFrame += clampedDelta;
                    float loopLength = offsetRangeEnd - offsetRangeStart;
                    if (!MathUtils.isZero(loopLength)) {
                        while (offsetFrame < offsetRangeStart) {
                            offsetFrame += offsetRangeEnd - offsetRangeStart;
                        }
                        while (offsetFrame >= offsetRangeEnd) {
                            offsetFrame -= offsetRangeEnd - offsetRangeStart;
                        }
                    }
                    dragFrame += clampedDelta;
                    if (clampedDelta != 0.0f) {
                        if (dragCurrentFrame != Integer.MIN_VALUE) {
                            dragCurrentFrame += clampedDelta;
                        }
                        for (AnimationKey movedKey : draggedKeys) {
                            this.moveKey(movedKey, clampedDelta, false);
                            if (movedKey.time == this.pressedKeyTime) continue;
                            this.pressedKeyTime = -1.0f;
                        }
                        if (!isOffsetting) {
                            for (DopesheetSelectionBox movedBox : selectionBoxes) {
                                movedBox.startTime += clampedDelta;
                                movedBox.endTime += clampedDelta;
                            }
                        }
                    }
                }
                this.restoreKeys();
                EditorGlobals.ui.mainToolbar.refreshTransformFields();
                dopesheet.refresh();
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        DopesheetKeyCanvas.this.updateHover(x, y);
                    }
                });
            }

            private void startSelectionBox(float x, float y) {
                draggedKeys.clear();
                activeSelectionBox = new DopesheetSelectionBox(DopesheetKeyCanvas.this);
                float startFrame = dopesheetTimeline.xToFrame(x);
                if (!EditorGlobals.isShiftDown() || EditorGlobals.isCtrlDown()) {
                    startFrame = Math.round(startFrame);
                }
                activeSelectionBox.startTime = activeSelectionBox.endTime = startFrame;
                activeSelectionBox.canvasHeight = getHeight();
                activeSelectionBox.startY = y - (y - getHeight() + 1.0f) % EditorGlobals.advancedPrefs.dopesheetItemHeight;
                activeSelectionBox.endY = activeSelectionBox.startY - EditorGlobals.advancedPrefs.dopesheetItemHeight;
                boolean hadBoxes = false;
                if (!EditorGlobals.isCtrlDown()) {
                    hadBoxes = selectionBoxes.notEmpty();
                    clearSelection();
                }
                selectionBoxes.add(activeSelectionBox);
                boxStartSelection.addAll(selectedKeys);
                boxStartGroupSelection.addAll(selectedGroupKeys);
                if (!hadBoxes && selectionBoxes.size == 1) {
                    pressX = x;
                    pressY = y;
                    isClickPending = true;
                }
            }

            private void moveKey(AnimationKey key, float delta, boolean noSnap) {
                int skipSnap = noSnap ? 1 : 0;
                float oldTime = key.time;
                if (EditorGlobals.isShiftDown() && !EditorGlobals.isCtrlDown()) {
                    skipSnap = 1;
                }
                key.time = key.time + (skipSnap != 0 ? delta : Math.round(key.time + delta) - key.time);
                key.snapTime();
                if (!hasMovedKeys) {
                    hasMovedKeys = key.time != oldTime;
                    if (hasMovedKeys && isOffsetting) {
                        for (AnimationKey wrapKey : offsetWrapKeys) {
                            skipSnap = wrapKey.timeline.indexOfKeyAtTime(wrapKey.time);
                            if (skipSnap != -1) {
                                wrapKey.timeline.keys.removeIndex(skipSnap);
                            }
                            deselectKey(wrapKey);
                        }
                        offsetWrapKeys.clear();
                    }
                }
            }

            @Override
            public void touchUp(InputEvent inputEvent, float x, float y, int pointer, int button) {
                dragCurrentFrame = Integer.MIN_VALUE;
                isDragCancelled = false;
                isShifting = false;
                if (shiftEnabledByAlt) {
                    dopesheet.shiftButton.setChecked(false);
                }
                if (offsetEnabledByAlt) {
                    dopesheet.offsetButton.setProgrammaticChangeEvents(false);
                    dopesheet.offsetButton.setChecked(false);
                    dopesheet.offsetButton.setProgrammaticChangeEvents(true);
                }
                for (DopesheetSelectionBox box : selectionBoxes) {
                    if (box.keys.isEmpty()) continue;
                    float startTime = box.startTime;
                    if (!(startTime > box.endTime)) continue;
                    box.startTime = box.endTime;
                    box.endTime = startTime;
                    startTime = box.originalStartTime;
                    box.originalStartTime = box.originalEndTime;
                    box.originalEndTime = startTime;
                }
                isResizingStart = false;
                isResizingEnd = false;
                if (draggedKeys.isEmpty()) {
                    isOffsetting = false;
                    boxStartSelection.clear(1024);
                    boxStartGroupSelection.clear(1024);
                    if (activeSelectionBox == null) {
                        return;
                    }
                    if (isClickPending) {
                        isClickPending = false;
                        float clickFrame = dopesheet.timeline.xToFrame(pressX);
                        if (!EditorGlobals.isShiftDown() || EditorGlobals.isCtrlDown()) {
                            clickFrame = Math.round(clickFrame);
                        }
                        dopesheet.timeline.setCurrentFrame(clickFrame);
                        dopesheet.timeline.playForwardButton.setChecked(false);
                        dopesheet.timeline.playBackwardButton.setChecked(false);
                        EditorGlobals.editor.audioManager.stop();
                        pointer = 1;
                        EditorGlobals.editor.applyAnimations(false, 0.0f, pointer != 0);
                        EditorGlobals.ui.mainToolbar.refreshTransformFields();
                    }
                    if (!activeSelectionBox.hasNewSelection || activeSelectionBox.originalEndTime == activeSelectionBox.originalStartTime) {
                        selectionBoxes.removeValue(activeSelectionBox, true);
                    }
                    activeSelectionBox = null;
                    return;
                }
                if (this.pressedKeyTime != -1.0f && selectedKeys.notEmpty() && EditorGlobals.advancedPrefs.jumpToKeyFrame) {
                    AnimationKey animKey = selectedKeys.first();
                    if (animKey.time == this.pressedKeyTime) {
                        dopesheet.timeline.setCurrentFrame(animKey.time);
                        pointer = 1;
                        EditorGlobals.editor.applyAnimations(false, 0.0f, pointer != 0);
                        syncItemListSelection();
                    }
                }
                this.restoreKeys();
                isOffsetting = false;
                draggedKeys.clear();
                this.groupBackups.clear(1024);
                pruneInvalidSelection();
                EditorGlobals.ui.updateToolbar();
                Gdx.app.postRunnable(new Runnable() {
                    @Override
                    public void run() {
                        DopesheetKeyCanvas.this.updateHover(x, y);
                    }
                });
            }

            @Override
            public boolean mouseMoved(InputEvent inputEvent, float x, float y) {
                updateHover(x, y);
                return true;
            }

            private void restoreKeys() {
                Iterator<DopesheetGroupKeysBackup> iterator = this.groupBackups.values();
                while (iterator.hasNext()) {
                    DopesheetGroupKeysBackup groupBackup = iterator.next();
                    int timelineCount = groupBackup.timelineBackups.size;
                    for (int j = 0; j < timelineCount; ++j) {
                        TimelineKeysBackup timelineBackup = groupBackup.timelineBackups.get(j);
                        Array<AnimationKey> originalKeys = timelineBackup.originalKeys;
                        Array<AnimationKey> timelineKeys = timelineBackup.timeline.keys;
                        timelineKeys.clear();
                        timelineKeys.addAll(timelineBackup.keys);
                        int keyCount = originalKeys.size;
                        for (int k = 0; k < keyCount; ++k) {
                            timelineKeys.get(k).copyFrom(originalKeys.get(k));
                        }
                    }
                }
                if (isOffsetting && hasMovedKeys) {
                    this.wrapOffsetKeys();
                } else {
                    for (AnimationKey draggedKey : draggedKeys) {
                        draggedKey.timeline.insertKey(draggedKey, true);
                        if (draggedKey.eventKey == null || !draggedKey.eventKey.eventModel.hasAudioPath()) continue;
                        EditorGlobals.editor.activeAnimationsDirty = true;
                    }
                }
                iterator = this.groupBackups.values();
                while (iterator.hasNext()) {
                    iterator.next().timelineGroupModel.refreshTimeline();
                }
                EditorGlobals.editor.updateAllSkeletons();
                AnimationKeyStateManager.refreshKeyStates();
            }

            private void wrapOffsetKeys() {
                for (AnimationKey key : draggedKeys) {
                    while (key.time < offsetRangeStart) {
                        key.time = offsetRangeEnd - (offsetRangeStart - key.time);
                    }
                    while (key.time >= offsetRangeEnd) {
                        key.time = offsetRangeStart + (key.time - offsetRangeEnd);
                    }
                    key.timeline.insertKey(key, true);
                }
                int index = 0;
                int curveIndex = 0;
                int offsetKeyCount = offsetKeys.size;
                while (index < offsetKeyCount) {
                    AnimationKey offsetKey = offsetKeys.get(index);
                    offsetKey.cx1 = offsetCurves.get(curveIndex);
                    offsetKey.cy1 = offsetCurves.get(curveIndex + 1);
                    offsetKey.cx2 = offsetCurves.get(curveIndex + 2);
                    offsetKey.cy2 = offsetCurves.get(curveIndex + 3);
                    AnimationKey nextKey = null;
                    for (int nextIndex = index + 1; nextIndex < offsetKeyCount; ++nextIndex) {
                        AnimationKey candidate = offsetKeys.get(nextIndex);
                        if (candidate.timeline == offsetKey.timeline) {
                            nextKey = candidate;
                            break;
                        }
                    }
                    boolean isValueTimeline = isValueTimeline(offsetKey.timeline.timelineClass);
                    if (isValueTimeline && nextKey != null && nextKey.time <= offsetKey.time) {
                        float nextTime = nextKey.time;
                        while (nextTime < offsetKey.time) {
                            nextTime += offsetRangeEnd - offsetRangeStart;
                        }
                        int endKeyIndex = offsetKey.timeline.indexOfKeyAtTime(offsetRangeEnd);
                        if (endKeyIndex != -1) {
                            offsetKey.timeline.keys.removeIndex(endKeyIndex);
                        }
                        int wrapKeyCount = offsetWrapKeys.size;
                        for (int j = 0; j < wrapKeyCount; ++j) {
                            AnimationKey wrapKey = offsetWrapKeys.get(j);
                            if (wrapKey.time == offsetRangeEnd && wrapKey.timeline == offsetKey.timeline) {
                                offsetWrapKeys.removeIndex(j);
                                deselectKey(wrapKey);
                                break;
                            }
                        }
                        AnimationKey loopEndKey = AnimationKey.createInterpolatedKey(offsetKey, nextKey, offsetKey.time, offsetRangeEnd, nextTime);
                        offsetKey.timeline.insertKey(offsetKey, true);
                        loopEndKey.timeline.insertKey(loopEndKey, true);
                        selectKey(loopEndKey);
                        offsetWrapKeys.add(loopEndKey);
                        if (offsetKey.time > offsetRangeStart && !draggedKeys.contains(loopEndKey.timeline.findKeyAtTime(offsetRangeStart), true)) {
                            int startKeyIndex = offsetKey.timeline.indexOfKeyAtTime(offsetRangeStart);
                            if (startKeyIndex != -1) {
                                offsetKey.timeline.keys.removeIndex(startKeyIndex);
                            }
                            wrapKeyCount = offsetWrapKeys.size;
                            for (int j = 0; j < wrapKeyCount; ++j) {
                                AnimationKey wrapKey = offsetWrapKeys.get(j);
                                if (wrapKey.time == offsetRangeStart && wrapKey.timeline == offsetKey.timeline) {
                                    offsetWrapKeys.removeIndex(j);
                                    deselectKey(wrapKey);
                                    break;
                                }
                            }
                            AnimationKey sourceKey = loopEndKey;
                            loopEndKey = new AnimationKey(sourceKey, sourceKey.timelineGroupModel, loopEndKey.timeline);
                            loopEndKey.time = offsetRangeStart;
                            loopEndKey.timeline.insertKey(loopEndKey, true);
                            selectKey(loopEndKey);
                            offsetWrapKeys.add(loopEndKey);
                        }
                    }
                    ++index;
                    curveIndex += 4;
                }
            }

            @Override
            public void exit(InputEvent inputEvent, float x, float y, int pointer, Actor actor) {
                DopesheetKeyCanvas.this.hoveredKey = null;
                isOverSelectionBox = false;
                EditorGlobals.editor.setCursor(EditorCursor.none);
            }
        });
    }

    public boolean selectKey(AnimationKey key) {
        return this.selectedKeys.add(key);
    }

    public boolean deselectKey(AnimationKey key) {
        return this.selectedKeys.remove(key);
    }

    public void syncItemListSelection() {
        this.offsetWrapKeys.clear();
        if (this.selectedKeys.isEmpty()) {
            return;
        }
        boolean onlyDiscreteKeys = true;
        for (AnimationKey key : this.selectedKeys) {
            Class<?> type = key.timeline.timelineClass;
            if (type == RotateTimeline.class || type == ScaleTimeline.class || type == TranslateTimeline.class || type == ShearTimeline.class || type == TwoColorTimeline.class || type == AttachmentTimeline.class || type == DeformTimeline.class || type == IkConstraintTimeline.class || type == TransformConstraintTimeline.class || type == PathConstraintPositionTimeline.class || type == PathConstraintSpacingTimeline.class || type == PathConstraintMixTimeline.class) {
                onlyDiscreteKeys = false;
                break;
            }
        }
        if (onlyDiscreteKeys || this.dopesheet.lockToggleButton.isChecked()) {
            OrderedSetIterator<AnimationKey> keyIterator = new OrderedSetIterator<>(this.selectedKeys);
            this.dopesheet.itemList.selectTimeline(keyIterator.next().timeline, false, false, false);
            if (onlyDiscreteKeys) {
                while (keyIterator.hasNext()) {
                    AnimationKey nextKey = keyIterator.next();
                    this.dopesheet.itemList.selectTimeline(nextKey.timeline, false, true, false);
                }
            }
            this.dopesheet.refresh();
        }
    }

    private void deleteKey(AnimationKey key, UnstableOrderedSet<TimelineGroupModel> modifiedGroups) {
        if (key.isSummaryKey()) {
            for (int j = key.childKeys.size - 1; j >= 0; --j) {
                AnimationKey childKey = key.childKeys.get(j);
                if (childKey.eventKey != null && childKey.eventKey.eventModel.hasAudioPath()) {
                    EditorGlobals.editor.activeAnimationsDirty = true;
                }
                childKey.timeline.removeKeyAtTime(childKey.time);
                modifiedGroups.add(childKey.timelineGroupModel);
                if (childKey.timeline.keys.isEmpty()) {
                    UndoManager.record(childKey.timelineGroupModel.timelines);
                    childKey.timelineGroupModel.timelines.removeValue(childKey.timeline, true);
                }
                if (!childKey.timelineGroupModel.timelines.isEmpty()) continue;
                UndoManager.record(childKey.timelineGroupModel.animation.timelineGroups);
                UndoManager.record(childKey.timelineGroupModel.animation.summaryRebuildAction);
                childKey.timelineGroupModel.animation.timelineGroups.removeValue(childKey.timelineGroupModel, true);
            }
        } else {
            if (key.eventKey != null && key.eventKey.eventModel.hasAudioPath()) {
                EditorGlobals.editor.activeAnimationsDirty = true;
            }
            key.timeline.removeKeyAtTime(key.time);
            modifiedGroups.add(key.timelineGroupModel);
            if (key.timeline.keys.isEmpty()) {
                UndoManager.record(key.timeline.timelineGroup.timelines);
                key.timeline.timelineGroup.timelines.removeValue(key.timeline, true);
            }
            if (key.timeline.timelineGroup.timelines.isEmpty()) {
                UndoManager.record(key.timeline.timelineGroup.animation.timelineGroups);
                UndoManager.record(key.timeline.timelineGroup.animation.summaryRebuildAction);
                key.timeline.timelineGroup.animation.timelineGroups.removeValue(key.timeline.timelineGroup, true);
            }
        }
    }

    private void forgetKey(AnimationKey key) {
        this.draggedKeys.removeValue(key, true);
        this.deselectKey(key);
        this.boxStartSelection.remove(key);
        if (key == this.hoveredKey) {
            this.hoveredKey = null;
        }
    }

    void pruneInvalidSelection() {
        Iterator<AnimationKey> orderedSetIterator = this.selectedKeys.iterator();
        while (orderedSetIterator.hasNext()) {
            AnimationKey key = orderedSetIterator.next();
            if (key.timeline.keys.contains(key, true) && key.timeline.timelineGroup.timelines.contains(key.timeline, true) && key.timeline.timelineGroup.animation.timelineGroups.contains(key.timeline.timelineGroup, true) && EditorGlobals.ui.dopesheet.dopesheet.itemList.timelineGroups.contains(key.timelineGroupModel, true)) continue;
            orderedSetIterator.remove();
            this.draggedKeys.removeValue(key, true);
            this.boxStartSelection.remove(key);
            if (key != this.hoveredKey) continue;
            this.hoveredKey = null;
        }
    }

    void updateHover(float x, float y) {
        y += this.getY();
        this.isOverSelectionBox = false;
        this.resizeStartBox = null;
        this.resizeEndBox = null;
        int boxCount = this.selectionBoxes.size;
        for (int j = 0; j < boxCount; ++j) {
            DopesheetSelectionBox box = this.selectionBoxes.get(j);
            if (y < box.boxBottom || y > box.boxTop) continue;
            if (x > box.boxLeft - 6.0f && x < box.boxLeft + 6.0f) {
                this.isOverSelectionBox = true;
                this.resizeStartBox = box;
                break;
            }
            if (x > box.boxRight - 6.0f && x < box.boxRight + 6.0f) {
                this.isOverSelectionBox = true;
                this.resizeEndBox = box;
                break;
            }
            if (!(x > box.boxLeft) || !(x < box.boxRight) || !(y > box.boxBottom) || !(y < box.boxTop)) continue;
            this.isOverSelectionBox = true;
        }
        if (this.isOverSelectionBox && this.draggedKeys.isEmpty()) {
            if (this.resizeStartBox != null) {
                EditorGlobals.editor.setCursor(EditorCursor.ew);
            } else if (this.resizeEndBox != null) {
                EditorGlobals.editor.setCursor(EditorCursor.ew);
            } else {
                EditorGlobals.editor.setCursor(EditorCursor.move);
            }
        } else {
            EditorGlobals.editor.setCursor(EditorCursor.none);
        }
        this.hoveredKey = null;
        if (!this.isOverSelectionBox) {
            float closestDistance = Float.MAX_VALUE;
            int keyCount = this.visibleKeys.size;
            for (boxCount = 0; boxCount < keyCount; ++boxCount) {
                AnimationKey key = this.visibleKeys.get(boxCount);
                if (!(x >= key.canvasX - 3.0f - 5.0f) || !(x <= key.canvasX + 3.0f + 5.0f) || !(y >= key.canvasY) || !(y <= key.canvasY + EditorGlobals.advancedPrefs.dopesheetItemHeight)) continue;
                float distance = Math.abs(key.canvasX - x);
                if (!(distance < closestDistance)) continue;
                closestDistance = distance;
                this.hoveredKey = key;
            }
        }
    }

    public void refreshKeyState() {
        GraphControlsPanel graphControls = EditorGlobals.ui.graphControlsPanel;
        graphControls.clearKeys();
        for (AnimationKey key : this.selectedKeys) {
            if (!CurveTimeline.class.isAssignableFrom(key.timeline.timelineClass) || key.timeline.keys.indexOf(key, true) >= key.timeline.keys.size - 1) continue;
            graphControls.addKey(key);
        }
        this.dopesheet.keyCopyButton.setDisabled(this.selectedKeys.isEmpty());
        this.dopesheet.keyCutButton.setDisabled(this.selectedKeys.isEmpty());
        this.dopesheet.keyDeleteButton.setDisabled(this.selectedKeys.isEmpty());
        DopesheetFilterPanel filterPanel = this.dopesheet.dopesheetFilterPanel;
        for (TimelineGroupModel group : this.dopesheet.itemList.timelineGroups) {
            boolean isSummaryGroup = group.animation.summaryGroup == group;
            group.visibleGroupKeys.clear();
            int groupKeyCount = group.summaryKeys.size;
            for (int j = 0; j < groupKeyCount; ++j) {
                AnimationKey groupKey = group.summaryKeys.get(j);
                groupKey.visibleChildType = -1;
                int childCount = groupKey.childKeys.size;
                if (isSummaryGroup) {
                    for (int childIndex = 0; childIndex < childCount; ++childIndex) {
                        AnimationKey visibleChild = groupKey.childKeys.get(childIndex);
                        if (!visibleChild.timeline.isVisible() || !this.dopesheet.itemList.timelineGroups.contains(visibleChild.timelineGroupModel, true)) continue;
                        int visibleChildType = DopesheetKeyCanvas.getTimelineTypeIndex(visibleChild.timeline);
                        if (groupKey.visibleChildType != -1 && groupKey.visibleChildType != visibleChildType) {
                            groupKey.visibleChildType = -2;
                            break;
                        }
                        groupKey.visibleChildType = visibleChildType;
                    }
                    if (groupKey.visibleChildType == -1) {
                        continue;
                    }
                } else {
                    for (int childIndex = 0; childIndex < childCount; ++childIndex) {
                        AnimationKey child = groupKey.childKeys.get(childIndex);
                        int childType = DopesheetKeyCanvas.getTimelineTypeIndex(child.timeline);
                        if (groupKey.visibleChildType != -1 && (groupKey.visibleChildType != childType || childType == 9)) {
                            groupKey.visibleChildType = -2;
                            break;
                        }
                        groupKey.visibleChildType = childType;
                    }
                    if (group.expanded && groupKey.visibleChildType >= 0) continue;
                }
                group.visibleGroupKeys.add(groupKey);
                groupKey.allChildrenSelected = true;
                childCount = groupKey.childKeys.size;
                for (int childIndex = 0; childIndex < childCount; ++childIndex) {
                    AnimationKey member = groupKey.childKeys.get(childIndex);
                    if (this.dopesheet.itemList.timelineGroups.contains(member.timelineGroupModel, true) && !this.selectedKeys.contains(member)) {
                        groupKey.allChildrenSelected = false;
                        break;
                    }
                }
            }
        }
    }

    void dragSelectionBox(float x, float y) {
        if (this.activeSelectionBox == null) {
            return;
        }
        this.selectedKeys.clear(1024);
        this.selectedKeys.addAll(this.boxStartSelection);
        this.selectedGroupKeys.clear(1024);
        this.selectedGroupKeys.addAll(this.boxStartGroupSelection);
        this.activeSelectionBox.updateSelectionBox(x, y);
        this.refreshKeyState();
        this.syncItemListSelection();
    }

    public void updatePasteButtons() {
        boolean isDisabled = EditorGlobals.editor.copiedKeys.isEmpty() || EditorGlobals.editor.copiedKeys.first().timelineGroupModel.animation.skeleton.getSelectedAnimation(true) == null;
        ImageButton imageButton = this.dopesheet.keyPasteButton;
        this.dopesheet.keyPasteButton.setDisabled(isDisabled);
        isDisabled = !this.dopesheet.lockToggleButton.isChecked();
        imageButton = this.dopesheet.refreshButton;
        this.dopesheet.refreshButton.setDisabled(isDisabled);
        isDisabled = !this.dopesheet.lockToggleButton.isChecked();
        imageButton = this.dopesheet.selectBonesButton;
        this.dopesheet.selectBonesButton.setDisabled(isDisabled);
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        DopesheetFilterPanel filterPanel = this.dopesheet.dopesheetFilterPanel;
        this.updatePasteButtons();
        batch.end();
        ShapeRenderer shapes = EditorGlobals.viewport.shapeRenderer;
        shapes.setTransformMatrix(batch.getTransformMatrix());
        shapes.setProjectionMatrix(batch.getProjectionMatrix());
        int frameStep = EditorGlobals.computeTickStep(Dopesheet.defaultRowHeight, this.dopesheetTimeline.frameWidth);
        float stepWidth = frameStep * this.dopesheetTimeline.frameWidth;
        frameStep = Math.min(frameStep - 1, 4);
        float rowWidth = this.getWidth() + 12.0f;
        int firstVisibleFrame = (int)(-(this.dopesheetTimeline.scrollX + this.dopesheetTimeline.frameOffsetX) / this.dopesheetTimeline.frameWidth);
        int lastVisibleFrame = (int)EditorGlobals.ceilSnap((rowWidth - this.dopesheetTimeline.scrollX) / this.dopesheetTimeline.frameWidth) + 1;
        float rowHeight = EditorGlobals.advancedPrefs.dopesheetItemHeight;
        float maxRowY = this.dopesheet.itemList.getHeight() + rowHeight;
        float minRowY = -rowHeight;
        float canvasHeight = this.getHeight();
        float rowY = this.getY() + canvasHeight - 1.0f;
        shapes.begin(ShapeType.Filled);
        Object[] groups = this.dopesheet.itemList.timelineGroups.items;
        int groupCount = this.dopesheet.itemList.timelineGroups.size;
        int groupIndex;
        TimelineGroupModel group;
        for (groupIndex = 0; groupIndex < groupCount; ++groupIndex) {
            group = (TimelineGroupModel)groups[groupIndex];
            float groupHeight = rowHeight;
            if (group.expanded) {
                for (TimelineModel filteredTimeline : group.timelines) {
                    if (!filteredTimeline.isVisible() || !filterPanel.isTimelineShown(filteredTimeline.timelineClass)) continue;
                    groupHeight += rowHeight;
                }
            }
            rowY -= groupHeight;
            if (rowY <= maxRowY) {
                rowY += groupHeight;
                break;
            }
        }
        while (groupIndex < groupCount) {
            group = (TimelineGroupModel)groups[groupIndex];
            rowY -= rowHeight;
            if (rowY < minRowY) break;
            boolean isGroupSelected = this.dopesheet.highlightedGroups.contains(group);
            Color tint = group == group.animation.summaryGroup ? Dopesheet.animationRowColor : (this.dopesheet.highlightedGroups.isEmpty() ? Dopesheet.groupRowColor : (isGroupSelected ? Dopesheet.highlightedGroupRowColor : Dopesheet.dimmedGroupRowColor));
            shapes.setColor(tint);
            shapes.rect(0.0f, rowY + 1.0f, rowWidth, rowHeight - 1.0f);
            if (group.expanded) {
                Object[] rowTimelines = group.timelines.items;
                int rowTimelineCount = group.timelines.size;
                for (int j = 0; j < rowTimelineCount; ++j) {
                    TimelineModel rowTimeline = (TimelineModel)rowTimelines[j];
                    if (!rowTimeline.isVisible() || !filterPanel.isTimelineShown(rowTimeline.timelineClass)) continue;
                    tint = !isGroupSelected && this.dopesheet.highlightedTimelines.isEmpty() ? Dopesheet.timelineRowColor : (this.dopesheet.highlightedTimelines.contains(rowTimeline) ? Dopesheet.highlightedTimelineRowColor : Dopesheet.dimmedTimelineRowColor);
                    shapes.setColor(tint);
                    rowY -= rowHeight;
                    shapes.rect(0.0f, rowY + 1.0f, rowWidth, rowHeight - 1.0f);
                }
            }
            ++groupIndex;
        }
        shapes.end();
        shapes.translate(-0.375f, 0.375f, 0.0f);
        shapes.begin(ShapeType.Line);
        for (float gridX = this.dopesheetTimeline.frameOffsetX + this.dopesheetTimeline.scrollX; gridX < rowWidth; gridX += stepWidth) {
            if (gridX < 0.0f) continue;
            float markerX = Math.round(gridX);
            shapes.setColor(Dopesheet.headerGridLineColor);
            shapes.line(markerX, rowY + 1.0f, markerX, canvasHeight);
            shapes.setColor(Dopesheet.gridLineColor);
            shapes.line(markerX, 0.0f, markerX, rowY + 1.0f);
        }
        float loopStart = EditorGlobals.ui.dopesheet.loopStartFrame;
        float loopEnd = EditorGlobals.ui.dopesheet.loopEndFrame;
        if (loopStart != -1.0f) {
            float loopStartX = Math.round(this.dopesheetTimeline.frameToX(loopStart));
            shapes.setColor(Dopesheet.loopMarkerColor);
            shapes.line(loopStartX, 0.0f, loopStartX, canvasHeight);
        }
        if (loopEnd != -1.0f) {
            float loopEndX = Math.round(this.dopesheetTimeline.frameToX(loopEnd));
            shapes.setColor(Dopesheet.loopMarkerColor);
            shapes.line(loopEndX, 0.0f, loopEndX, canvasHeight);
        }
        shapes.end();
        this.visibleKeys.clear();
        rowY = this.getY() + canvasHeight - 1.0f;
        int halfRowHeight = Math.round(rowHeight / 2.0f);
        batch.begin();
        for (int j = 0; j < groupCount; ++j) {
            TimelineGroupModel keyGroup = (TimelineGroupModel)groups[j];
            rowY -= rowHeight;
            if (keyGroup.summaryKeys.isEmpty()) continue;
            Object[] activeKeys = keyGroup.visibleGroupKeys.items;
            for (int k = 0; k < keyGroup.visibleGroupKeys.size; ++k) {
                AnimationKey activeKey = (AnimationKey)activeKeys[k];
                activeKey.canvasY = rowY;
                if (activeKey.time < firstVisibleFrame) continue;
                if (activeKey.time > lastVisibleFrame) break;
                activeKey.canvasX = Math.round(this.dopesheetTimeline.frameToX(activeKey.time));
                this.visibleKeys.add(activeKey);
            }
            if (keyGroup.expanded) {
                Object[] groupTimelines = keyGroup.timelines.items;
                int groupTimelineCount = keyGroup.timelines.size;
                for (int k = 0; k < groupTimelineCount; ++k) {
                    TimelineModel keyTimeline = (TimelineModel)groupTimelines[k];
                    if (!keyTimeline.isVisible() || !filterPanel.isTimelineShown(keyTimeline.timelineClass)) continue;
                    rowY -= rowHeight;
                    boolean isRowVisible = rowY <= maxRowY && rowY >= minRowY;
                    AnimationKey firstKey = keyTimeline.keys.first();
                    firstKey.canvasX = Math.round(this.dopesheetTimeline.frameToX(firstKey.time));
                    firstKey.canvasY = rowY;
                    this.visibleKeys.add(firstKey);
                    boolean differsFromSetup = false;
                    Class<?> timelineClass = firstKey.timeline.timelineClass;
                    if (timelineClass == TwoColorTimeline.class) {
                        Color color = firstKey.color;
                        Color setupColor = firstKey.timeline.slot.setupColor;
                        differsFromSetup = !DopesheetKeyCanvas.isNearlyEqual(color.r, setupColor.r) || !DopesheetKeyCanvas.isNearlyEqual(color.g, setupColor.g) || !DopesheetKeyCanvas.isNearlyEqual(color.b, setupColor.b) || !DopesheetKeyCanvas.isNearlyEqual(color.a, setupColor.a);
                        if (!differsFromSetup && keyTimeline.slot.hasDarkColor) {
                            color = firstKey.darkColor;
                            setupColor = firstKey.timeline.slot.setupDarkColor;
                            differsFromSetup = !DopesheetKeyCanvas.isNearlyEqual(color.r, setupColor.r) || !DopesheetKeyCanvas.isNearlyEqual(color.g, setupColor.g) || !DopesheetKeyCanvas.isNearlyEqual(color.b, setupColor.b);
                        }
                    } else if (timelineClass == DeformTimeline.class) {
                        float epsilon = 1.0E-4f;
                        Object keyVertices = firstKey.deformOffsets;
                        FloatArray setupVertices = firstKey.timeline.targetAttachment.vertices;
                        boolean deformMatchesSetup;
                        if (keyVertices == setupVertices) {
                            deformMatchesSetup = true;
                        } else if (!(keyVertices instanceof FloatArray)) {
                            deformMatchesSetup = false;
                        } else {
                            FloatArray keyArray = (FloatArray)keyVertices;
                            int vertexCount = setupVertices.size;
                            if (vertexCount != keyArray.size) {
                                deformMatchesSetup = false;
                            } else if (!setupVertices.ordered) {
                                deformMatchesSetup = false;
                            } else if (!keyArray.ordered) {
                                deformMatchesSetup = false;
                            } else {
                                float[] setupValues = setupVertices.items;
                                float[] keyValues = keyArray.items;
                                deformMatchesSetup = true;
                                for (int vertexIndex = 0; vertexIndex < vertexCount; ++vertexIndex) {
                                    if (Math.abs(setupValues[vertexIndex] - keyValues[vertexIndex]) > epsilon) {
                                        deformMatchesSetup = false;
                                        break;
                                    }
                                }
                            }
                        }
                        differsFromSetup = !deformMatchesSetup;
                    } else if (timelineClass == RotateTimeline.class) {
                        differsFromSetup = !DopesheetKeyCanvas.isNearlyEqual(firstKey.timelineGroupModel.bone.setupRotation, firstKey.getAngle());
                    } else if (timelineClass == TranslateTimeline.class || timelineClass == ScaleTimeline.class || timelineClass == ShearTimeline.class) {
                        differsFromSetup = !DopesheetKeyCanvas.isNearlyEqual(firstKey.timelineGroupModel.bone.setupScaleX, firstKey.getValueX()) || !DopesheetKeyCanvas.isNearlyEqual(firstKey.timelineGroupModel.bone.setupScaleY, firstKey.getValueY());
                    } else if (timelineClass == IkConstraintTimeline.class) {
                        differsFromSetup = !DopesheetKeyCanvas.isNearlyEqual(firstKey.timeline.ikConstraint.setupMix, firstKey.getMix()) || !DopesheetKeyCanvas.isNearlyEqual(firstKey.timeline.ikConstraint.setupSoftness, firstKey.getSoftness()) || firstKey.timeline.ikConstraint.setupBendDirection != firstKey.getBendDirection() || firstKey.timeline.ikConstraint.setupStretch != firstKey.isStretch() || firstKey.timeline.ikConstraint.setupCompress != firstKey.isCompress();
                    } else if (timelineClass == TransformConstraintTimeline.class) {
                        differsFromSetup = !DopesheetKeyCanvas.isNearlyEqual(firstKey.timeline.transformConstraint.setupRotateMix, firstKey.getRotateMix()) || !DopesheetKeyCanvas.isNearlyEqual(firstKey.timeline.transformConstraint.setupTranslateMix, firstKey.getTranslateMix()) || !DopesheetKeyCanvas.isNearlyEqual(firstKey.timeline.transformConstraint.setupScaleMix, firstKey.getScaleMix()) || !DopesheetKeyCanvas.isNearlyEqual(firstKey.timeline.transformConstraint.setupShearMix, firstKey.getShearMix());
                    } else if (timelineClass == PathConstraintPositionTimeline.class) {
                        differsFromSetup = !DopesheetKeyCanvas.isNearlyEqual(firstKey.timeline.pathConstraint.setupPosition, firstKey.getPathValue());
                    } else if (timelineClass == PathConstraintSpacingTimeline.class) {
                        differsFromSetup = !DopesheetKeyCanvas.isNearlyEqual(firstKey.timeline.pathConstraint.setupSpacing, firstKey.getPathValue());
                    } else if (timelineClass == PathConstraintMixTimeline.class) {
                        differsFromSetup = !DopesheetKeyCanvas.isNearlyEqual(firstKey.timeline.pathConstraint.setupRotateMix, firstKey.getRotateMix()) || !DopesheetKeyCanvas.isNearlyEqual(firstKey.timeline.pathConstraint.setupTranslateMix, firstKey.getTranslateMix());
                    }
                    if (differsFromSetup) {
                        batch.setColor(curveColor);
                        float zeroFrameX = Math.round(this.dopesheetTimeline.frameToX(0.0f));
                        this.dopesheetKeyLineDashedDrawable.draw(batch, zeroFrameX, rowY + halfRowHeight, firstKey.canvasX - zeroFrameX - 3.0f, 1.0f);
                    }
                    Object[] keys = keyTimeline.keys.items;
                    int timelineKeyCount = keyTimeline.keys.size;
                    for (int keyIndex = 1; keyIndex < timelineKeyCount; ++keyIndex) {
                        AnimationKey previousKey = (AnimationKey)keys[keyIndex - 1];
                        AnimationKey animKey = (AnimationKey)keys[keyIndex];
                        if (animKey.time < firstVisibleFrame) continue;
                        if (previousKey.time > lastVisibleFrame) break;
                        animKey.canvasX = Math.round(this.dopesheetTimeline.frameToX(animKey.time));
                        animKey.canvasY = rowY;
                        this.visibleKeys.add(animKey);
                        if (!isRowVisible) continue;
                        boolean valueChanged = false;
                        CurveType curveType = previousKey.curveType;
                        Class<?> timelineType = previousKey.timeline.timelineClass;
                        if (timelineType == TwoColorTimeline.class) {
                            Color color = animKey.color;
                            Color previousColor = previousKey.color;
                            valueChanged = !DopesheetKeyCanvas.isNearlyEqual(color.r, previousColor.r) || !DopesheetKeyCanvas.isNearlyEqual(color.g, previousColor.g) || !DopesheetKeyCanvas.isNearlyEqual(color.b, previousColor.b) || !DopesheetKeyCanvas.isNearlyEqual(color.a, previousColor.a);
                            if (!valueChanged && keyTimeline.slot.hasDarkColor) {
                                color = animKey.darkColor;
                                previousColor = previousKey.darkColor;
                                valueChanged = !DopesheetKeyCanvas.isNearlyEqual(color.r, previousColor.r) || !DopesheetKeyCanvas.isNearlyEqual(color.g, previousColor.g) || !DopesheetKeyCanvas.isNearlyEqual(color.b, previousColor.b);
                            }
                        } else if (timelineType == DeformTimeline.class) {
                            valueChanged = !previousKey.deformOffsets.epsilonEquals(animKey.deformOffsets, 1.0E-4f);
                        } else if (timelineType == RotateTimeline.class) {
                            valueChanged = !DopesheetKeyCanvas.isNearlyEqual(previousKey.getAngle(), animKey.getAngle());
                        } else if (timelineType == TranslateTimeline.class || timelineType == ScaleTimeline.class || timelineType == ShearTimeline.class) {
                            valueChanged = !DopesheetKeyCanvas.isNearlyEqual(previousKey.getValueX(), animKey.getValueX()) || !DopesheetKeyCanvas.isNearlyEqual(previousKey.getValueY(), animKey.getValueY());
                        } else if (timelineType == IkConstraintTimeline.class) {
                            boolean flagsChanged = previousKey.getBendDirection() != animKey.getBendDirection() || previousKey.isStretch() != animKey.isStretch() || previousKey.isCompress() != animKey.isCompress();
                            boolean mixChanged = !DopesheetKeyCanvas.isNearlyEqual(previousKey.getMix(), animKey.getMix()) || !DopesheetKeyCanvas.isNearlyEqual(previousKey.getSoftness(), animKey.getSoftness());
                            valueChanged = flagsChanged || mixChanged;
                            if (flagsChanged && !mixChanged) {
                                curveType = CurveType.stepped;
                            }
                        } else if (timelineType == TransformConstraintTimeline.class) {
                            valueChanged = !DopesheetKeyCanvas.isNearlyEqual(previousKey.getRotateMix(), animKey.getRotateMix()) || !DopesheetKeyCanvas.isNearlyEqual(previousKey.getTranslateMix(), animKey.getTranslateMix()) || !DopesheetKeyCanvas.isNearlyEqual(previousKey.getScaleMix(), animKey.getScaleMix()) || !DopesheetKeyCanvas.isNearlyEqual(previousKey.getShearMix(), animKey.getShearMix());
                        } else if (timelineType == PathConstraintPositionTimeline.class) {
                            valueChanged = !DopesheetKeyCanvas.isNearlyEqual(previousKey.getPathValue(), animKey.getPathValue());
                        } else if (timelineType == PathConstraintSpacingTimeline.class) {
                            valueChanged = !DopesheetKeyCanvas.isNearlyEqual(previousKey.getPathValue(), animKey.getPathValue());
                        } else if (timelineType == PathConstraintMixTimeline.class) {
                            valueChanged = !DopesheetKeyCanvas.isNearlyEqual(previousKey.getRotateMix(), animKey.getRotateMix()) || !DopesheetKeyCanvas.isNearlyEqual(previousKey.getTranslateMix(), animKey.getTranslateMix());
                        }
                        if (!valueChanged) continue;
                        batch.setColor(this.selectedKeys.contains(previousKey) ? selectedCurveColor : curveColor);
                        float previousX = Math.round(this.dopesheetTimeline.frameToX(previousKey.time));
                        if (curveType == CurveType.curve) {
                            this.dopesheetKeyLineDrawable.draw(batch, previousX + 2.0f, rowY + halfRowHeight - 4.0f, animKey.canvasX - previousX - 5.0f, 9.0f);
                            continue;
                        }
                        if (curveType == CurveType.linear) {
                            this.linearLineDrawable.draw(batch, previousX + 2.0f, rowY + halfRowHeight, animKey.canvasX - previousX - 5.0f, 1.0f);
                            continue;
                        }
                        this.dopesheetKeyLineDashedDrawable.draw(batch, previousX + 3.0f, rowY + halfRowHeight, animKey.canvasX - previousX - 6.0f, 1.0f);
                    }
                }
            }
            batch.setColor(Color.WHITE);
        }
        batch.end();
        float lineX = Math.round(this.dopesheetTimeline.frameToX(this.dopesheetTimeline.currentFrame));
        shapes.begin(ShapeType.Line);
        shapes.setColor(durationLineColor);
        lineX = Math.round(this.dopesheetTimeline.frameToX(EditorGlobals.editor.getMaxAnimationDuration()));
        shapes.line(lineX, 0.0f, lineX, canvasHeight);
        shapes.setColor(UiTheme.current().dopesheet.playheadNeedle);
        lineX = Math.round(this.dopesheetTimeline.frameToX(this.dopesheetTimeline.currentFrame));
        shapes.line(lineX, 0.0f, lineX, canvasHeight);
        if (this.isOffsetting || this.offsetWrapKeys.notEmpty()) {
            shapes.setColor(durationLineColor);
            lineX = Math.round(this.dopesheetTimeline.frameToX(this.offsetFrame));
            shapes.line(lineX, 0.0f, lineX, canvasHeight);
        }
        shapes.end();
        if (!this.isClickPending) {
            for (DopesheetSelectionBox selectionBox : this.selectionBoxes) {
                float itemHeight = EditorGlobals.advancedPrefs.dopesheetItemHeight;
                selectionBox.boxLeft = Math.round(selectionBox.keyCanvas.dopesheetTimeline.frameToX(selectionBox.startTime));
                selectionBox.boxRight = Math.round(selectionBox.keyCanvas.dopesheetTimeline.frameToX(selectionBox.endTime));
                if (selectionBox.boxLeft > selectionBox.boxRight) {
                    float swap = selectionBox.boxRight;
                    selectionBox.boxRight = selectionBox.boxLeft;
                    selectionBox.boxLeft = swap;
                }
                selectionBox.boxBottom = Math.round(selectionBox.startY + selectionBox.keyCanvas.getY() + selectionBox.keyCanvas.getHeight() - selectionBox.canvasHeight);
                selectionBox.boxTop = Math.round(selectionBox.boxBottom + selectionBox.endY - selectionBox.startY);
                if (selectionBox.boxBottom > selectionBox.boxTop) {
                    float swap = selectionBox.boxTop;
                    selectionBox.boxTop = selectionBox.boxBottom;
                    selectionBox.boxBottom = swap;
                }
                if (selectionBox.endY > selectionBox.startY) {
                    selectionBox.boxBottom -= itemHeight;
                }
                if (Math.abs(selectionBox.boxBottom - selectionBox.boxTop) < 1.0E-5f) {
                    selectionBox.boxBottom -= itemHeight;
                }
                float boxWidth = selectionBox.boxRight - selectionBox.boxLeft;
                float boxHeight = selectionBox.boxTop - selectionBox.boxBottom;
                if (boxWidth >= 0.0f && boxWidth < 3.0f) {
                    boxWidth = 3.0f;
                } else if (boxWidth < 0.0f && boxWidth > -3.0f) {
                    boxWidth = -3.0f;
                }
                Gdx.gl.glEnable(GL20.GL_BLEND);
                ShapeRenderer boxShapes = EditorGlobals.viewport.shapeRenderer;
                boxShapes.setColor(selectionFillColor);
                boxShapes.begin(ShapeType.Filled);
                boxShapes.rect(selectionBox.boxLeft, selectionBox.boxBottom, boxWidth, boxHeight);
                boxShapes.end();
                boxShapes.setColor(selectionBorderColor);
                boxShapes.begin(ShapeType.Line);
                boxShapes.rect(selectionBox.boxLeft, selectionBox.boxBottom, boxWidth, boxHeight);
                boxShapes.end();
            }
        }
        batch.begin();
        float keyHeightPad = rowHeight >= 23.0f ? -5.0f : -1.0f;
        float keyYOffset = rowHeight >= 23.0f ? 3.0f : 1.0f;
        Drawable selectedKeyDrawable = rowHeight >= 23.0f ? this.keySelectedDrawable : this.keySmallSelectedDrawable;
        Drawable normalKeyDrawable = rowHeight >= 23.0f ? this.keyDrawable : this.keySmallDrawable;
        for (int j = 0; j < groupCount; ++j) {
            TimelineGroupModel drawGroup = (TimelineGroupModel)groups[j];
            if (drawGroup.summaryKeys.isEmpty()) continue;
            int activeKeyCount = drawGroup.visibleGroupKeys.size;
            Object[] groupKeys = drawGroup.visibleGroupKeys.items;
            Object[] timelines = drawGroup.timelines.items;
            int timelineCount = drawGroup.timelines.size;
            float groupY = 0.0f;
            if (activeKeyCount > 0) {
                groupY = ((AnimationKey)groupKeys[0]).canvasY;
            } else {
                for (int itemIndex = 0; itemIndex < timelineCount; ++itemIndex) {
                    TimelineModel timeline = (TimelineModel)timelines[itemIndex];
                    if (timeline.isVisible() && filterPanel.isTimelineShown(timeline.timelineClass)) {
                        groupY = timeline.keys.first().canvasY;
                        break;
                    }
                }
            }
            if (groupY < minRowY) break;
            if (groupY <= maxRowY) {
                for (int itemIndex = 0; itemIndex < activeKeyCount; ++itemIndex) {
                    AnimationKey groupKey = (AnimationKey)groupKeys[itemIndex];
                    if (!(groupKey.time < firstVisibleFrame)) {
                        if (!(groupKey.time > lastVisibleFrame)) {
                            Drawable outlineDrawable = normalKeyDrawable;
                            if (this.draggedKeys.isEmpty() && this.hoveredKey == groupKey) {
                                outlineDrawable = selectedKeyDrawable;
                            } else if (groupKey.allChildrenSelected) {
                                outlineDrawable = selectedKeyDrawable;
                            }
                            float keyHeight = EditorGlobals.advancedPrefs.dopesheetItemHeight;
                            if (groupKey.timelineGroupModel.isTimelineType(EventTimeline.class)) {
                                this.keyTypeDrawables[9].draw(batch, groupKey.canvasX - 3.0f, groupKey.canvasY + keyYOffset, 5.0f, keyHeight + keyHeightPad);
                            } else if (groupKey.visibleChildType >= 0) {
                                this.keyTypeDrawables[groupKey.visibleChildType].draw(batch, groupKey.canvasX - 3.0f, groupKey.canvasY + keyYOffset, 5.0f, keyHeight + keyHeightPad);
                            } else {
                                this.mixedKeyDrawable.draw(batch, groupKey.canvasX - 3.0f, groupKey.canvasY + keyYOffset, 5.0f, keyHeight + keyHeightPad);
                            }
                            outlineDrawable.draw(batch, groupKey.canvasX - 3.0f, groupKey.canvasY + keyYOffset - 1.0f, 5.0f, keyHeight + keyHeightPad + 2.0f);
                            continue;
                        }
                        break;
                    }
                }
            } else if (groupY - rowHeight * timelineCount > maxRowY) continue;
            if (!drawGroup.expanded) continue;
            for (int itemIndex = 0; itemIndex < timelineCount; ++itemIndex) {
                TimelineModel timeline = (TimelineModel)timelines[itemIndex];
                if (!timeline.isVisible() || !filterPanel.isTimelineShown(timeline.timelineClass)) continue;
                Object[] rowKeys = timeline.keys.items;
                int rowKeyCount = timeline.keys.size;
                for (int k = 0; k < rowKeyCount; ++k) {
                    AnimationKey rowKey = (AnimationKey)rowKeys[k];
                    boolean hasAudio = timeline.event != null && timeline.event.hasAudioPath() && timeline.event.audioFile != null && timeline.event.audioFile.getDuration() > 0.0f;
                    if (rowKey.time < firstVisibleFrame && !hasAudio) continue;
                    if (rowKey.time > lastVisibleFrame) break;
                    Drawable fillDrawable = timeline.timelineClass == AttachmentTimeline.class && rowKey.attachmentModel == null ? this.emptyAttachmentDrawable : this.keyTypeDrawables[DopesheetKeyCanvas.getTimelineTypeIndex(timeline)];
                    if (hasAudio) {
                        float audioFrames = timeline.event.audioFile.getDuration() * EditorGlobals.editor.project.fps;
                        if (rowKey.time + audioFrames > firstVisibleFrame) {
                            float audioStartX = Math.round(this.dopesheetTimeline.frameToX(rowKey.time));
                            fillDrawable.draw(batch, audioStartX, Math.round(rowKey.canvasY + rowHeight / 2.0f), audioFrames * this.dopesheetTimeline.frameWidth, 2.0f);
                        }
                        if (rowKey.time < firstVisibleFrame) continue;
                    }
                    fillDrawable.draw(batch, rowKey.canvasX - 3.0f, rowKey.canvasY + keyYOffset, 5.0f, rowHeight + keyHeightPad);
                    Drawable borderDrawable = normalKeyDrawable;
                    if (this.hoveredKey != null && this.hoveredKey.timelineGroupModel == drawGroup && (this.hoveredKey.timeline == timeline || this.hoveredKey.timeline == null) && this.hoveredKey.time == rowKey.time) {
                        borderDrawable = selectedKeyDrawable;
                    } else if (this.selectedKeys.contains(rowKey)) {
                        borderDrawable = selectedKeyDrawable;
                    }
                    borderDrawable.draw(batch, rowKey.canvasX - 3.0f, rowKey.canvasY + keyYOffset - 1.0f, 5.0f, rowHeight + keyHeightPad + 2.0f);
                }
            }
        }
        this.scrollpaneVertFadeDarkDrawable.draw(batch, this.getWidth() - 3.0f, 0.0f, 3.0f, this.dopesheet.scrollPane.getHeight());
        batch.setColor(EditorGlobals.tempColorMain.set(1.0f, 1.0f, 1.0f, MathUtils.clamp(-this.dopesheetTimeline.scrollX / this.dopesheetTimeline.frameWidth, 0.0f, 1.0f) * 0.5f));
        this.dopesheetFadeDrawable.draw(batch, this.getX(), 0.0f, 8.0f, this.dopesheet.scrollPane.getHeight());
    }

    private static boolean isNearlyEqual(float valueA, float valueB) {
        return Math.abs(valueA - valueB) < 1.0E-4f;
    }

    public static int getTimelineTypeIndex(TimelineModel timelineModel) {
        Class<?> timelineClass = timelineModel.timelineClass;
        if (timelineClass == RotateTimeline.class) {
            return 0;
        }
        if (timelineClass == TranslateTimeline.class) {
            return 1;
        }
        if (timelineClass == ScaleTimeline.class) {
            return 2;
        }
        if (timelineClass == ShearTimeline.class) {
            return 3;
        }
        if (timelineClass == AttachmentTimeline.class) {
            return 4;
        }
        if (timelineClass == TwoColorTimeline.class) {
            return 5;
        }
        if (timelineClass == EventTimeline.class) {
            return 9;
        }
        if (timelineClass == DrawOrderTimeline.class) {
            return 10;
        }
        if (timelineClass == DeformTimeline.class) {
            return 11;
        }
        if (timelineClass == IkConstraintTimeline.class) {
            return 12;
        }
        if (timelineClass == TransformConstraintTimeline.class) {
            return 13;
        }
        if (timelineClass == PathConstraintPositionTimeline.class) {
            return 6;
        }
        if (timelineClass == PathConstraintSpacingTimeline.class) {
            return 7;
        }
        if (timelineClass == PathConstraintMixTimeline.class) {
            return 8;
        }
        throw new RuntimeException("Unknown item type: " + timelineModel.timelineClass);
    }

    @Override
    public float getPrefHeight() {
        return this.dopesheet.itemList.getPrefHeight();
    }

    public void copyKeys() {
        if (this.selectedKeys.isEmpty()) {
            return;
        }
        float minTime = Integer.MAX_VALUE;
        for (AnimationKey key : this.selectedKeys) {
            minTime = Math.min(minTime, key.time);
        }
        for (DopesheetSelectionBox box : this.selectionBoxes) {
            minTime = Math.min(minTime, box.startTime);
        }
        EditorGlobals.editor.copiedKeys.clear();
        for (AnimationKey sourceKey : this.selectedKeys) {
            AnimationKey copy = new AnimationKey(sourceKey, sourceKey.timelineGroupModel, sourceKey.timeline);
            copy.time -= minTime;
            EditorGlobals.editor.copiedKeys.add(copy);
        }
    }

    public void deleteSelectedKeys() {
        UndoManager.beginGroup();
        UnstableOrderedSet<TimelineGroupModel> modifiedGroups = new UnstableOrderedSet<>();
        UnstableOrderedSet<AnimationKey> keysToDelete = new UnstableOrderedSet<>();
        keysToDelete.addAll(this.selectedKeys);
        for (AnimationKey key : keysToDelete) {
            this.deleteKey(key, modifiedGroups);
        }
        for (AnimationKey key : keysToDelete) {
            this.forgetKey(key);
        }
        for (TimelineGroupModel group : modifiedGroups) {
            group.refreshTimeline();
        }
        this.pruneInvalidSelection();
        this.clearSelection();
        this.dopesheet.itemList.rebuildRows();
        this.dopesheet.refresh();
        EditorGlobals.editor.updateAllSkeletons();
        EditorGlobals.editor.selectionMgr.selectionBox.onSelectionCleared();
    }

    public boolean pasteKeys() {
        try {
            boolean pasted;
            if (EditorGlobals.editor.copiedKeys.isEmpty()) {
                pasted = false;
            } else {
                this.offsetWrapKeys.clear();
                UndoManager.beginGroup();
                AnimationModel animation = EditorGlobals.editor.copiedKeys.first().timelineGroupModel.animation.skeleton.getSelectedAnimation(true);
                OrderedSet<ItemTreeNode> selectedNodes = EditorGlobals.tree.uiSelection.items();
                Object treeSelection = selectedNodes.size == 1 ? selectedNodes.first().getValue() : null;
                Object selectedObject = EditorGlobals.editor.selectionMgr.selected.size == 1 ? EditorGlobals.editor.selectionMgr.selected.orderedItems().first() : null;
                UnstableOrderedSet<TimelineGroupModel> modifiedGroups = new UnstableOrderedSet<>();
                BoneModel bone = SelectionBox.resolveBone(selectedObject);
                if (bone != null && bone.skeleton != animation.skeleton) {
                    bone = null;
                }
                if (bone != null) {
                    BoneModel keysBone = null;
                    for (AnimationKey key : EditorGlobals.editor.copiedKeys) {
                        if (keysBone == null) {
                            keysBone = key.timelineGroupModel.bone;
                        }
                        if (keysBone != key.timelineGroupModel.bone) {
                            bone = null;
                            break;
                        }
                        if (bone == null || key.timelineGroupModel.bone == null) continue;
                        Class<?> timelineClass = key.timeline.timelineClass;
                        if (timelineClass != RotateTimeline.class && timelineClass != ScaleTimeline.class && timelineClass != TranslateTimeline.class && timelineClass != ShearTimeline.class && timelineClass != TwoColorTimeline.class && timelineClass != IkConstraintTimeline.class && timelineClass != TransformConstraintTimeline.class && timelineClass != PathConstraintPositionTimeline.class && timelineClass != PathConstraintSpacingTimeline.class && timelineClass != PathConstraintMixTimeline.class && key.timelineGroupModel.bone == bone) continue;
                    }
                }
                SlotModel targetSlot = SelectionBox.findSlot(treeSelection);
                if (targetSlot != null && targetSlot.skeleton != animation.skeleton) {
                    targetSlot = null;
                }
                if (targetSlot != null) {
                    SlotModel keysSlot = null;
                    for (AnimationKey key : EditorGlobals.editor.copiedKeys) {
                        if (key.timeline.slot == null) continue;
                        if (keysSlot == null) {
                            keysSlot = key.timeline.slot;
                        }
                        if (keysSlot != key.timeline.slot) {
                            targetSlot = null;
                            break;
                        }
                        Class<?> timelineClass = key.timeline.timelineClass;
                        if (timelineClass != TwoColorTimeline.class && timelineClass != DeformTimeline.class) {
                            targetSlot = null;
                            break;
                        }
                    }
                }
                Object pickTarget = SelectionBox.resolvePickTarget(selectedObject, false);
                VertexAttachmentModel vertexAttachment = pickTarget instanceof VertexAttachmentModel ? (VertexAttachmentModel)pickTarget : null;
                if (vertexAttachment != null && vertexAttachment.getActiveSkeleton() != animation.skeleton) {
                    vertexAttachment = null;
                }
                if (vertexAttachment != null) {
                    VertexAttachmentModel keysAttachment = null;
                    for (AnimationKey copiedDeformKey : EditorGlobals.editor.copiedKeys) {
                        if (copiedDeformKey.timeline.timelineClass != DeformTimeline.class) continue;
                        if (keysAttachment == null) {
                            keysAttachment = copiedDeformKey.timeline.targetAttachment;
                        }
                        if (keysAttachment != copiedDeformKey.timeline.targetAttachment) {
                            vertexAttachment = null;
                            break;
                        }
                    }
                    if (vertexAttachment instanceof MeshAttachmentModel && ((MeshAttachmentModel)vertexAttachment).inheritDeform) {
                        vertexAttachment = ((MeshAttachmentModel)vertexAttachment).parentMesh;
                    }
                    if (vertexAttachment != null) {
                        for (AnimationKey copiedVertexKey : EditorGlobals.editor.copiedKeys) {
                            if (copiedVertexKey.timeline.timelineClass == DeformTimeline.class && copiedVertexKey.deformOffsets.size != vertexAttachment.weights.floatItems.size) {
                                vertexAttachment = null;
                                break;
                            }
                        }
                    }
                }
                IkConstraintModel ikConstraint = null;
                if (treeSelection instanceof IkConstraintModel) {
                    ikConstraint = (IkConstraintModel)treeSelection;
                } else {
                    BoneModel selectedBone = SelectionBox.resolveBone(treeSelection);
                    if (selectedBone != null) {
                        if (selectedBone.constrainingIkConstraints.size == 1 && selectedBone.targetingIkConstraints.isEmpty()) {
                            ikConstraint = selectedBone.constrainingIkConstraints.first();
                        }
                        if (selectedBone.constrainingIkConstraints.isEmpty() && selectedBone.targetingIkConstraints.size == 1) {
                            ikConstraint = selectedBone.targetingIkConstraints.first();
                        }
                    }
                }
                if (ikConstraint != null && ikConstraint.skeleton != animation.skeleton) {
                    ikConstraint = null;
                }
                if (ikConstraint != null) {
                    IkConstraintModel keysIkConstraint = null;
                    for (AnimationKey copiedIkKey : EditorGlobals.editor.copiedKeys) {
                        if (copiedIkKey.timeline.timelineClass != IkConstraintTimeline.class) continue;
                        if (keysIkConstraint == null) {
                            keysIkConstraint = copiedIkKey.timeline.ikConstraint;
                        }
                        if (keysIkConstraint != copiedIkKey.timeline.ikConstraint) {
                            ikConstraint = null;
                            break;
                        }
                    }
                }
                PathConstraintModel pathConstraint = null;
                if (treeSelection instanceof PathConstraintModel) {
                    pathConstraint = (PathConstraintModel)treeSelection;
                } else {
                    BoneModel selectedBone = SelectionBox.resolveBone(treeSelection);
                    if (selectedBone != null && selectedBone.constrainingPathConstraints.size == 1) {
                        pathConstraint = selectedBone.constrainingPathConstraints.first();
                    }
                }
                if (pathConstraint != null && pathConstraint.skeleton != animation.skeleton) {
                    pathConstraint = null;
                }
                if (pathConstraint != null) {
                    PathConstraintModel keysPathConstraint = null;
                    for (AnimationKey copiedPathKey : EditorGlobals.editor.copiedKeys) {
                        if (copiedPathKey.timeline.timelineClass != PathConstraintPositionTimeline.class && copiedPathKey.timeline.timelineClass != PathConstraintSpacingTimeline.class && copiedPathKey.timeline.timelineClass != PathConstraintMixTimeline.class) continue;
                        if (keysPathConstraint == null) {
                            keysPathConstraint = copiedPathKey.timeline.pathConstraint;
                        }
                        if (keysPathConstraint != copiedPathKey.timeline.pathConstraint) {
                            pathConstraint = null;
                            break;
                        }
                    }
                }
                TransformConstraintModel transformConstraint = null;
                if (treeSelection instanceof TransformConstraintModel) {
                    transformConstraint = (TransformConstraintModel)treeSelection;
                } else {
                    BoneModel selectedBone = SelectionBox.resolveBone(treeSelection);
                    if (selectedBone != null) {
                        if (selectedBone.constrainingTransformConstraints.size == 1 && selectedBone.targetingTransformConstraints.isEmpty()) {
                            transformConstraint = selectedBone.constrainingTransformConstraints.first();
                        }
                        if (selectedBone.constrainingTransformConstraints.isEmpty() && selectedBone.targetingTransformConstraints.size == 1) {
                            transformConstraint = selectedBone.targetingTransformConstraints.first();
                        }
                    }
                }
                if (transformConstraint != null && transformConstraint.skeleton != animation.skeleton) {
                    transformConstraint = null;
                }
                if (transformConstraint != null) {
                    TransformConstraintModel keysTransformConstraint = null;
                    for (AnimationKey copiedTransformKey : EditorGlobals.editor.copiedKeys) {
                        if (copiedTransformKey.timeline.timelineClass != TransformConstraintTimeline.class) continue;
                        if (keysTransformConstraint == null) {
                            keysTransformConstraint = copiedTransformKey.timeline.transformConstraint;
                        }
                        if (keysTransformConstraint != copiedTransformKey.timeline.transformConstraint) {
                            transformConstraint = null;
                            break;
                        }
                    }
                }
                boolean anyPasted = false;
                for (AnimationKey copiedKey : EditorGlobals.editor.copiedKeys) {
                    SlotModel keySlot = copiedKey.timeline.slot;
                    BoneModel keyBone = copiedKey.timelineGroupModel.bone;
                    VertexAttachmentModel keyAttachment = copiedKey.timeline.targetAttachment;
                    IkConstraintModel keyIkConstraint = copiedKey.timeline.ikConstraint;
                    TransformConstraintModel keyTransformConstraint = copiedKey.timeline.transformConstraint;
                    PathConstraintModel keyPathConstraint = copiedKey.timeline.pathConstraint;
                    Class<?> timelineClass = copiedKey.timeline.timelineClass;
                    if (timelineClass == EventTimeline.class) {
                        EditorGlobals.editor.activeAnimationsDirty = true;
                        keyBone = null;
                        keySlot = null;
                    } else if (timelineClass == DrawOrderTimeline.class) {
                        keyBone = null;
                        keySlot = null;
                    } else if (timelineClass == RotateTimeline.class || timelineClass == TranslateTimeline.class || timelineClass == ScaleTimeline.class || timelineClass == ShearTimeline.class) {
                        if (bone != null) {
                            keyBone = bone;
                        }
                    } else if (timelineClass == TwoColorTimeline.class) {
                        if (targetSlot != null) {
                            keySlot = targetSlot;
                        }
                        keyBone = keySlot.bone;
                    } else if (timelineClass != AttachmentTimeline.class) {
                        if (timelineClass == DeformTimeline.class) {
                            if (vertexAttachment != null) {
                                keyAttachment = vertexAttachment;
                                keySlot = vertexAttachment.slot;
                                keyBone = keySlot.bone;
                            }
                        } else if (timelineClass == IkConstraintTimeline.class) {
                            if (ikConstraint != null) {
                                keyIkConstraint = ikConstraint;
                                keyBone = ikConstraint.targetBone;
                            }
                        } else if (timelineClass == TransformConstraintTimeline.class) {
                            if (transformConstraint != null) {
                                keyTransformConstraint = transformConstraint;
                                keyBone = transformConstraint.targetBone;
                            }
                        } else if ((timelineClass == PathConstraintPositionTimeline.class || timelineClass == PathConstraintSpacingTimeline.class || timelineClass == PathConstraintMixTimeline.class) && pathConstraint != null) {
                            keyPathConstraint = pathConstraint;
                            keyBone = pathConstraint.targetSlot.bone;
                        }
                    }
                    if (SlotTimeline.class.isAssignableFrom(timelineClass) && !animation.skeleton.slots.contains(keySlot, true) || BoneTimeline.class.isAssignableFrom(timelineClass) && !animation.skeleton.bones.contains(keyBone, true) || EventTimeline.class.isAssignableFrom(timelineClass) && !animation.skeleton.events.contains(copiedKey.timeline.event, true)) continue;
                    AnimationKey pastedKey = new AnimationKey(copiedKey, copiedKey.timelineGroupModel, copiedKey.timeline);
                    pastedKey.time += this.dopesheet.timeline.currentFrame;
                    pastedKey.timeline = animation.getOrCreateTimeline(keyBone, keySlot, pastedKey.timeline.event, keyAttachment, keyIkConstraint, keyTransformConstraint, keyPathConstraint, pastedKey.timeline.timelineClass);
                    pastedKey.timelineGroupModel = pastedKey.timeline.timelineGroup;
                    if (copiedKey.eventKey != null) {
                        pastedKey.eventKey = new EventKey(copiedKey.eventKey, pastedKey.timelineGroupModel);
                    }
                    pastedKey.timeline.insertKey(pastedKey, true);
                    modifiedGroups.add(pastedKey.timelineGroupModel);
                    anyPasted = true;
                }
                if (!anyPasted) {
                    pasted = false;
                } else {
                    this.logPaste();
                    for (TimelineGroupModel group : modifiedGroups) {
                        group.refreshTimeline();
                    }
                    this.dopesheet.itemList.rebuildRows();
                    this.dopesheet.refresh();
                    EditorGlobals.editor.updateAllSkeletons();
                    EditorGlobals.editor.selectionMgr.selectionBox.onSelectionCleared();
                    pasted = true;
                }
            }
            return pasted;
        }
        catch (RuntimeException e) {
            this.logPaste();
            throw e;
        }
    }

    private void logPaste() {
        StringBuilder stringBuilder = new StringBuilder();
        UnstableOrderedSet<Class<?>> loggedClasses = new UnstableOrderedSet<>();
        for (AnimationKey key : EditorGlobals.editor.copiedKeys) {
            if (loggedClasses.contains(key.timeline.timelineClass)) continue;
            if (loggedClasses.size >= 5) {
                stringBuilder.append("...");
                break;
            }
            loggedClasses.add(key.timeline.timelineClass);
            if (stringBuilder.length() != 0) {
                stringBuilder.append(",");
            }
            stringBuilder.append(key.timeline.timelineClass.getName());
        }
        DiagnosticContext.addBreadcrumb("paste|keys|" + EditorGlobals.editor.copiedKeys.size + " [" + stringBuilder + "]");
    }

    public void clearSelection() {
        if (this.selectedKeys.notEmpty()) {
            this.selectedKeys.clear(1024);
        }
        this.selectedGroupKeys.clear(1024);
        this.selectionBoxes.clear();
        this.refreshKeyState();
        this.hoveredKey = null;
        this.isOverSelectionBox = false;
        this.syncItemListSelection();
    }

    public void refreshKeys() {
        for (AnimationKey key : this.selectedKeys.iterator().toArray()) {
            if (this.isKeyValid(key)) continue;
            this.deselectKey(key);
        }
        for (SelectedGroupKey groupKey : this.selectedGroupKeys.iterator().toArray()) {
            if (this.isKeyValid(groupKey.animationKey)) continue;
            this.selectedGroupKeys.remove(groupKey);
        }
        this.selectionBoxes.clear();
        this.refreshKeyState();
        this.hoveredKey = null;
        this.isOverSelectionBox = false;
        this.syncItemListSelection();
    }

    private boolean isKeyValid(AnimationKey key) {
        TimelineGroupModel group = key.timelineGroupModel;
        return EditorGlobals.editor.project.skeletons.contains(group.animation.skeleton, true) && group.animation.skeleton.animations.contains(group.animation, true) && group.animation.timelineGroups.contains(group, true) && group.timelines.contains(key.timeline, true) && key.timeline.keys.contains(key, true);
    }

    boolean isValueTimeline(Class<?> timelineClass) {
        return timelineClass == ScaleTimeline.class || timelineClass == RotateTimeline.class || timelineClass == TranslateTimeline.class || timelineClass == ShearTimeline.class || timelineClass == TwoColorTimeline.class || timelineClass == DeformTimeline.class || timelineClass == IkConstraintTimeline.class || timelineClass == TransformConstraintTimeline.class || timelineClass == PathConstraintPositionTimeline.class || timelineClass == PathConstraintSpacingTimeline.class || timelineClass == PathConstraintMixTimeline.class;
    }

    static final class DopesheetGroupKeysBackup {
        TimelineGroupModel timelineGroupModel;
        Array<TimelineKeysBackup> timelineBackups = new Array<>();
    }
}
