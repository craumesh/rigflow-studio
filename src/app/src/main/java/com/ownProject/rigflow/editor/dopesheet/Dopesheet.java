package com.ownProject.rigflow.editor.dopesheet;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer.ShapeType;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.ui.WidgetGroup;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Array.ArrayIterable;
import com.badlogic.gdx.utils.OrderedSet;
import com.ownProject.rigflow.editor.action.BonePoseTool;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.DrawOrderEntryModel;
import com.ownProject.rigflow.editor.model.EventModel;
import com.ownProject.rigflow.editor.model.IkConstraintModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.SlotModel;
import com.ownProject.rigflow.editor.model.TimelineGroupModel;
import com.ownProject.rigflow.editor.model.TimelineModel;
import com.ownProject.rigflow.editor.model.TransformConstraintModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.runtime.animation.RotateTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ScaleTimeline;
import com.ownProject.rigflow.editor.runtime.animation.ShearTimeline;
import com.ownProject.rigflow.editor.runtime.animation.TranslateTimeline;
import com.ownProject.rigflow.editor.tool.BoneRotateTool;
import com.ownProject.rigflow.editor.tool.BoneScaleTool;
import com.ownProject.rigflow.editor.tool.BoneShearTool;
import com.ownProject.rigflow.editor.tool.BoneTranslateTool;
import com.ownProject.rigflow.editor.tool.SelectionBox;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.ui.EditorUi;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorDragScrollListener;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

public final class Dopesheet extends Table {
    static final Color frameLabelColor = new Color(UiTheme.OBSIDIAN.dopesheet.frameLabel);
    public static final Color gridLineColor = new Color(UiTheme.OBSIDIAN.dopesheet.gridLine);
    public static final Color headerGridLineColor = new Color(UiTheme.OBSIDIAN.dopesheet.headerGridLine);
    static final Color animationRowColor = new Color(UiTheme.OBSIDIAN.dopesheet.animationRow);
    static final Color groupRowColor = new Color(UiTheme.OBSIDIAN.dopesheet.groupRow);
    static final Color highlightedGroupRowColor = new Color(UiTheme.OBSIDIAN.dopesheet.highlightedGroupRow);
    static final Color dimmedGroupRowColor = new Color(UiTheme.OBSIDIAN.dopesheet.dimmedGroupRow);
    static final Color timelineRowColor = new Color(UiTheme.OBSIDIAN.dopesheet.timelineRow);
    static final Color highlightedTimelineRowColor = new Color(UiTheme.OBSIDIAN.dopesheet.highlightedTimelineRow);
    static final Color dimmedTimelineRowColor = new Color(UiTheme.OBSIDIAN.dopesheet.dimmedTimelineRow);
    static final Color dimmedLabelColor = new Color(UiTheme.OBSIDIAN.textMuted);
    static final Color loopRangeLabelColor = new Color(UiTheme.OBSIDIAN.dopesheet.loopMarker);
    public static final Color loopMarkerColor = new Color(UiTheme.OBSIDIAN.dopesheet.loopMarker);
    public static float defaultRowHeight = 45.0f;
    private ImageButton expandButton;
    private ImageButton collapseButton;
    public ImageButton lockToggleButton;
    public ImageButton refreshButton;
    public ImageButton selectBonesButton;
    public ImageButton keyCutButton;
    public ImageButton keyCopyButton;
    public ImageButton keyPasteButton;
    public ImageButton keyDeleteButton;
    public ImageTextButton shiftButton;
    public ImageTextButton adjustButton;
    public ImageTextButton offsetButton;
    public DopesheetFilterPanel dopesheetFilterPanel;
    public EditorScrollPane scrollPane;
    private Table leftPanelTable;
    private Table rightPanelTable;
    public DopesheetItemList itemList;
    public DopesheetTimeline timeline;
    public DopesheetKeyCanvas keyCanvas;
    private NinePatch ninePatch;
    UnstableOrderedSet<TimelineGroupModel> highlightedGroups = new UnstableOrderedSet<>();
    UnstableOrderedSet<TimelineModel> highlightedTimelines = new UnstableOrderedSet<>();
    private final Array<ItemTreeNode> selectedTreeNodes = new Array<>();

