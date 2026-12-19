package com.ownProject.rigflow.editor.dopesheet;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Event;
import com.badlogic.gdx.scenes.scene2d.Group;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.Touchable;
import com.badlogic.gdx.scenes.scene2d.actions.Actions;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.VerticalGroup;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Payload;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Source;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Target;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Scaling;
import com.badlogic.gdx.utils.SnapshotArray;
import com.ownProject.rigflow.editor.action.EditorActionManager;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.BoundingBoxAttachmentModel;
import com.ownProject.rigflow.editor.model.ClippingAttachmentModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.ModelComparator;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.properties.constraint.PathConstraintIconDrawable;
import com.ownProject.rigflow.editor.runtime.animation.AttachmentTimeline;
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
import com.ownProject.rigflow.editor.runtime.animation.TransformConstraintTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TwoColorTimeline;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.widget.EditorDragScrollListener;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.viewport.BoneIconDrawable;
import java.util.Comparator;

public final class DopesheetItemList extends VerticalGroup {
    Dopesheet dopesheet;
    public final Array<TimelineGroupModel> timelineGroups = new Array<>(32);
    private Array<TimelineGroupModel> pendingGroups = new Array<>(32);
    private Array<TimelineGroupModel> orderedGroups = new Array<>(32);
    private final Array<Object> currentSelection = new Array<>();
    private Array<Object> lastSelection = new Array<>();
    private Array<SkeletonModel> skeletons = new Array<>();
    private final Rectangle boundsRect;
    float maxPrefWidth = -1.0f;
    private boolean isWidthFrozen;
    EditorDragScrollListener dragScrollListener;

    public DopesheetItemList(Dopesheet dopesheet) {
        this.dopesheet = dopesheet;
        this.boundsRect = new Rectangle();
        this.boundsRect.x = 0.0f;
        this.boundsRect.width = Integer.MAX_VALUE;
        this.setCullingArea(this.boundsRect);
        this.padTop(-1.0f).padBottom(1.0f).padRight(5.0f).grow().left();
        EditorGlobals.ui.dragAndDrop.addSource(new Source(this) {
            @Override
            public Payload dragStart(InputEvent inputEvent, float x, float y, int pointer) {
                Actor actor = inputEvent.getTarget();
                Group parent = actor.getParent();
                while (parent != DopesheetItemList.this) {
                    if (parent == null) {
                        return null;
                    }
                    actor = parent;
                    parent = actor.getParent();
                }
                if (!(actor.getUserObject() instanceof TimelineGroupModel)) {
                    return null;
                }
                EditorGlobals.ui.dragAndDrop.cancelTouchFocusExcept(this);
                if (dragScrollListener == null) {
                    dragScrollListener = new EditorDragScrollListener(dopesheet.scrollPane);
                }
                dragScrollListener.dragStart(inputEvent, x, y, pointer);
                Payload payload = new Payload();
                payload.setObject(actor);
                return payload;
            }

            @Override
            public void drag(InputEvent inputEvent, float x, float y, int pointer) {
                dragScrollListener.drag(inputEvent, x, y, pointer);
            }

            @Override
            public void dragStop(InputEvent inputEvent, float x, float y, int pointer, Payload dragPayload, Target dropTarget) {
                dragScrollListener.dragStop(inputEvent, x, y, pointer);
            }
        });
        EditorGlobals.ui.dragAndDrop.addTarget(new Target(this) {
            @Override
            public boolean drag(Source dragSource, Payload dragPayload, float x, float y, int pointer) {
                if (dragSource.getActor() != DopesheetItemList.this) {
                    return false;
                }
                Actor draggedActor = (Actor)dragPayload.getObject();
                SnapshotArray<Actor> children = getChildren();
                y += 2.0f;
                for (int j = children.size - 1; j >= 0; --j) {
                    Actor rowActors = children.get(j);
                    if (rowActors.getUserObject() != null && y > rowActors.getY() && y < rowActors.getTop()) {
                        int targetRowIndex = j;
                        if (draggedActor == rowActors) break;
                        SnapshotArray<Actor> rows = getChildren();
                        TimelineGroupModel draggedGroup = (TimelineGroupModel)draggedActor.getUserObject();
                        TimelineGroupModel userObject = (TimelineGroupModel)rowActors.getUserObject();
                        int draggedGroupIndex = timelineGroups.indexOf(draggedGroup, true);
                        int targetGroupIndex = timelineGroups.indexOf(userObject, true);
                        if (draggedGroupIndex == targetGroupIndex - 1) {
                            ++targetGroupIndex;
                            ++targetRowIndex;
                            targetRowIndex += userObject.visibleRowCount;
                        }
                        timelineGroups.insert(targetGroupIndex, draggedGroup);
                        if (targetGroupIndex < draggedGroupIndex) {
                            ++draggedGroupIndex;
                        }
                        timelineGroups.removeIndex(draggedGroupIndex);
                        int draggedRowIndex = rows.indexOf(draggedActor, true);
                        if (targetRowIndex < draggedRowIndex) {
                            for (int k = draggedGroup.visibleRowCount; k >= 0; --k) {
                                Actor movedActor = rows.get(draggedRowIndex + k);
                                rows.insert(targetRowIndex, movedActor);
                                if (targetRowIndex < draggedRowIndex) {
                                    ++draggedRowIndex;
                                }
                                rows.removeIndex(draggedRowIndex + k);
                            }
                        } else {
                            for (int k = draggedGroup.visibleRowCount; k >= 0; --k) {
                                Actor shiftedActor = rows.get(draggedRowIndex);
                                rows.insert(targetRowIndex, shiftedActor);
                                rows.removeIndex(draggedRowIndex);
                            }
                            targetRowIndex -= 1 + draggedGroup.visibleRowCount;
                        }
                        invalidate();
                        float startY = draggedActor.getY();
                        validate();
                        float endY = draggedActor.getY();
                        int rowCount = draggedGroup.visibleRowCount;
                        for (int rowOffset = 0; rowOffset <= rowCount; ++rowOffset) {
                            Actor actor = rows.get(targetRowIndex + rowOffset);
                            actor.setY(startY);
                            actor.clearActions();
                            actor.addAction(Actions.moveTo(actor.getX(), endY, 0.2f, Interpolation.pow2Out));
                            startY -= EditorGlobals.advancedPrefs.dopesheetItemHeight;
                            endY -= EditorGlobals.advancedPrefs.dopesheetItemHeight;
                        }
                        break;
                    }
                }
                return true;
            }

            @Override
            public void drop(Source dragSource, Payload dragPayload, float x, float y, int pointer) {
            }
        });
    }

    @Override
    public float getMinHeight() {
        return 0.0f;
    }

    @Override
    public float getMinWidth() {
        return this.getPrefWidth();
    }

    @Override
    public float getPrefWidth() {
        if (!this.isWidthFrozen) {
            this.maxPrefWidth = Math.max(this.maxPrefWidth, super.getPrefWidth());
        }
        return this.maxPrefWidth;
    }

    public void setWidthFrozen(boolean frozen) {
        this.isWidthFrozen = frozen;
        if (!frozen) {
            this.invalidateHierarchy();
            Gdx.graphics.requestRendering();
        }
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        batch.end();
        ShapeRenderer shapeRenderer = EditorGlobals.viewport.shapeRenderer;
        shapeRenderer.setTransformMatrix(batch.getTransformMatrix());
        shapeRenderer.translate(0.375f, 0.375f, 0.0f);
        shapeRenderer.setProjectionMatrix(batch.getProjectionMatrix());
        float rowWidth = this.getWidth();
        float listHeight = this.getHeight();
        float itemHeight = EditorGlobals.advancedPrefs.dopesheetItemHeight;
        float visibleTop = listHeight + itemHeight;
        float visibleBottom = -itemHeight;
        int timelineRowCount = 0;
        DopesheetFilterPanel filterPanel = this.dopesheet.dopesheetFilterPanel;
        float rowY = this.getY() + listHeight - 1.0f;
        shapeRenderer.translate(-0.375f, -0.375f, 0.0f);
        shapeRenderer.begin(ShapeType.Filled);
        Object[] groupItems = this.timelineGroups.items;
        int groupCount = this.timelineGroups.size;
        int groupIndex;
        TimelineGroupModel timelineGroup;
        for (groupIndex = 0; groupIndex < groupCount; ++groupIndex) {
            timelineGroup = (TimelineGroupModel)groupItems[groupIndex];
            float groupHeight = itemHeight;
            int visibleTimelineCount = 0;
            if (timelineGroup.expanded) {
                for (TimelineModel timeline : timelineGroup.timelines) {
                    if (!timeline.isVisible() || !filterPanel.isTimelineShown(timeline.timelineClass)) continue;
                    ++visibleTimelineCount;
                    groupHeight += itemHeight;
                }
            }
            rowY -= groupHeight;
            if (rowY <= visibleTop) {
                rowY += groupHeight;
                break;
            }
            timelineRowCount += visibleTimelineCount;
        }
        while (groupIndex < groupCount) {
            timelineGroup = (TimelineGroupModel)groupItems[groupIndex];
            rowY -= itemHeight;
            if (rowY < visibleBottom) break;
            boolean isGroupSelected = this.dopesheet.highlightedGroups.contains(timelineGroup);
            TimelineGroupModel group = timelineGroup;
            Color color = group == group.animation.summaryGroup ? Dopesheet.animationRowColor : (this.dopesheet.highlightedGroups.isEmpty() ? Dopesheet.groupRowColor : (isGroupSelected ? Dopesheet.highlightedGroupRowColor : Dopesheet.dimmedGroupRowColor));
            shapeRenderer.setColor(color);
            shapeRenderer.rect(0.0f, rowY + 1.0f, rowWidth, itemHeight - 1.0f);
            if (timelineGroup.expanded) {
                for (TimelineModel visibleTimeline : timelineGroup.timelines) {
                    if (!visibleTimeline.isVisible() || !filterPanel.isTimelineShown(visibleTimeline.timelineClass)) continue;
                    Color labelColor = UiTheme.current().textSecondary;
                    if (!isGroupSelected && this.dopesheet.highlightedTimelines.isEmpty()) {
                        color = Dopesheet.timelineRowColor;
                    } else if (this.dopesheet.highlightedTimelines.contains(visibleTimeline)) {
                        color = Dopesheet.highlightedTimelineRowColor;
                        labelColor = UiTheme.current().textPrimary;
                    } else {
                        color = Dopesheet.dimmedTimelineRowColor;
                        labelColor = Dopesheet.dimmedLabelColor;
                    }
                    shapeRenderer.setColor(color);
                    if (visibleTimeline.rowLabel != null) {
                        visibleTimeline.rowLabel.setColor(labelColor);
                    }
                    ++timelineRowCount;
                    shapeRenderer.rect(0.0f, (rowY -= itemHeight) + 1.0f, rowWidth, itemHeight - 1.0f);
                }
            }
            ++groupIndex;
        }
        shapeRenderer.end();
        shapeRenderer.translate(0.375f, 0.375f, 0.0f);
        this.boundsRect.y = -this.getY();
        this.boundsRect.height = listHeight;
        batch.begin();
        super.draw(batch, parentAlpha);
    }