    public Dopesheet() {
        this.setClip(true);
        this.ninePatch = EditorGlobals.skin.getPatch("dopesheet-round");
        this.lockToggleButton = new ImageButton(EditorGlobals.skin, "lockToggle");
        this.refreshButton = new ImageButton(EditorGlobals.skin, "refresh");
        this.selectBonesButton = new ImageButton(EditorGlobals.skin, "selectBones");
        this.collapseButton = new ImageButton(EditorGlobals.skin, "collapse");
        this.expandButton = new ImageButton(EditorGlobals.skin, "expand");
        this.keyCutButton = new ImageButton(EditorGlobals.skin, "keyCut");
        this.keyCopyButton = new ImageButton(EditorGlobals.skin, "keyCopy");
        this.keyPasteButton = new ImageButton(EditorGlobals.skin, "keyPaste");
        this.keyPasteButton.setDisabled(true);
        this.keyDeleteButton = new ImageButton(EditorGlobals.skin, "keyDelete");
        Drawable checkedDrawable = EditorGlobals.skin.getDrawable("button-ghost-checked");
        Drawable flashDrawable = EditorGlobals.skin.getDrawable("button-default-flash");
        this.shiftButton = EditorGlobals.applyToggleIcons(new ImageTextButton(EditorGlobals.localize("Shift"), EditorGlobals.skin, UiStyleNames.BTN_GHOST) {
            @Override
            public void draw(Batch batch, float parentAlpha) {
                this.getStyle().checked = keyCanvas.isShifting ? flashDrawable : checkedDrawable;
                super.draw(batch, parentAlpha);
            }
        }, "keyShift");
        this.offsetButton = EditorGlobals.applyToggleIcons(new ImageTextButton(EditorGlobals.localize("Offset"), EditorGlobals.skin, UiStyleNames.BTN_GHOST) {
            @Override
            public void draw(Batch batch, float parentAlpha) {
                this.getStyle().checked = keyCanvas.isOffsetting ? flashDrawable : checkedDrawable;
                super.draw(batch, parentAlpha);
            }
        }, "keyOffset");
        this.adjustButton = new ImageTextButton(EditorGlobals.localize("Adjust"), new ImageTextButton.ImageTextButtonStyle(EditorGlobals.skin.get("keyAdjust", ImageTextButton.ImageTextButtonStyle.class))) {
            // set once the superclass constructor has returned (it may call the methods below before)
            private boolean constructed;

            {
                constructed = true;
            }

            @Override
            public boolean isChecked() {
                // libGDX 1.14 Button calls isChecked() from its constructor (setStyle -> getBackgroundDrawable),
                // called by the superclass constructor: leave the shared skin style alone until then.
                if (!constructed) return super.isChecked();
                this.getStyle().checked = EditorUi.adjustFlashTime > 0.0f ? flashDrawable : checkedDrawable;
                return super.isChecked();
            }
        };
        this.adjustButton.getLabelCell().space(1.0f);
        this.adjustButton.getImageCell().space(1.0f);
        this.dopesheetFilterPanel = new DopesheetFilterPanel();
        this.dopesheetFilterPanel.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
            }
        });
        this.itemList = new DopesheetItemList(this);
        this.leftPanelTable = new Table();
        this.leftPanelTable.setClip(true);
        this.leftPanelTable.add(this.itemList).expand().fill();
        this.timeline = new MainTimeline(this);
        this.timeline.table.padBottom(2.0f);
        this.rightPanelTable = new Table();
        this.rightPanelTable.setClip(true);
        this.rightPanelTable.add(this.timeline).expand().fill();
        this.keyCanvas = new DopesheetKeyCanvas(this);
        this.scrollPane = new ScrollPane(this, this.keyCanvas, "wide");
        this.scrollPane.showFadeEdges = false;
        this.scrollPane.setFlickScroll(false);
        this.scrollPane.setScrollingDisabled(true, false);
        this.scrollPane.addListener(new EditorDragScrollListener(this.scrollPane));
        this.setBackground(EditorGlobals.skin.newDrawable("white", EditorGlobals.dopesheetBackground));
        this.pad(0.0f, 1.0f, 1.0f, 1.0f);
        new EditorTooltip(this.lockToggleButton, EditorGlobals.localizeTooltip("Prevent dopesheet items from changing to selected bones"));
        new EditorTooltip(this.refreshButton, EditorGlobals.localizeTooltip("Update dopesheet items to selected bones"));
        new EditorTooltip(this.selectBonesButton, EditorGlobals.localizeTooltip("Selects bones shown in the dopesheet"));
        new EditorTooltip(this.keyCutButton, EditorGlobals.localizeTooltip("Cut selected keys to clipboard"), "Cut");
        new EditorTooltip(this.keyCopyButton, EditorGlobals.localizeTooltip("Copy selected keys to clipboard"), "Copy");
        new EditorTooltip(this.keyPasteButton, EditorGlobals.localizeTooltip("Paste keys from clipboard"), "Paste");
        new EditorTooltip(this.shiftButton, EditorGlobals.localizeTooltip("Move all keys after the selected keys"), "!Alt");
        new EditorTooltip(this.adjustButton, EditorGlobals.localizeTooltip("Scale, rotate, translate, and pose tools relatively adjust the selected keys"));
        new EditorTooltip(this.offsetButton, EditorGlobals.localizeTooltip("When keys are moved past the beginning or end of the animation, they are wrapped automatically"), "!Ctrl+Alt");
        new EditorTooltip(this.keyDeleteButton, EditorGlobals.localizeTooltip("Delete selected keys"), "Delete");
        new EditorTooltip(this.expandButton, EditorGlobals.localizeTooltip("Expand all dopesheet items"));
        new EditorTooltip(this.collapseButton, EditorGlobals.localizeTooltip("Collapse all dopesheet items"));
        new EditorTooltip(this.dopesheetFilterPanel, EditorGlobals.localizeTooltip("Customize what is shown in the dopesheet, right click to toggle"));
        this.expandButton.getImageCell().size(16.0f).padTop(2.0f);
        this.collapseButton.getImageCell().size(16.0f).padTop(2.0f).padLeft(1.0f);
        this.dopesheetFilterPanel.getImageCell().size(16.0f).padTop(2.0f);
        this.lockToggleButton.getImageCell().size(16.0f).padTop(2.0f);
        this.refreshButton.getImageCell().size(16.0f).padTop(2.0f);
        this.selectBonesButton.getImageCell().size(16.0f).padTop(2.0f);
        this.keyCutButton.getImageCell().size(16.0f).padTop(2.0f);
        this.keyCopyButton.getImageCell().size(16.0f).padTop(2.0f);
        this.keyPasteButton.getImageCell().size(16.0f).padTop(2.0f);
        this.keyDeleteButton.getImageCell().size(16.0f).padTop(2.0f);
        this.shiftButton.getImageCell().size(16.0f).padTop(2.0f);
        this.adjustButton.getImageCell().size(16.0f).padTop(2.0f);
        this.offsetButton.getImageCell().size(16.0f).padTop(2.0f);
        Table topBar = new Table();
        topBar.left().defaults().space(2.0f).height(22.0f);
        topBar.add(this.collapseButton);
        topBar.add(this.expandButton);
        topBar.add(new ImageWidget(EditorGlobals.skin.getDrawable(UiStyleNames.BG_DIVIDER))).width(1.0f).pad(2.0f, 3.0f, 2.0f, 3.0f).fillY();
        topBar.add(this.dopesheetFilterPanel);
        topBar.add(new ImageWidget(EditorGlobals.skin.getDrawable(UiStyleNames.BG_DIVIDER))).width(1.0f).pad(2.0f, 3.0f, 2.0f, 3.0f).fillY();
        topBar.add(this.lockToggleButton);
        topBar.add(this.refreshButton);
        topBar.add(this.selectBonesButton);
        topBar.add(new ImageWidget(EditorGlobals.skin.getDrawable(UiStyleNames.BG_DIVIDER))).width(1.0f).pad(2.0f, 3.0f, 2.0f, 3.0f).fillY();
        topBar.add(this.keyCopyButton);
        topBar.add(this.keyCutButton);
        topBar.add(this.keyDeleteButton);
        topBar.add(this.keyPasteButton);
        topBar.add(new ImageWidget(EditorGlobals.skin.getDrawable(UiStyleNames.BG_DIVIDER))).width(1.0f).pad(2.0f, 3.0f, 2.0f, 3.0f).fillY();
        topBar.add(this.shiftButton).width(Value.prefWidth);
        topBar.add(this.offsetButton).width(Value.prefWidth);
        topBar.add(this.adjustButton).width(Value.prefWidth);
        Table bottomBar = new Table();
        bottomBar.add(this.timeline.timelineZoomSlider).pad(0.0f, 4.0f, 0.0f, 4.0f).size(202.0f, 13.0f).fill();
        bottomBar.add(this.timeline.frameButton).top();
        Table scrollTable = new Table();
        scrollTable.setClip(true);
        scrollTable.add(this.scrollPane).expand().fill();
        this.add(topBar).fill().colspan(2).pad(2.0f, 4.0f, 2.0f, 4.0f).minWidth(0.0f);
        this.row();
        this.add(this.timeline.table).left().bottom();
        this.add(this.rightPanelTable).fill();
        this.row();
        this.add(this.leftPanelTable).fill();
        this.add(scrollTable).expand().fill().minWidth(75.0f);
        this.row();
        this.add(bottomBar).left().pad(2.0f, 0.0f, 1.0f, 0.0f);
        this.add(this.timeline.scrollPane).height(18.0f).padLeft(15.0f).fillX().bottom();
        this.expandButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                for (TimelineGroupModel group : itemList.timelineGroups) {
                    if (!group.isExpandable()) continue;
                    group.expanded = true;
                }
                itemList.rebuildRows();
                refresh();
            }
        });
        this.collapseButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                for (TimelineGroupModel group : itemList.timelineGroups) {
                    group.expanded = false;
                }
                itemList.rebuildRows();
                refresh();
            }
        });
        this.keyCopyButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                keyCanvas.copyKeys();
            }
        });
        this.keyCutButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                DopesheetKeyCanvas keyCanvas = Dopesheet.this.keyCanvas;
                keyCanvas.copyKeys();
                keyCanvas.deleteSelectedKeys();
            }
        });
        this.keyPasteButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                keyCanvas.pasteKeys();
            }
        });
        this.keyDeleteButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                keyCanvas.deleteSelectedKeys();
            }
        });
        this.adjustButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
            }
        });
        this.offsetButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                keyCanvas.offsetWrapKeys.clear();
            }
        });
        this.refreshButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                WidgetGroup itemListGroup = (WidgetGroup)itemList;
                itemList.maxPrefWidth = 0.0f;
                itemListGroup.invalidateHierarchy();
                Gdx.graphics.requestRendering();
                itemList.updateLastSelection();
                itemList.rebuildRows();
                refresh();
                scrollPane.invalidate();
            }
        });
        this.selectBonesButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorGlobals.editor.selectionMgr.clearSelection();
                for (TimelineGroupModel group : new ArrayIterable<>(itemList.timelineGroups)) {
                    if (group.bone == null) continue;
                    EditorGlobals.editor.selectionMgr.addFirst(group.bone);
                }
                EditorGlobals.tree.selectOnly();
            }
        });
        this.lockToggleButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                refreshButton.toggle();
                updateHighlights();
            }
        });
        this.keyCanvas.addListener(this.timeline.dragAndDrop);
        this.leftPanelTable.addListener(new InputListener() {
            @Override
            public void enter(InputEvent inputEvent, float x, float y, int pointer, Actor fromActor) {
                EditorGlobals.stage.setScrollFocus(scrollPane);
            }
        });
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        this.itemList.setY(EditorGlobals.ceilSnap(this.scrollPane.getVisualScrollY()));
        super.draw(batch, parentAlpha);
        this.ninePatch.draw(batch, this.getX(), this.getY(), this.getWidth(), this.getHeight());
    }

    @Override
    public void drawChildren(Batch batch, float parentAlpha) {
        super.drawChildren(batch, parentAlpha);
        batch.end();
        ShapeRenderer shapeRenderer = EditorGlobals.viewport.shapeRenderer;
        shapeRenderer.setTransformMatrix(batch.getTransformMatrix());
        shapeRenderer.translate(-0.625f, 0.375f, 0.0f);
        shapeRenderer.setProjectionMatrix(batch.getProjectionMatrix());
        shapeRenderer.begin(ShapeType.Line);
        float lineY = this.timeline.table.getY() - 1.0f;
        shapeRenderer.setColor(gridLineColor);
        shapeRenderer.line(1.0f, lineY, this.getWidth() - 1.0f, lineY);
        shapeRenderer.line(1.0f, this.timeline.table.getTop() - 2.0f, this.getWidth() - 1.0f, this.timeline.table.getTop() - 2.0f);
        float listWidth = this.itemList.getWidth();
        float markerX = EditorGlobals.ui.dopesheet.loopStartFrame;
        float loopEndFrame = EditorGlobals.ui.dopesheet.loopEndFrame;
        if (markerX != -1.0f) {
            markerX = Math.round(this.timeline.frameToX(markerX)) + listWidth;
            if (markerX > listWidth) {
                shapeRenderer.setColor(loopMarkerColor);
                shapeRenderer.line(markerX + 1.0f, lineY, markerX + 1.0f, lineY + 2.0f);
            }
        }
        if (loopEndFrame != -1.0f) {
            markerX = Math.round(this.timeline.frameToX(loopEndFrame)) + listWidth;
            if (markerX > listWidth) {
                shapeRenderer.setColor(loopMarkerColor);
                shapeRenderer.line(markerX + 1.0f, lineY, markerX + 1.0f, lineY + 2.0f);
            }
        }
        markerX = Math.round(this.timeline.frameToX(EditorGlobals.editor.getMaxAnimationDuration()) + listWidth + 1.0f);
        if (markerX > listWidth) {
            shapeRenderer.setColor(DopesheetKeyCanvas.durationLineColor);
            shapeRenderer.line(markerX, lineY, markerX, lineY + 2.0f);
        }
        markerX = Math.round(this.timeline.frameToX(this.timeline.currentFrame) + listWidth + 1.0f);
        if (markerX > listWidth) {
            shapeRenderer.setColor(UiTheme.current().dopesheet.playheadNeedle);
            shapeRenderer.line(markerX, lineY, markerX, lineY + 2.0f);
        }
        shapeRenderer.end();
        batch.begin();
    }

    public void refresh() {
        this.itemList.rebuildIfSelectionChanged();
        this.keyCanvas.refreshKeyState();
        this.scrollPane.invalidate();
        this.updateHighlights();
    }

    public void updateHighlights() {
        this.highlightedGroups.clear(1024);
        this.highlightedTimelines.clear(1024);
        SelectionBox activeTool = EditorGlobals.editor.selectionMgr.selectionBox;
        if (EditorGlobals.editor.selectionMgr == EditorGlobals.actions) {
            activeTool = EditorGlobals.actions.currentTool;
        }
        OrderedSet selectedSet = EditorGlobals.editor.selectionMgr.selected;
        UnstableOrderedSet<TimelineModel> timelineSet = this.highlightedTimelines;
        if (EditorGlobals.editor.selectionMgr.isSelectionOfType(BoneModel.class)) {
            for (TimelineGroupModel timelineGroupModel : this.itemList.timelineGroups) {
                if (timelineGroupModel.bone == null || !selectedSet.contains(timelineGroupModel.bone)) continue;
                for (TimelineModel boneTimeline : timelineGroupModel.timelines) {
                    if (boneTimeline.timelineClass == ScaleTimeline.class && activeTool instanceof BoneScaleTool) {
                        timelineSet.add(boneTimeline);
                        continue;
                    }
                    if (boneTimeline.timelineClass == RotateTimeline.class && (activeTool instanceof BoneRotateTool || activeTool instanceof BonePoseTool)) {
                        timelineSet.add(boneTimeline);
                        continue;
                    }
                    if (boneTimeline.timelineClass == TranslateTimeline.class && (activeTool instanceof BoneTranslateTool || activeTool instanceof BonePoseTool)) {
                        timelineSet.add(boneTimeline);
                        continue;
                    }
                    if (boneTimeline.timelineClass != ShearTimeline.class || !(activeTool instanceof BoneShearTool)) continue;
                    timelineSet.add(boneTimeline);
                }
                this.highlightedGroups.add(timelineGroupModel);
            }
        } else if (EditorGlobals.editor.selectionMgr.isSelectionOfType(VertexAttachmentModel.class)) {
            Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
            for (int j = 0; j < EditorGlobals.editor.selectionMgr.selected.size; ++j) {
                VertexAttachmentModel selectedObject = (VertexAttachmentModel)selectedItems[j];
                for (TimelineGroupModel timelineGroupModel : this.itemList.timelineGroups) {
                    if (timelineGroupModel.bone != selectedObject.slot.bone) continue;
                    int sizeBefore = timelineSet.size;
                    for (TimelineModel timelineModel : timelineGroupModel.timelines) {
                        if (timelineModel.targetAttachment == selectedObject) {
                            timelineSet.add(timelineModel);
                            continue;
                        }
                        if (!(selectedObject instanceof MeshAttachmentModel)) continue;
                        MeshAttachmentModel mesh = (MeshAttachmentModel)selectedObject;
                        if (!mesh.isLinkedMesh() || mesh.hasOwnDeform() || timelineModel.targetAttachment != mesh.parentMesh) continue;
                        timelineSet.add(timelineModel);
                    }
                    if (timelineSet.size != sizeBefore) {
                        this.highlightedGroups.add(timelineGroupModel);
                    }
                    break;
                }
            }
        }
        this.selectedTreeNodes.clear();
        EditorGlobals.tree.uiSelection.toArray(this.selectedTreeNodes);
        for (ItemTreeNode itemTreeNode : this.selectedTreeNodes) {
            Object value = itemTreeNode.getValue();
            if (value instanceof DrawOrderEntryModel) {
                value = ((DrawOrderEntryModel)value).slotModel;
            }
            if (value instanceof SlotModel) {
                for (TimelineGroupModel slotGroup : this.itemList.timelineGroups) {
                    for (TimelineModel slotTimeline : slotGroup.timelines) {
                        if (slotTimeline.slot == value) {
                            this.highlightedGroups.add(slotGroup);
                            timelineSet.add(slotTimeline);
                            break;
                        }
                    }
                }
                continue;
            }
            if (value instanceof VertexAttachmentModel) {
                VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)value;
                for (TimelineGroupModel attachmentGroup : this.itemList.timelineGroups) {
                    if (attachmentGroup.bone != vertexAttachmentModel.slot.bone) continue;
                    this.highlightedGroups.add(attachmentGroup);
                    for (TimelineModel timelineModel : attachmentGroup.timelines) {
                        if (timelineModel.targetAttachment != vertexAttachmentModel) continue;
                        timelineSet.add(timelineModel);
                    }
                    break;
                }
                continue;
            }
            if (value instanceof IkConstraintModel) {
                for (TimelineGroupModel ikGroup : this.itemList.timelineGroups) {
                    for (TimelineModel timelineModel : ikGroup.timelines) {
                        if (timelineModel.ikConstraint == value) {
                            this.highlightedGroups.add(ikGroup);
                            timelineSet.add(timelineModel);
                            break;
                        }
                    }
                }
                continue;
            }
            if (value instanceof TransformConstraintModel) {
                for (TimelineGroupModel transformGroup : this.itemList.timelineGroups) {
                    for (TimelineModel timelineModel : transformGroup.timelines) {
                        if (timelineModel.transformConstraint == value) {
                            this.highlightedGroups.add(transformGroup);
                            timelineSet.add(timelineModel);
                            break;
                        }
                    }
                }
                continue;
            }
            if (value instanceof PathConstraintModel) {
                for (TimelineGroupModel pathGroup : this.itemList.timelineGroups) {
                    for (TimelineModel timelineModel : pathGroup.timelines) {
                        if (timelineModel.pathConstraint == value) {
                            this.highlightedGroups.add(pathGroup);
                            timelineSet.add(timelineModel);
                            break;
                        }
                    }
                }
                continue;
            }
            if (!(value instanceof EventModel)) continue;
            for (TimelineGroupModel eventGroup : this.itemList.timelineGroups) {
                for (TimelineModel timelineModel : eventGroup.timelines) {
                    if (timelineModel.event == value) {
                        this.highlightedGroups.add(eventGroup);
                        timelineSet.add(timelineModel);
                        break;
                    }
                }
            }
        }
    }

    static final class MainTimeline extends DopesheetTimeline {
        private Dopesheet dopesheet;

        MainTimeline(Dopesheet dopesheet) {
            super(dopesheet);
            this.dopesheet = dopesheet;
        }

        @Override
        protected void onPanned(float x, float y) {
            this.dopesheet.keyCanvas.invalidate();
        }
    }

    static final class ScrollPane extends EditorScrollPane {
        private Dopesheet dopesheet;

        ScrollPane(Dopesheet dopesheet, Actor actor, String styleName) {
            super(actor, styleName);
            this.dopesheet = dopesheet;
        }

        @Override
        public void visualScrollY(float pixels) {
            super.visualScrollY(pixels);
            Vector2 mouse = this.dopesheet.keyCanvas.screenToLocalCoordinates(EditorGlobals.tempVec2(Gdx.input.getX(), Gdx.input.getY()));
            this.dopesheet.keyCanvas.updateHover(mouse.x, mouse.y);
            this.dopesheet.keyCanvas.dragSelectionBox(mouse.x, mouse.y);
        }
    }
}