    public void resetSelectionAndRebuild() {
        this.lastSelection.clear();
        this.rebuildRows();
    }

    public boolean updateLastSelection() {
        this.currentSelection.clear();
        this.currentSelection.addAll(EditorGlobals.actions.selected.orderedItems());
        if (this.currentSelection.equals(this.lastSelection)) {
            return false;
        }
        this.lastSelection.clear();
        this.lastSelection.addAll(this.currentSelection);
        return true;
    }

    public void rebuildIfSelectionChanged() {
        if (!this.dopesheet.lockToggleButton.isChecked() && (this.updateLastSelection() || this.timelineGroups.isEmpty())) {
            this.rebuildRows();
        }
    }

    public void rebuildRows() {
        if (EditorGlobals.editor.project == null) {
            return;
        }
        Array<TimelineGroupModel> previousGroups = this.timelineGroups;
        Array<TimelineGroupModel> newGroups = this.pendingGroups;
        newGroups.clear();
        for (Object item : this.lastSelection) {
            BoneModel bone = null;
            if (item instanceof BoneModel) {
                bone = (BoneModel)item;
            } else if (item instanceof VertexAttachmentModel) {
                bone = ((VertexAttachmentModel)item).slot.bone;
            }
            if (bone == null) continue;
            AnimationModel animation = bone.skeleton.getSelectedAnimation(true);
            if (animation == null) continue;
            bone.timelineGroup.animation = animation;
            TimelineGroupModel boneGroup = animation.getBoneTimelineGroup(bone);
            boolean useAnimationGroup = true;
            if (boneGroup == null) {
                useAnimationGroup = false;
            } else if (boneGroup == boneGroup.animation.summaryGroup) {
                useAnimationGroup = false;
            } else if (boneGroup.summaryKeys.isEmpty()) {
                useAnimationGroup = false;
            } else if (!boneGroup.hasVisibleTimeline()) {
                useAnimationGroup = false;
            }
            if (useAnimationGroup) {
                if (newGroups.contains(boneGroup, true)) continue;
                newGroups.removeValue(bone.timelineGroup, true);
                newGroups.add(boneGroup);
                continue;
            }
            newGroups.add(bone.timelineGroup);
        }
        AnimationModel singleAnimation = null;
        if (newGroups.isEmpty()) {
            this.skeletons.clear();
            this.skeletons.addAll((Array)EditorGlobals.actions.getSelectedSkeletons());
            if (this.skeletons.isEmpty()) {
                if (EditorGlobals.editor.project.skeletons.size == 1) {
                    this.skeletons.addAll(EditorGlobals.editor.project.skeletons);
                }
                if (this.skeletons.isEmpty()) {
                    for (AnimationModel animatedItem : EditorGlobals.editor.getSelectedAnimationsOfAnimatedSkeletons()) {
                        this.skeletons.add(animatedItem.skeleton);
                    }
                }
            }
            if (this.skeletons.size == 1) {
                singleAnimation = this.skeletons.first().getSelectedAnimation(true);
            }
            this.skeletons.reverse();
            this.skeletons.sort(new Comparator<SkeletonModel>() {
                @Override
                public int compare(SkeletonModel first, SkeletonModel second) {
                    int firstIndex = Integer.MAX_VALUE;
                    int secondIndex = Integer.MAX_VALUE;
                    int groupCount = previousGroups.size;
                    for (int index = 0; index < groupCount; ++index) {
                        if (previousGroups.get(index).animation.skeleton == first) {
                            firstIndex = index;
                            break;
                        }
                    }
                    for (int index = 0; index < groupCount; ++index) {
                        if (previousGroups.get(index).animation.skeleton == second) {
                            secondIndex = index;
                            break;
                        }
                    }
                    return firstIndex - secondIndex;
                }
            });
            for (SkeletonModel skeleton : this.skeletons) {
                AnimationModel animation = skeleton.getSelectedAnimation(true);
                if (animation == null) continue;
                for (TimelineGroupModel skeletonGroup : animation.timelineGroups) {
                    if (!skeletonGroup.isBoneGroup() || !skeletonGroup.bone.active || !skeletonGroup.bone.visible) continue;
                    if (skeletonGroup == skeletonGroup.animation.summaryGroup || skeletonGroup.summaryKeys.isEmpty() || !skeletonGroup.hasVisibleTimeline() || newGroups.contains(skeletonGroup, true)) continue;
                    newGroups.add(skeletonGroup);
                }
            }
        } else {
            Array<AnimationModel> activeAnimations = EditorGlobals.editor.getSelectedAnimationsOfAnimatedSkeletons();
            if (activeAnimations.size == 1) {
                singleAnimation = activeAnimations.first();
            }
        }
        Array<TimelineGroupModel> ordered = this.orderedGroups;
        ordered.clear();
        for (TimelineGroupModel previousGroup : previousGroups) {
            if (!previousGroup.isBoneGroup()) continue;
            if (previousGroup == previousGroup.animation.summaryGroup) continue;
            int newGroupCount = newGroups.size;
            for (int j = 0; j < newGroupCount; ++j) {
                TimelineGroupModel newGroup = newGroups.get(j);
                if (previousGroup.bone == newGroup.bone) {
                    newGroups.removeIndex(j);
                    ordered.add(newGroup);
                    break;
                }
            }
        }
        int newIndex = 0;
        int newTotal = newGroups.size;
        while (newIndex < newTotal) {
            // Insert the run of new groups of one skeleton after that skeleton's existing groups, or append it.
            SkeletonModel skeletonModel = newGroups.get(newIndex).animation.skeleton;
            int insertIndex = -1;
            int orderedCount = ordered.size;
            for (int j = 0; j < orderedCount; ++j) {
                if (ordered.get(j).animation.skeleton != skeletonModel) continue;
                while (j < orderedCount && ordered.get(j).animation.skeleton == skeletonModel) {
                    ++j;
                }
                insertIndex = j;
                break;
            }
            do {
                TimelineGroupModel newGroup = newGroups.get(newIndex);
                if (newGroup.animation.skeleton != skeletonModel) break;
                if (insertIndex == -1) {
                    ordered.add(newGroup);
                } else {
                    ordered.insert(insertIndex++, newGroup);
                }
            } while (++newIndex != newTotal);
        }
        DopesheetFilterPanel filterPanel = this.dopesheet.dopesheetFilterPanel;
        if (filterPanel.isTimelineShown(EventTimeline.class)) {
            TimelineGroupModel prevEventScanGroup = null;
            for (int j = 0; j < ordered.size; ++j) {
                TimelineGroupModel eventScanGroup = ordered.get(j);
                if (prevEventScanGroup != null && eventScanGroup.animation.skeleton != prevEventScanGroup.animation.skeleton) {
                    TimelineGroupModel eventGroup = prevEventScanGroup.animation.getEventTimelineGroup();
                    if (eventGroup != null && !ordered.contains(eventGroup, true)) {
                        EditorGlobals.sort.sort(eventGroup.timelines, ModelComparator.timelineComparator);
                        ordered.insert(j++, eventGroup);
                    }
                }
                prevEventScanGroup = eventScanGroup;
            }
            TimelineGroupModel trailingEventGroup = null;
            if (prevEventScanGroup != null) {
                trailingEventGroup = prevEventScanGroup.animation.getEventTimelineGroup();
            } else if (singleAnimation != null) {
                trailingEventGroup = singleAnimation.getEventTimelineGroup();
            }
            if (trailingEventGroup != null && !ordered.contains(trailingEventGroup, true)) {
                EditorGlobals.sort.sort(trailingEventGroup.timelines, ModelComparator.timelineComparator);
                ordered.add(trailingEventGroup);
            }
        }
        if (filterPanel.isTimelineShown(DrawOrderTimeline.class)) {
            TimelineGroupModel prevDrawOrderScanGroup = null;
            for (int j = 0; j < ordered.size; ++j) {
                TimelineGroupModel drawOrderScanGroup = ordered.get(j);
                if (prevDrawOrderScanGroup != null && drawOrderScanGroup.animation.skeleton != prevDrawOrderScanGroup.animation.skeleton) {
                    TimelineGroupModel drawOrderGroup = prevDrawOrderScanGroup.animation.getDrawOrderTimelineGroup();
                    if (drawOrderGroup != null && !ordered.contains(drawOrderGroup, true)) {
                        ordered.insert(j++, drawOrderGroup);
                    }
                }
                prevDrawOrderScanGroup = drawOrderScanGroup;
            }
            TimelineGroupModel trailingDrawOrderGroup = null;
            if (prevDrawOrderScanGroup != null) {
                trailingDrawOrderGroup = prevDrawOrderScanGroup.animation.getDrawOrderTimelineGroup();
            } else if (singleAnimation != null) {
                trailingDrawOrderGroup = singleAnimation.getDrawOrderTimelineGroup();
            }
            if (trailingDrawOrderGroup != null && !ordered.contains(trailingDrawOrderGroup, true)) {
                ordered.add(trailingDrawOrderGroup);
            }
        }
        TimelineGroupModel prevHeaderScanGroup = null;
        for (int j = 0; j < ordered.size; ++j) {
            TimelineGroupModel headerScanGroup = ordered.get(j);
            if (!(prevHeaderScanGroup != null && headerScanGroup.animation.skeleton == prevHeaderScanGroup.animation.skeleton || ordered.contains(headerScanGroup.animation.summaryGroup, true))) {
                ordered.insert(j, headerScanGroup.animation.summaryGroup);
            }
            prevHeaderScanGroup = headerScanGroup;
        }
        if (!ordered.equals(previousGroups)) {
            this.dopesheet.keyCanvas.clearSelection();
        }
        this.timelineGroups.clear();
        this.timelineGroups.addAll(ordered);
        this.clearChildren();
        for (TimelineGroupModel timelineGroup : this.timelineGroups) {
            if (timelineGroup.animation.summaryGroup == timelineGroup) {
                this.addAnimationHeaderRow(timelineGroup);
                continue;
            }
            this.addGroupRows(timelineGroup);
        }
        Gdx.graphics.requestRendering();
    }

    private void addAnimationHeaderRow(TimelineGroupModel timelineGroupModel) {
        String headerLabel = timelineGroupModel.animation.name;
        if (timelineGroupModel == timelineGroupModel.animation.summaryGroup && EditorGlobals.editor.project.skeletons.size > 1) {
            headerLabel = timelineGroupModel.animation.skeleton.name + ": " + headerLabel;
        }
        DopesheetItemListLabel dopesheetItemListLabel = new DopesheetItemListLabel(headerLabel, EditorGlobals.skin, "dopesheetOverview");
        dopesheetItemListLabel.addListener(new ClickListener() {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                AnimationModel animation = timelineGroupModel.animation;
                EditorGlobals.tree.selectItem(animation, true);
            }
        });
        this.addActor(new Container(dopesheetItemListLabel).fill().padLeft(8.0f));
    }

    private void addGroupRows(TimelineGroupModel timelineGroupModel) {
        int iconPadLeft = 18;
        int iconPadBottom = 6;
        String groupButton;
        Drawable groupIcon;
        if (timelineGroupModel.isTimelineType(EventTimeline.class)) {
            groupButton = EditorGlobals.localize("Events");
            groupIcon = EditorGlobals.skin.getDrawable("icon-eventRoot");
            iconPadLeft = 17;
            iconPadBottom = 7;
        } else if (timelineGroupModel.isTimelineType(DrawOrderTimeline.class)) {
            groupButton = EditorGlobals.localize("Draw Order#startcaps");
            groupIcon = EditorGlobals.skin.getDrawable("icon-drawOrderRoot");
            iconPadLeft = 20;
            iconPadBottom = 3;
            timelineGroupModel.expanded = false;
        } else {
            groupButton = timelineGroupModel.bone.name;
            groupIcon = new BoneIconDrawable(timelineGroupModel.bone);
        }
        DopesheetGroupRowButton dopesheetGroupRowButton = new DopesheetGroupRowButton(this, groupButton, EditorGlobals.skin, "dopesheetPlusMinus");
        dopesheetGroupRowButton.setUserObject(timelineGroupModel);
        dopesheetGroupRowButton.setChecked(!timelineGroupModel.expanded);
        dopesheetGroupRowButton.clearChildren();
        if (!timelineGroupModel.isExpandable()) {
            dopesheetGroupRowButton.add(new ImageWidget(groupIcon, Scaling.none)).padLeft(iconPadLeft + 2).padRight(iconPadBottom - 3);
            dopesheetGroupRowButton.add(dopesheetGroupRowButton.getLabel()).expandX().left().padBottom(1.0f);
        } else {
            dopesheetGroupRowButton.add(dopesheetGroupRowButton.getImage()).padLeft(7.0f).spaceRight(7.0f);
            dopesheetGroupRowButton.add(new ImageWidget(groupIcon, Scaling.none)).padLeft(-2.0f).padRight(3.0f);
            dopesheetGroupRowButton.add(dopesheetGroupRowButton.getLabel()).expandX().left().padBottom(1.0f);
            dopesheetGroupRowButton.addListener(new ClickListener(1) {
                @Override
                public void clicked(InputEvent inputEvent, float x, float y) {
                    timelineGroupModel.expanded = !timelineGroupModel.expanded;
                    dopesheet.keyCanvas.clearSelection();
                    rebuildRows();
                    dopesheet.refresh();
                }
            });
        }
        dopesheetGroupRowButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                Event event = (Event)changeEvent;
                Vector2 localPos = actor.screenToLocalCoordinates(EditorGlobals.tempVec2(Gdx.input.getX(), 0.0f));
                ImageTextButton node = dopesheetGroupRowButton;
                if (localPos.x < node.getImage().getRight() + 6.0f) {
                    if (!timelineGroupModel.isExpandable()) {
                        return;
                    }
                    timelineGroupModel.expanded = !timelineGroupModel.expanded;
                    dopesheet.keyCanvas.clearSelection();
                    rebuildRows();
                    dopesheet.refresh();
                    return;
                }
                if (timelineGroupModel.bone != null) {
                    selectBone(timelineGroupModel.bone, false, EditorGlobals.isCtrlDown(), true);
                    event.cancel();
                } else if (timelineGroupModel.isTimelineType(EventTimeline.class)) {
                    ItemTreeNode itemTreeNode = timelineGroupModel.animation.skeleton.eventsNode.getItemTreeNode(true);
                    if (itemTreeNode != null) {
                        EditorGlobals.tree.selectNode(itemTreeNode, true);
                    }
                    event.cancel();
                } else if (timelineGroupModel.isTimelineType(DrawOrderTimeline.class)) {
                    ItemTreeNode itemTreeNode = timelineGroupModel.animation.skeleton.drawOrderNode.getItemTreeNode(true);
                    if (itemTreeNode == null) {
                        itemTreeNode = timelineGroupModel.animation.skeleton.slotsNode.getItemTreeNode(true);
                    }
                    if (itemTreeNode != null) {
                        EditorGlobals.tree.selectNode(itemTreeNode, true);
                    }
                    event.cancel();
                }
            }
        });
        this.addActor(dopesheetGroupRowButton);
        timelineGroupModel.visibleRowCount = 0;
        if (timelineGroupModel.expanded) {
            DopesheetFilterPanel dopesheetFilterPanel = this.dopesheet.dopesheetFilterPanel;
            for (TimelineModel timeline : timelineGroupModel.timelines) {
                if (!timeline.isVisible()) continue;
                Class<?> timelineClass = timeline.timelineClass;
                if (!dopesheetFilterPanel.isTimelineShown(timelineClass)) continue;
                String iconName = null;
                Drawable timelineIcon = null;
                int timelinePadLeft = 19;
                iconPadBottom = 4;
                if (timelineClass == RotateTimeline.class) {
                    iconName = "icon-rotate";
                } else if (timelineClass == TranslateTimeline.class) {
                    iconName = "icon-translate";
                    ++iconPadBottom;
                } else if (timelineClass == ScaleTimeline.class) {
                    iconName = "icon-scale";
                } else if (timelineClass == ShearTimeline.class) {
                    iconName = "icon-shear";
                } else if (timelineClass == TwoColorTimeline.class) {
                    iconName = "icon-color";
                    iconPadBottom += 4;
                } else if (timelineClass == AttachmentTimeline.class) {
                    iconName = "icon-attachment";
                    iconPadBottom += 3;
                } else if (timelineClass == EventTimeline.class) {
                    iconName = timeline.event.hasAudioPath() ? "icon-event-audio" : "icon-event";
                    iconPadBottom += 2;
                    ++timelinePadLeft;
                } else if (timelineClass == DeformTimeline.class) {
                    if (timeline.targetAttachment instanceof MeshAttachmentModel) {
                        MeshAttachmentModel targetAttachment = (MeshAttachmentModel)timeline.targetAttachment;
                        iconName = targetAttachment.isLinkedMesh() ? "icon-mesh-linked" : (targetAttachment.linkedMeshes.notEmpty() ? "icon-mesh-source" : "icon-mesh");
                    } else if (timeline.targetAttachment instanceof BoundingBoxAttachmentModel) {
                        timelineIcon = new TintedIconDrawable("icon-boundingBox", timeline.targetAttachment.color);
                    } else if (timeline.targetAttachment instanceof ClippingAttachmentModel) {
                        timelineIcon = new TintedIconDrawable("icon-clipping", timeline.targetAttachment.color);
                    } else if (timeline.targetAttachment instanceof PathAttachmentModel) {
                        timelineIcon = new TintedIconDrawable("icon-path", timeline.targetAttachment.color);
                    } else {
                        throw new RuntimeException();
                    }
                    iconPadBottom += 2;
                    ++timelinePadLeft;
                } else if (timelineClass == IkConstraintTimeline.class) {
                    timelineIcon = new TintedIconDrawable("icon-constraintIK", timeline.ikConstraint.targetBone.color);
                    iconPadBottom += 2;
                    ++timelinePadLeft;
                } else if (timelineClass == TransformConstraintTimeline.class) {
                    timelineIcon = new TintedIconDrawable("icon-constraintTransform", timeline.transformConstraint.targetBone.color);
                    iconPadBottom += 2;
                    ++timelinePadLeft;
                } else if (timelineClass == PathConstraintPositionTimeline.class || timelineClass == PathConstraintSpacingTimeline.class || timelineClass == PathConstraintMixTimeline.class) {
                    timelineIcon = new PathConstraintIconDrawable(timeline.pathConstraint, false);
                    iconPadBottom += 2;
                    ++timelinePadLeft;
                } else {
                    throw new RuntimeException();
                }
                if (timelineIcon == null) {
                    timelineIcon = EditorGlobals.skin.getDrawable(iconName);
                }
                Table timelineRow = new Table(EditorGlobals.skin) {
                    @Override
                    public float getPrefHeight() {
                        return EditorGlobals.advancedPrefs.dopesheetItemHeight;
                    }
                }.padBottom(1.0f);
                if (timelineIcon != null) {
                    timelineRow.add(new ImageWidget(timelineIcon, Scaling.none)).padLeft(timelinePadLeft).padRight(iconPadBottom).padBottom(-1.0f);
                }
                Cell<Label> cell = timelineRow.add(timeline.getDisplayName()).left().expandX().minWidth(100.0f);
                timeline.rowLabel = cell.getActor();
                timelineRow.setTouchable(Touchable.enabled);
                timelineRow.addListener(new ClickListener() {
                    @Override
                    public void clicked(InputEvent inputEvent, float x, float y) {
                        selectTimeline(timeline, true, false, EditorGlobals.isCtrlDown());
                        dopesheet.refresh();
                    }
                });
                this.addActor(timelineRow);
                ++timelineGroupModel.visibleRowCount;
            }
        }
    }

    public void selectTimeline(TimelineModel timelineModel, boolean selectTool, boolean addToSelection, boolean toggleSelection) {
        Class<?> timelineClass = timelineModel.timelineClass;
        if (timelineClass == RotateTimeline.class || timelineClass == ScaleTimeline.class || timelineClass == TranslateTimeline.class || timelineClass == ShearTimeline.class) {
            this.selectBone(timelineModel.timelineGroup.bone, addToSelection, toggleSelection, false);
            if (selectTool) {
                EditorActionManager actions = EditorGlobals.actions;
                if (timelineClass == RotateTimeline.class) {
                    actions.setTool(actions.rotateTool);
                } else if (timelineClass == ScaleTimeline.class) {
                    actions.setTool(actions.scaleTool);
                } else if (timelineClass == ShearTimeline.class) {
                    actions.setTool(actions.shearTool);
                } else if (timelineClass == TranslateTimeline.class) {
                    actions.setTool(actions.translateTool);
                }
            }
        } else if (timelineClass == DeformTimeline.class) {
            if (!EditorGlobals.editor.selectionMgr.selected.isEmpty() && !EditorGlobals.editor.selectionMgr.isSelectionOfType(timelineModel.targetAttachment.getClass())) {
                toggleSelection = false;
                addToSelection = false;
            }
            VertexAttachmentModel attachment = timelineModel.targetAttachment;
            if (attachment instanceof MeshAttachmentModel) {
                for (MeshAttachmentModel mesh : ((MeshAttachmentModel)attachment).linkedMeshes) {
                    if (mesh.isCurrentAttachment()) {
                        attachment = mesh;
                        break;
                    }
                }
            }
            if (addToSelection) {
                if (!EditorGlobals.editor.isSelected(timelineModel.timelineGroup.bone)) {
                    EditorGlobals.editor.selectionMgr.toggleSelected(attachment);
                }
                EditorGlobals.tree.addSelectedItem(attachment);
            } else if (toggleSelection) {
                if (EditorGlobals.editor.selectionMgr.toggleSelected(attachment)) {
                    EditorGlobals.tree.addSelectedItem(attachment);
                } else {
                    EditorGlobals.tree.removeSelectedItem(attachment);
                }
            } else {
                EditorGlobals.editor.selectionMgr.selectOnly(attachment);
                EditorGlobals.tree.selectItem(attachment, true);
            }
            EditorGlobals.tree.syncSelectionState();
            EditorGlobals.editor.cancelMode();
            this.dopesheet.refresh();
            ItemTreeNode itemTreeNode = EditorGlobals.selectionHistory.findNode(attachment);
            if (itemTreeNode != null) {
                EditorGlobals.tree.scrollToNode(itemTreeNode);
            }
        } else if (timelineClass == AttachmentTimeline.class || timelineClass == TwoColorTimeline.class) {
            if (addToSelection) {
                EditorGlobals.tree.addSelectedItem(timelineModel.slot.drawOrderPart);
                EditorGlobals.tree.addSelectedItem(timelineModel.slot);
            } else if (toggleSelection) {
                EditorGlobals.tree.toggleItemSelection(timelineModel.slot.drawOrderPart);
                EditorGlobals.tree.toggleItemSelection(timelineModel.slot);
            } else {
                EditorGlobals.tree.selectItem(timelineModel.slot.drawOrderPart, true);
                EditorGlobals.tree.selectItem(timelineModel.slot, true);
            }
            EditorGlobals.tree.refreshTree();
            EditorGlobals.editor.cancelMode();
            this.dopesheet.refresh();
            ItemTreeNode slotNode = EditorGlobals.selectionHistory.findNode(timelineModel.slot);
            if (slotNode == null) {
                slotNode = EditorGlobals.selectionHistory.findNode(timelineModel.slot.drawOrderPart);
            }
            if (slotNode != null) {
                EditorGlobals.tree.scrollToNode(slotNode);
            }
        } else if (timelineClass == EventTimeline.class) {
            if (addToSelection) {
                EditorGlobals.tree.addSelectedItem(timelineModel.event);
            } else if (toggleSelection) {
                EditorGlobals.tree.toggleItemSelection(timelineModel.event);
            } else {
                EditorGlobals.tree.selectItem(timelineModel.event, true);
            }
            EditorGlobals.tree.syncSelectionState();
            ItemTreeNode eventNode = EditorGlobals.selectionHistory.findNode(timelineModel.event);
            if (eventNode != null) {
                EditorGlobals.tree.scrollToNode(eventNode);
            }
        } else if (timelineClass == IkConstraintTimeline.class) {
            if (addToSelection) {
                EditorGlobals.tree.addSelectedItem(timelineModel.ikConstraint);
            } else if (toggleSelection) {
                EditorGlobals.tree.toggleItemSelection(timelineModel.ikConstraint);
            } else {
                EditorGlobals.tree.selectItem(timelineModel.ikConstraint, true);
            }
            EditorGlobals.tree.refreshTree();
            ItemTreeNode ikConstraintNode = EditorGlobals.selectionHistory.findNode(timelineModel.ikConstraint);
            if (ikConstraintNode != null) {
                EditorGlobals.tree.scrollToNode(ikConstraintNode);
            }
        } else if (timelineClass == TransformConstraintTimeline.class) {
            if (addToSelection) {
                EditorGlobals.tree.addSelectedItem(timelineModel.transformConstraint);
            } else if (toggleSelection) {
                EditorGlobals.tree.toggleItemSelection(timelineModel.transformConstraint);
            } else {
                EditorGlobals.tree.selectItem(timelineModel.transformConstraint, true);
            }
            EditorGlobals.tree.refreshTree();
            ItemTreeNode transformConstraintNode = EditorGlobals.selectionHistory.findNode(timelineModel.transformConstraint);
            if (transformConstraintNode != null) {
                EditorGlobals.tree.scrollToNode(transformConstraintNode);
            }
        } else if (timelineClass == PathConstraintPositionTimeline.class || timelineClass == PathConstraintSpacingTimeline.class || timelineClass == PathConstraintMixTimeline.class) {
            if (addToSelection) {
                EditorGlobals.tree.addSelectedItem(timelineModel.pathConstraint);
            } else if (toggleSelection) {
                EditorGlobals.tree.toggleItemSelection(timelineModel.pathConstraint);
            } else {
                EditorGlobals.tree.selectItem(timelineModel.pathConstraint, true);
            }
            EditorGlobals.tree.refreshTree();
            ItemTreeNode pathConstraintNode = EditorGlobals.selectionHistory.findNode(timelineModel.pathConstraint);
            if (pathConstraintNode != null) {
                EditorGlobals.tree.scrollToNode(pathConstraintNode);
            }
        }
    }

    void selectBone(BoneModel boneModel, boolean addToSelection, boolean toggleSelection, boolean setEditorFlags) {
        if (!EditorGlobals.editor.selectionMgr.selected.isEmpty() && !EditorGlobals.editor.selectionMgr.isSelectionOfType(BoneModel.class)) {
            toggleSelection = false;
            addToSelection = false;
        }
        if (addToSelection) {
            if (!EditorGlobals.editor.isSelected(boneModel)) {
                EditorGlobals.editor.selectionMgr.toggleSelected(boneModel);
            }
            EditorGlobals.tree.addSelectedItem(boneModel);
        } else if (toggleSelection) {
            if (EditorGlobals.editor.selectionMgr.toggleSelected(boneModel)) {
                EditorGlobals.tree.addSelectedItem(boneModel);
            } else {
                EditorGlobals.tree.removeSelectedItem(boneModel);
            }
        } else {
            EditorGlobals.editor.selectionMgr.selectOnly(boneModel);
            EditorGlobals.tree.selectItem(boneModel, true);
        }
        EditorGlobals.editor.cancelMode();
        EditorGlobals.tree.syncSelectionState();
        ItemTreeNode itemTreeNode = EditorGlobals.selectionHistory.findNode(boneModel);
        if (itemTreeNode != null) {
            EditorGlobals.tree.scrollToNode(itemTreeNode);
        }
        if (setEditorFlags) {
            EditorGlobals.editor.viewportFocused = true;
            EditorGlobals.editor.dopesheetFocused = false;
            EditorGlobals.editor.treeFocused = false;
        }
    }

    static final class DopesheetItemListLabel extends Label {

        DopesheetItemListLabel(CharSequence text, Skin skin, String styleName) {
            super(text, skin, styleName);
        }

        @Override
        public float getPrefHeight() {
            return EditorGlobals.advancedPrefs.dopesheetItemHeight;
        }
    }
}
