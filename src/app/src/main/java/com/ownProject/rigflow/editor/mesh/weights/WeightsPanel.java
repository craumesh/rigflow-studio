package com.ownProject.rigflow.editor.mesh.weights;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.EventListener;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.actions.TemporalAction;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.CheckBox;
import com.badlogic.gdx.scenes.scene2d.ui.Container;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.ImageTextButton;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.List;
import com.badlogic.gdx.scenes.scene2d.ui.List.ListStyle;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.utils.ArraySelection;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Payload;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Source;
import com.badlogic.gdx.scenes.scene2d.utils.DragAndDrop.Target;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import com.badlogic.gdx.scenes.scene2d.utils.Selection;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.OrderedSet;
import com.badlogic.gdx.utils.OrderedSet.OrderedSetIterator;
import com.ownProject.rigflow.editor.action.DeferredAction;
import com.ownProject.rigflow.editor.action.EditorActionManager;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.hotkey.HotkeyTooltip;
import com.ownProject.rigflow.editor.mesh.WeightedVertexData;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.MeshAttachmentModel;
import com.ownProject.rigflow.editor.model.SkeletonModel;
import com.ownProject.rigflow.editor.model.VertexAttachmentModel;
import com.ownProject.rigflow.editor.tool.mode.BindMeshBonesMode;
import com.ownProject.rigflow.editor.tool.mode.KeyOffsetMode;
import com.ownProject.rigflow.editor.ui.pane.EditorView;
import com.ownProject.rigflow.editor.ui.pane.EditorViewManager;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.theme.UiStyleNames;
import com.ownProject.rigflow.editor.ui.theme.UiTheme;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorDragScrollListener;
import com.ownProject.rigflow.editor.ui.widget.EditorList;
import com.ownProject.rigflow.editor.ui.widget.EditorScrollPane;
import com.ownProject.rigflow.editor.ui.widget.IconSelectBox;
import com.ownProject.rigflow.editor.ui.widget.ImageWidget;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.undo.UndoManager;
import com.ownProject.rigflow.editor.utils.UnstableOrderedSet;

public final class WeightsPanel extends Table {
    public static final Color[] boneColors = new Color[]{new Color(0x36CDFFFF), new Color(0xFF36CDFF), new Color(0x6836FFFF), new Color(0xFF8915FF), new Color(0x9AFF36FF), new Color(0x369AFFFF), new Color(0x36FF9AFF), new Color(0x9A36FFFF), new Color(0xFF369AFF), new Color(0x68FF36FF), new Color(0xFFCD36FF), new Color(0x36FFCDFF), new Color(0x3668FFFF), new Color(0xFF3668FF), new Color(0xCD36FFFF), new Color(0xFFFF36FF), new Color(0xFF3636FF), new Color(0x36FF36FF), new Color(0x36FFFFFF), new Color(0xFF36FFFF), new Color(0xCDFF36FF), new Color(0x3636FFFF), new Color(0x36FF68FF), new Color(0xFF4E13FF)};
    static float pruneThreshold = 5.5f;
    static int pruneMaxWeights = 4;
    static final float itemHeight = EditorGlobals.lineHeight - 6.0f;
    public EditorList bonesList;
    ScrollPane scrollPane;
    private ImageTextButton autoButton;
    private ImageTextButton smoothButton;
    private ImageTextButton pruneButton;
    private ImageTextButton removeButton;
    public ImageTextButton bindButton;
    private ImageTextButton updateBindingsButton;
    public CheckBox piesCheckBox;
    private CheckBox overlayCheckBox;
    private CheckBox selectedCheckBox;
    private ImageButton selectVertsButton;
    boolean updating;
    private VertexAttachmentModel currentAttachment;
    Cell<Table> modeContentCell;
    private Label valueLabel;
    public NumericSlider sizeSlider;
    public NumericSlider valueSlider;
    public NumericSlider featherSlider;
    public IconSelectBox modeSelectBox;
    private HotkeyTooltip directWeightTooltip;
    private HotkeyTooltip paintWeightTooltip;
    UnstableOrderedSet<BoneModel> savedBoneSelection = new UnstableOrderedSet<>();
    private WeightEditMode weightEditMode;
    private float savedStrengthValue;

    public WeightsPanel() {
        super(EditorGlobals.skin);
        this.overlayCheckBox = new EditorCheckBox(EditorGlobals.localize("Overlay"));
        this.selectedCheckBox = new EditorCheckBox(EditorGlobals.localize("Selected"));
        this.piesCheckBox = new EditorCheckBox(EditorGlobals.localize("Pies"));
        this.piesCheckBox.setChecked(true);
        this.selectVertsButton = new ImageButton(EditorGlobals.skin, "selectVerts");
        EditorGlobals.glyphLayout.setText(EditorGlobals.defaultFont, "100%");
        float percentPadding = EditorGlobals.scaleCeil(8.0f);
        float percentWidth = EditorGlobals.glyphLayout.width + percentPadding;
        Drawable swatchDrawable = EditorGlobals.skin.getDrawable("bg-white");
        this.bonesList = new WeightsBoneList(this, percentPadding, swatchDrawable, percentWidth);
        ListStyle listStyle = new ListStyle(this.bonesList.getStyle());
        listStyle.selection = EditorGlobals.skin.newDrawable(listStyle.selection);
        listStyle.selection.setLeftWidth(4.0f + itemHeight + 6.0f);
        listStyle.selection.setRightWidth(4.0f);
        this.bonesList.setStyle(listStyle);
        this.bonesList.getSelection().setRequired(false);
        this.bonesList.getSelection().setMultiple(true);
        this.scrollPane = new EditorScrollPane(new Container(this.bonesList).padRight(5.0f).fill().minWidth(0.0f), "list");
        this.scrollPane.setFlickScroll(false);
        this.scrollPane.setScrollingDisabled(true, false);
        this.scrollPane.addCaptureListener(new EditorDragScrollListener(this.scrollPane));
        this.removeButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Remove"), "delete");
        this.bindButton = EditorGlobals.createToggleImageTextButton(EditorGlobals.localize("Bind"), "bind");
        this.autoButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Auto"), "auto");
        this.smoothButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Smooth"), "smooth");
        this.pruneButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Prune"), "prune");
        this.updateBindingsButton = EditorGlobals.createImageTextButton(EditorGlobals.localize("Update Bindings"), "updateBindings");
        this.valueSlider = new NumericSlider("weightvalue", 0.0f, 100.0f, 1.0f);
        this.valueSlider.setValue(100.0f);
        this.sizeSlider = new NumericSlider("weightsize", 0.0f, 150.0f, 1.0f);
        this.sizeSlider.setValue(80.0f);
        this.sizeSlider.maxValue = 10000.0f;
        this.sizeSlider.clampToSliderMax = false;
        this.featherSlider = new NumericSlider("weightfeather", 0.0f, 100.0f, 1.0f);
        this.featherSlider.setValue(60.0f);
        this.modeSelectBox = new IconSelectBox(Array.with("", EditorGlobals.localize("Direct"), EditorGlobals.localize("Add"), EditorGlobals.localize("Remove"), EditorGlobals.localize("Replace")), Array.with(null, "icon-weightDirect", "icon-weightAdd", "icon-weightRemove", "icon-weightReplace"), "icons");
        this.paintWeightTooltip = new HotkeyTooltip(EditorGlobals.localizeTooltip("Sets the weight for painting"));
        this.valueSlider.addListener(this.paintWeightTooltip);
        this.directWeightTooltip = new HotkeyTooltip(EditorGlobals.localizeTooltip("Sets the weight of the selected vertices for the selected bones"));
        new EditorTooltip(this.modeSelectBox, EditorGlobals.localizeTooltip("Controls how weights are manipulated"));
        new EditorTooltip(this.removeButton, EditorGlobals.localizeTooltip("Removes a bone so it no longer affects the attachment"));
        new EditorTooltip(this.smoothButton, EditorGlobals.localizeTooltip("Blends the weights of the selected vertices, or all vertices if none are selected"));
        new EditorTooltip(this.pruneButton, EditorGlobals.localizeTooltip("Removes weights of the selected vertices below a threshold"));
        new EditorTooltip(this.autoButton, EditorGlobals.localizeTooltip("Computes weights automatically for the selected bones and vertices"));
        new EditorTooltip(this.bindButton, EditorGlobals.localizeTooltip("Binds the attachment to bones so it is affected by the bones' vertex weights"));
        new EditorTooltip(this.overlayCheckBox, EditorGlobals.localizeTooltip("Shows a color overlay indicating the influence of the bones"));
        new EditorTooltip(this.selectedCheckBox, EditorGlobals.localizeTooltip("Shows pies and overlay only for the selected vertices and bones"));
        new EditorTooltip(this.selectVertsButton, EditorGlobals.localizeTooltip("Select the vertices influenced by the selected bones"));
        new EditorTooltip(this.piesCheckBox, EditorGlobals.localizeTooltip("Shows colored pies for the Weights tool, indicating bone influences"));
        new EditorTooltip(this.updateBindingsButton, EditorGlobals.localizeTooltip("Store the current mesh vertices as the bind positions"));
        new EditorTooltip(this.sizeSlider, EditorGlobals.localizeTooltip("The radius of the weight painting brush"));
        new EditorTooltip(this.featherSlider, EditorGlobals.localizeTooltip("The percentage of the weight painting brush size that fades to zero"));
        WeightsPanel dragSourcePanel = this;
        EditorGlobals.ui.dragAndDrop.addSource(new Source(dragSourcePanel.bonesList) {
            @Override
            public Payload dragStart(InputEvent inputEvent, float x, float y, int pointer) {
                VertexAttachmentModel attachment = dragSourcePanel.getAttachment(true);
                if (attachment == null) {
                    return null;
                }
                if (!attachment.weighted) {
                    return null;
                }
                UndoManager.beginGroup();
                if (attachment instanceof MeshAttachmentModel) {
                    UndoManager.record(new DeferredAction(true) {
                        @Override
                        public void execute() {
                            ((MeshAttachmentModel)attachment).updateTriangleOrder();
                        }
                    });
                }
                Payload payload = new Payload();
                int rowIndex = (int)((dragSourcePanel.bonesList.getHeight() - y) / dragSourcePanel.bonesList.getItemHeight());
                if (rowIndex >= attachment.weights.bones.size) {
                    rowIndex = attachment.weights.bones.size - 1;
                }
                if (rowIndex > dragSourcePanel.bonesList.getItems().size) {
                    dragSourcePanel.bonesList.setSelectedIndex(-1);
                    return null;
                }
                dragSourcePanel.bonesList.setSelectedIndex(rowIndex);
                Object value = dragSourcePanel.bonesList.getSelection().first();
                payload.setObject(value);
                return payload;
            }

            @Override
            public void dragStop(InputEvent inputEvent, float x, float y, int pointer, Payload dragPayload, Target dropTarget) {
                UndoManager.commitGroup();
            }
        });
        WeightsPanel dropTargetPanel = this;
        EditorGlobals.ui.dragAndDrop.addTarget(new Target(dropTargetPanel.bonesList) {
            @Override
            public boolean drag(Source dragSource, Payload dragPayload, float x, float y, int pointer) {
                if (dragSource.getActor() != dropTargetPanel.bonesList) {
                    return false;
                }
                VertexAttachmentModel attachment = dropTargetPanel.getAttachment(true);
                if (attachment == null) {
                    return false;
                }
                if (!attachment.weighted) {
                    return false;
                }
                BoneModel bone = (BoneModel)dragPayload.getObject();
                if (bone != null) {
                    int targetIndex = (int)((dropTargetPanel.bonesList.getHeight() - y) / dropTargetPanel.bonesList.getItemHeight());
                    if (targetIndex >= attachment.weights.bones.size) {
                        targetIndex = attachment.weights.bones.size - 1;
                    }
                    if (attachment.weights.reorderBone(bone, targetIndex) && attachment instanceof MeshAttachmentModel) {
                        ((MeshAttachmentModel)attachment).updateTriangleOrder();
                    }
                }
                dropTargetPanel.rebuildBonesList();
                return true;
            }

            @Override
            public void drop(Source dragSource, Payload dragPayload, float x, float y, int pointer) {
            }
        });
        Table modeTable = EditorGlobals.rowTable(6).top();
        modeTable.setClip(true);
        modeTable.columnDefaults(0).right();
        modeTable.columnDefaults(1).left();
        modeTable.add(EditorGlobals.localize("Mode:"), "default", UiTheme.current().textSecondary);
        modeTable.add(this.modeSelectBox).row();
        Cell<Label> valueLabelCell = (Cell)modeTable.add(EditorGlobals.localize("Strength:"), "default", UiTheme.current().textSecondary);
        this.valueLabel = valueLabelCell.getActor();
        modeTable.add(this.valueSlider).row();
        modeTable.add(EditorGlobals.localize("Size:"), "default", UiTheme.current().textSecondary);
        modeTable.add(this.sizeSlider).row();
        modeTable.add(EditorGlobals.localize("Feather:"), "default", UiTheme.current().textSecondary);
        modeTable.add(this.featherSlider).row();
        this.valueLabel.setAlignment(Align.right);
        modeTable.getCell(this.valueLabel).width(this.valueLabel.getPrefWidth());
        Table bonesHeaderTable = EditorGlobals.rowTable(6);
        bonesHeaderTable.add(EditorGlobals.localize("Bones:"), "default", UiTheme.current().textSecondary).expandX().left().padBottom(2.0f);
        bonesHeaderTable.add(this.selectVertsButton).height(EditorGlobals.buttonHeight);
        Table groupTable = EditorGlobals.rowTable(6).pad(0.0f);
        this.modeContentCell = groupTable.add(modeTable);
        groupTable.row();
        groupTable.add(EditorGlobals.rowTable(4, new OverlayStack(this.smoothButton), new OverlayStack(this.autoButton), new OverlayStack(this.pruneButton))).padTop(1.0f).row();
        groupTable.add(EditorGlobals.rowTable(10, this.piesCheckBox, this.overlayCheckBox, this.selectedCheckBox)).padTop(-2.0f).fillX().row();
        groupTable.add(new ImageWidget(EditorGlobals.skin.getDrawable(UiStyleNames.BG_DIVIDER))).pad(2.0f, 0.0f, 3.0f, 0.0f).height(1.0f).fillX().row();
        groupTable.add(bonesHeaderTable).fillX().padTop(-2.0f).padBottom(-2.0f).row();
        groupTable.add(this.scrollPane).fill().expandY().minHeight(28.0f).row();
        groupTable.add(EditorGlobals.rowTable(4, new OverlayStack(this.bindButton), this.removeButton)).padTop(-1.0f).padBottom(-1.0f).row();
        groupTable.add(EditorGlobals.rowTable(4, new OverlayStack(this.updateBindingsButton))).padBottom(-1.0f);
        this.top().left().background("bg-paneContent").pad(8.0f);
        this.add().expandX().row();
        this.add(groupTable).expandY().fillY().row();
        this.add().expandX().row();
        this.modeSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                updateMode();
            }
        });
        this.autoButton.addListener(new WeightsPanelAutoWeightChangeListener(this));
        this.pruneButton.addListener(new WeightsPanelPruneButtonListener(this));
        this.smoothButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                VertexAttachmentModel attachment = getAttachment(true);
                if (attachment == null || !attachment.weighted) {
                    return;
                }
                float neighborFactor = 1.0f;
                UndoManager.beginGroup();
                IntArray neighborVertices = new IntArray();
                Array<FloatArray> smoothedVertexWeights = new Array<>();
                IntArray targetVertices = getTargetVertices(attachment);
                int vertexCount = targetVertices.size;
                int i;
                for (i = 0; i < vertexCount; ++i) {
                    int vertexIndex = targetVertices.get(i);
                    neighborVertices.size = 0;
                    attachment.getConnectedVertices(vertexIndex, neighborVertices);
                    FloatArray smoothedWeights = new FloatArray();
                    smoothedVertexWeights.add(smoothedWeights);
                    WeightedVertexData vertexWeights = attachment.weights.weights.get(vertexIndex >> 1);
                    int boneCount = vertexWeights.floatItems.size;
                    for (int j = 0; j < boneCount; ++j) {
                        float weightSum = vertexWeights.floatItems.get(j);
                        int neighborCount = neighborVertices.size;
                        for (int k = 0; k < neighborCount; ++k) {
                            WeightedVertexData neighborWeights = attachment.weights.weights.get(neighborVertices.get(k) >> 1);
                            weightSum += neighborWeights.floatItems.get(j) * neighborFactor;
                        }
                        smoothedWeights.add(MathUtils.clamp(weightSum / (neighborVertices.size * neighborFactor + 1.0f), 0.0f, 1.0f));
                    }
                }
                vertexCount = targetVertices.size;
                for (i = 0; i < vertexCount; ++i) {
                    int targetVertexIndex = targetVertices.get(i);
                    WeightedVertexData vertexSelectionHelper = attachment.weights.weights.get(targetVertexIndex >> 1);
                    UndoManager.record(vertexSelectionHelper.floatItems);
                    FloatArray targetWeightItems = vertexSelectionHelper.floatItems;
                    vertexSelectionHelper.floatItems.size = 0;
                    vertexSelectionHelper.floatItems.addAll(smoothedVertexWeights.get(i));
                }
            }
        });
        this.removeButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                VertexAttachmentModel attachment = getAttachment(true);
                if (attachment == null || !attachment.weighted) {
                    return;
                }
                UndoManager.beginGroup();
                UnstableOrderedSet<AnimationModel> affectedAnimations = new UnstableOrderedSet<>();
                List<BoneModel> bonesListView = bonesList;
                for (BoneModel selectedBone : bonesListView.getSelection()) {
                    if (attachment.weights.bones.size == 1) {
                        attachment.weights.convertDeformBone(selectedBone, attachment.slot.bone);
                    } else {
                        attachment.weights.removeDeformBone(selectedBone, affectedAnimations);
                    }
                    attachment.weights.removeBone(selectedBone);
                }
                OrderedSetIterator<AnimationModel> animationIterator = affectedAnimations.iterator();
                while (animationIterator.hasNext()) {
                    animationIterator.next().rebuildAnimation();
                }
                if (attachment.weights.bones.isEmpty()) {
                    UndoManager.record(attachment);
                    attachment.setDeformEnabled(false);
                    attachment.resetWeights();
                    attachment.weights.addBone(attachment.slot.bone, 1.0f, false);
                } else if (attachment instanceof MeshAttachmentModel) {
                    ((MeshAttachmentModel)attachment).updateTriangleOrder();
                }
                UndoManager.commitGroup();
                rebuildBonesList();
            }
        });
        this.selectVertsButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                VertexAttachmentModel attachment = getAttachment(true);
                if (attachment == null || !attachment.weighted) {
                    return;
                }
                EditorGlobals.editor.selectionMgr.clear();
                ArraySelection<BoneModel> selection = EditorGlobals.ui.weightsPanel.bonesList.getSelection();
                int coordIndex = 0;
                int vertexIndex = 0;
                int coordCount = attachment.vertices.size;
                while (coordIndex < coordCount) {
                    WeightedVertexData vertexWeights = attachment.weights.weights.get(vertexIndex);
                    int boneCount = vertexWeights.floatItems.size;
                    for (int j = 0; j < boneCount; ++j) {
                        if (vertexWeights.floatItems.get(j) == 0.0f || !((Selection)selection).contains(attachment.weights.bones.get(j))) continue;
                        EditorGlobals.editor.selectionMgr.selectVertex(attachment, coordIndex, 1.0f, false);
                    }
                    coordIndex += 2;
                    ++vertexIndex;
                }
                EditorGlobals.editor.selectionMgr.clearVertexSelection();
            }
        });
        this.bindButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!bindButton.isChecked()) {
                    EditorGlobals.editor.cancelMode();
                    return;
                }
                VertexAttachmentModel attachment = getAttachment(false);
                if (attachment == null) {
                    Array<SkeletonModel> selectedSkeletons = EditorGlobals.editor.selectionMgr.getSelectedSkeletons();
                    if (selectedSkeletons.size == 1 && EditorGlobals.editor.selectionMgr.isSelectionOfType(BoneModel.class)) {
                        OrderedSet<BoneModel> selectedBones = EditorGlobals.editor.selectionMgr.selected;
                        EditorGlobals.editor.setMode(new AutoWeightTargetMode(WeightsPanel.this, selectedSkeletons.first(), new Array<>(selectedBones.orderedItems())));
                    }
                    return;
                }
                EditorGlobals.ui.showToast(EditorGlobals.localize("Choose bones to bind to the attachment."));
                if (attachment != null) {
                    EditorGlobals.editor.setMode(new BindMeshBonesMode(WeightsPanel.this, attachment));
                }
            }
        });
        this.valueSlider.addCaptureListener(new InputListener() {
            @Override
            public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
                if (!isDirectMode()) {
                    return false;
                }
                VertexAttachmentModel attachment = getAttachment(true);
                if (attachment == null || !attachment.weighted) {
                    return false;
                }
                EditorGlobals.actions.weightsTool.setActiveTarget(attachment);
                UndoManager.beginGroup();
                EditorGlobals.actions.weightsTool.snapshotWeights(EditorGlobals.editor.selectionMgr.selectedVertices);
                return true;
            }
        });
        this.valueSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!isDirectMode()) {
                    return;
                }
                if (updating) {
                    return;
                }
                VertexAttachmentModel attachment = getAttachment(true);
                if (attachment == null || !attachment.weighted) {
                    return;
                }
                Array<BoneModel> selectedBones = EditorGlobals.actions.weightsTool.selectedBones;
                FloatArray initialWeights = EditorGlobals.actions.weightsTool.initialWeights;
                int vertexCount = EditorGlobals.editor.selectionMgr.selectedVertices.size;
                for (int j = 0; j < vertexCount; ++j) {
                    int vertexIndex = EditorGlobals.editor.selectionMgr.selectedVertices.get(j).vertexIndex;
                    attachment.weights.adjustVertexWeights(initialWeights, j * attachment.weights.bones.size, selectedBones, vertexIndex, valueSlider.value / 100.0f, KeyOffsetMode.absolute, 0.0f, false);
                }
                if (attachment instanceof MeshAttachmentModel) {
                    ((MeshAttachmentModel)attachment).updateTriangleOrder();
                }
            }
        });
        this.bonesList.addListener(new ClickListener(1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                Array<BoneModel> bones = bonesList.getItems();
                int rowIndex = Math.min(bones.size - 1, (int)((bonesList.getHeight() - y) / bonesList.getItemHeight()));
                if (rowIndex < 0) {
                    return;
                }
                BoneModel selectedBone = bones.get(rowIndex);
                EditorGlobals.tree.selectItem(selectedBone, true);
                EditorGlobals.editor.selectionMgr.selectOnly(selectedBone);
            }
        });
        this.bonesList.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                ArraySelection selection = bonesList.getSelection();
                if (selection.isEmpty()) {
                    return;
                }
                savedBoneSelection.clear(1024);
                savedBoneSelection.addAll(selection.items());
            }
        });
        this.updateBindingsButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                VertexAttachmentModel attachment = getAttachment(false);
                if (attachment != null) {
                    if (!attachment.weighted) {
                        return;
                    }
                    attachment.weights.updateBindings();
                } else if (EditorGlobals.editor.selectionMgr.isSelectionOfType(VertexAttachmentModel.class)) {
                    Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                    for (int j = 0; j < EditorGlobals.editor.selectionMgr.selected.size; ++j) {
                        VertexAttachmentModel vertexAttachmentModel = (VertexAttachmentModel)selectedItems[j];
                        if (!vertexAttachmentModel.weighted) continue;
                        vertexAttachmentModel.weights.updateBindings();
                    }
                }
            }
        });
        EventListener displayOptionsListener = (EventListener)(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                EditorActionManager editorActionManager = EditorGlobals.actions;
                editorActionManager.setTool(editorActionManager.weightsTool);
            }
        });
        this.piesCheckBox.addListener(displayOptionsListener);
        this.overlayCheckBox.addListener(displayOptionsListener);
        this.selectedCheckBox.addListener(displayOptionsListener);
        Gdx.app.postRunnable(new Runnable() {
            @Override
            public void run() {
                modeSelectBox.setSelectedIndex(EditorGlobals.prefs.weightsMode.ordinal() + 1);
                updateMode();
            }
        });
    }

    void updateMode() {
        Table actor = this.modeContentCell.getActor();
        this.valueSlider.removeListener(this.paintWeightTooltip);
        this.valueSlider.removeListener(this.directWeightTooltip);
        WeightEditMode mode;
        EditorGlobals.prefs.weightsMode = mode = WeightEditMode.VALUES[this.modeSelectBox.getSelectedIndex() - 1];
        EditorGlobals.prefs.save();
        float targetHeight;
        switch (mode) {
            case direct:
                if (this.weightEditMode != WeightEditMode.direct) {
                    this.savedStrengthValue = this.valueSlider.value;
                }
                targetHeight = actor.getPrefHeight() - this.valueSlider.getY();
                this.valueLabel.setText(EditorGlobals.localize("Weight:"));
                this.valueSlider.addListener(this.directWeightTooltip);
                break;
            case replace: 
            case add: 
            case remove:
                if (this.weightEditMode == WeightEditMode.direct) {
                    this.valueSlider.setValue(this.savedStrengthValue);
                }
                targetHeight = actor.getPrefHeight();
                this.valueLabel.setText((mode == WeightEditMode.replace ? EditorGlobals.localize("Weight:") : EditorGlobals.localize("Strength:")));
                this.valueSlider.addListener(this.paintWeightTooltip);
                break;
            default:
                throw new RuntimeException();
        }
        this.weightEditMode = mode;
        EditorGlobals.finishActions(actor);
        float currentHeight = this.modeContentCell.getPrefHeight();
        if (!MathUtils.isEqual(currentHeight, targetHeight)) {
            actor.addAction(new ModeContentHeightAction(this, EditorGlobals.advancedPrefs.animations ? 0.25f : 0.1f, currentHeight, targetHeight, actor));
        }
        this.updateUi();
    }

    IntArray getTargetVertices(VertexAttachmentModel attachment) {
        IntArray vertices = new IntArray();
        int count = EditorGlobals.editor.selectionMgr.selectedVertices.size;
        int i;
        for (i = 0; i < count; ++i) {
            vertices.add(EditorGlobals.editor.selectionMgr.selectedVertices.get(i).vertexIndex);
        }
        if (vertices.isEmpty()) {
            vertices = new IntArray(attachment.vertices.size);
            count = attachment.vertices.size;
            for (i = 0; i < count; i += 2) {
                vertices.add(i);
            }
        }
        return vertices;
    }

    public void rebuildBonesList() {
        this.currentAttachment = null;
        Object[] selectedBones = this.bonesList.getSelection().toArray().toArray(Object[]::new);
        this.bonesList.setItems(new BoneModel[0]);
        this.updateUi();
        for (Object bone : selectedBones) {
            if (!this.bonesList.getItems().contains((BoneModel)bone, true)) continue;
            this.bonesList.getSelection().add((BoneModel)bone);
        }
    }

    public VertexAttachmentModel getAttachment(boolean useSource) {
        VertexAttachmentModel attachment;
        if (EditorGlobals.editor.selectionMgr instanceof BindMeshBonesMode) {
            attachment = ((BindMeshBonesMode)EditorGlobals.editor.selectionMgr).vertexAttachmentModel;
        } else if (EditorGlobals.actions.selected.size != 1) {
            attachment = null;
        } else {
            Object selected = EditorGlobals.actions.selected.orderedItems().first();
            attachment = selected instanceof VertexAttachmentModel ? (VertexAttachmentModel)selected : null;
        }
        VertexAttachmentModel sourceAttachment = EditorGlobals.getSourceAttachment(attachment);
        if (useSource) {
            attachment = sourceAttachment;
        }
        boolean bonesChanged = false;
        if (sourceAttachment == null || !sourceAttachment.weighted) {
            if (this.bonesList.getItems().size != 0) {
                bonesChanged = true;
            }
        } else if (!this.bonesList.getItems().equals(sourceAttachment.weights.bones)) {
            bonesChanged = true;
        }
        if (bonesChanged || sourceAttachment != this.currentAttachment) {
            this.currentAttachment = sourceAttachment;
            if (sourceAttachment != null && EditorGlobals.editor.selectionMgr.selectionBox == EditorGlobals.actions.weightsTool) {
                EditorViewManager.restoreView(EditorView.weights);
            }
            if (sourceAttachment == null || !sourceAttachment.weighted) {
                this.bonesList.setItems(new BoneModel[0]);
            } else {
                this.bonesList.setItems(sourceAttachment.weights.bones);
            }
            if (this.savedBoneSelection.notEmpty()) {
                for (Object savedBone : this.savedBoneSelection.iterator().toArray()) {
                    if (!this.bonesList.getItems().contains(savedBone, true)) continue;
                    this.bonesList.getSelection().add(savedBone);
                }
            }
        }
        return attachment;
    }

    public boolean hasAttachment() {
        return this.getAttachment(true) != null;
    }

    public void updateUi() {
        VertexAttachmentModel attachment = this.getAttachment(true);
        boolean isMesh = attachment instanceof MeshAttachmentModel;
        this.autoButton.setDisabled(!isMesh || attachment == null || attachment.weights.bones.size <= 1);
        this.smoothButton.setDisabled(attachment == null || attachment.weights.bones.size <= 1);
        if (attachment != null && attachment.weighted) {
            this.updateBindingsButton.setDisabled(false);
        } else {
            boolean noneWeighted = true;
            if (EditorGlobals.editor.selectionMgr.isSelectionOfType(VertexAttachmentModel.class)) {
                Object[] selectedItems = EditorGlobals.editor.selectionMgr.selected.orderedItems().items;
                for (int i = 0; i < EditorGlobals.editor.selectionMgr.selected.size; ++i) {
                    if (((VertexAttachmentModel)selectedItems[i]).weighted) {
                        noneWeighted = false;
                        break;
                    }
                }
            }
            this.updateBindingsButton.setDisabled(noneWeighted);
        }
        boolean bindDisabled;
        if (EditorGlobals.editor.animateMode) {
            bindDisabled = true;
        } else if (attachment != null) {
            bindDisabled = false;
        } else {
            bindDisabled = !EditorGlobals.editor.selectionMgr.isSelectionOfType(BoneModel.class) || EditorGlobals.editor.selectionMgr.getSelectedSkeletons().size != 1;
        }
        this.bindButton.setDisabled(bindDisabled);
        this.removeButton.setDisabled(attachment == null || EditorGlobals.editor.animateMode || this.bonesList.getSelection().first() == null);
        this.selectVertsButton.setDisabled(attachment == null || this.bonesList.getSelection().first() == null);
        this.piesCheckBox.setDisabled(attachment == null);
        this.overlayCheckBox.setDisabled(!isMesh);
        this.selectedCheckBox.setDisabled(attachment == null);
        this.pruneButton.setDisabled(true);
        Object[] actionSelectedItems = EditorGlobals.actions.selected.orderedItems().items;
        for (int i = 0, n = EditorGlobals.actions.selected.size; i < n; ++i) {
            Object selectedItem = actionSelectedItems[i];
            if (selectedItem instanceof VertexAttachmentModel && ((VertexAttachmentModel)selectedItem).weights.bones.size != 1) {
                this.pruneButton.setDisabled(false);
                break;
            }
        }
        if (attachment == null) {
            this.valueSlider.setDisabled(this.isDirectMode());
            return;
        }
        float commonWeight = -1.0f;
        int selectedCount = EditorGlobals.editor.selectionMgr.selectedVertices.size;
        vertexLoop: for (int i = 0; i < selectedCount; ++i) {
            int vertexIndex = EditorGlobals.editor.selectionMgr.selectedVertices.get(i).vertexIndex;
            WeightedVertexData vertexWeights = attachment.weights.weights.get(vertexIndex >> 1);
            int boneCount = attachment.weights.bones.size;
            for (int boneIndex = 0; boneIndex < boneCount; ++boneIndex) {
                if (this.bonesList.getSelection().contains(attachment.weights.bones.get(boneIndex))) {
                    float weight = vertexWeights.floatItems.get(boneIndex);
                    if (commonWeight == -1.0f) {
                        commonWeight = weight;
                    } else if (Math.abs(weight - commonWeight) > 9.9999E-5f) {
                        commonWeight = -1.0f;
                        break vertexLoop;
                    }
                }
            }
        }
        if (this.isPaintMode()) {
            this.valueSlider.setDisabled(false);
        } else {
            this.valueSlider.setDisabled(EditorGlobals.editor.selectionMgr.selectedVertices.isEmpty() || this.bonesList.getSelection().isEmpty());
            boolean isMixed = commonWeight == -1.0f;
            if (isMixed) {
                commonWeight = 0.0f;
            }
            if (!EditorGlobals.isEqual(this.valueSlider.value, commonWeight * 100.0f, 0.001f)) {
                this.updating = true;
                this.valueSlider.setValue(commonWeight * 100.0f);
                if (isMixed) {
                    this.valueSlider.textField.setText("");
                }
                this.updating = false;
            }
        }
    }

    @Override
    public void draw(Batch batch, float parentAlpha) {
        this.updateUi();
        super.draw(batch, parentAlpha);
    }

    public boolean isOverlayEnabled() {
        return this.overlayCheckBox.isChecked() && this.currentAttachment != null && EditorView.weights.getPane() != null;
    }

    public boolean isSelectedOnly() {
        return this.selectedCheckBox.isChecked() && this.currentAttachment != null && EditorView.weights.getPane() != null;
    }

    public boolean isPaintMode() {
        return this.modeSelectBox.getSelectedIndex() > 1;
    }

    public boolean isDirectMode() {
        return this.modeSelectBox.getSelectedIndex() == 1;
    }

    void computeAutoWeights(MeshAttachmentModel targetMesh, MeshAttachmentModel sourceMesh, boolean showToast) {
        try {
            boolean validate = false;
            AutoWeightsResult calculatorData = new AutoWeightsCalculator().computeAutoWeights(sourceMesh, showToast, validate);
            if (calculatorData == null) {
                return;
            }
            boolean hasSelectedVertices = EditorGlobals.editor.selectionMgr.selectedVertices.notEmpty();
            boolean hasPartialVertexSelection = hasSelectedVertices && EditorGlobals.editor.selectionMgr.selectedVertices.size != sourceMesh.vertices.size / 2;
            boolean hasPartialBoneSelection = this.bonesList.getSelection().notEmpty() && this.bonesList.getSelection().items().size != this.bonesList.getItems().size;
            if (calculatorData.bones.size == 1 && !hasSelectedVertices) {
                BoneModel bone = calculatorData.bones.first();
                int vertexIndex = 0;
                int vertexCount = sourceMesh.vertices.size >> 1;
                while (vertexIndex < vertexCount) {
                    WeightedVertexData vertexWeights = sourceMesh.weights.weights.get(vertexIndex);
                    UndoManager.record(vertexWeights.floatItems);
                    int boneCount = sourceMesh.weights.bones.size;
                    for (int boneIndex = 0; boneIndex < boneCount; ++boneIndex) {
                        vertexWeights.floatItems.set(boneIndex, sourceMesh.weights.bones.get(boneIndex) == bone ? 1.0f : 0.0f);
                    }
                    ++vertexIndex;
                }
                if (hasPartialBoneSelection) {
                    EditorGlobals.ui.showToast(EditorGlobals.localize("Auto weights were computed for the selected bones."));
                }
                return;
            }
            int handleCount = calculatorData.boneSegments.length / 2 + calculatorData.bonePointIndices.length;
            float[] computedWeights = new float[calculatorData.vertices.length / 2 * handleCount];
            if (!BoundedBiharmonicWeights.compute(calculatorData.bonePoints, calculatorData.boneSegments, calculatorData.bonePointIndices, calculatorData.vertices, calculatorData.triangles, computedWeights)) {
                if (showToast) {
                    EditorGlobals.ui.showToast(EditorGlobals.localize("Sorry, weights could not be computed."));
                }
                return;
            }
            float[] meshWeights = new float[calculatorData.meshVertices.length / 2 * handleCount];
            Vector2 vec = new Vector2();
            int vertexIdx = 0;
            int weightIndex = calculatorData.meshVertices.length;
            while (vertexIdx < weightIndex) {
                vec.set(calculatorData.meshVertices[vertexIdx], calculatorData.meshVertices[vertexIdx + 1]);
                float minDistSq = Integer.MAX_VALUE;
                int nearestVertexIndex = 0;
                int sampleIndex = 0;
                int sampleCount = calculatorData.vertices.length;
                while (sampleIndex < sampleCount) {
                    float distSq = vec.dst2(calculatorData.vertices[sampleIndex], calculatorData.vertices[sampleIndex + 1]);
                    if (distSq < minDistSq) {
                        minDistSq = distSq;
                        nearestVertexIndex = sampleIndex;
                    }
                    sampleIndex += 2;
                }
                sampleIndex = vertexIdx / 2 * handleCount;
                sampleCount = nearestVertexIndex / 2 * handleCount;
                for (int handleIndex = 0; handleIndex < handleCount; ++handleIndex) {
                    meshWeights[sampleIndex + handleIndex] = computedWeights[sampleCount + handleIndex];
                }
                vertexIdx += 2;
            }
            UndoManager.beginGroup();
            vertexIdx = 0;
            weightIndex = 0;
            int totalVertices = sourceMesh.vertices.size >> 1;
            while (vertexIdx < totalVertices) {
                WeightedVertexData targetVertexWeights = sourceMesh.weights.weights.get(vertexIdx);
                boolean shouldUpdateVertex = !hasSelectedVertices || EditorGlobals.editor.selectionMgr.isVertexSelected(targetMesh, vertexIdx << 1, false);
                if (shouldUpdateVertex) {
                    UndoManager.record(targetVertexWeights.floatItems);
                    int targetBoneCount = sourceMesh.weights.bones.size;
                    for (int targetBoneIndex = 0; targetBoneIndex < targetBoneCount; ++targetBoneIndex) {
                        targetVertexWeights.floatItems.set(targetBoneIndex, 0.0f);
                    }
                }
                for (BoneModel boneObj : calculatorData.bones) {
                    int boneListIndex = sourceMesh.weights.bones.indexOf(boneObj, true);
                    if (boneListIndex == -1) continue;
                    if (shouldUpdateVertex) {
                        targetVertexWeights.floatItems.set(boneListIndex, MathUtils.clamp(meshWeights[weightIndex], 0.0f, 1.0f));
                    }
                    ++weightIndex;
                }
                ++vertexIdx;
            }
            if (hasPartialVertexSelection && hasPartialBoneSelection) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("Auto weights were computed for the selected bones and vertices."));
            } else if (hasPartialVertexSelection) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("Auto weights were computed for the selected vertices."));
            } else if (hasPartialBoneSelection) {
                EditorGlobals.ui.showToast(EditorGlobals.localize("Auto weights were computed for the selected bones."));
            }
        }
        catch (Throwable ex) {
            EditorGlobals.ui.showToast(EditorGlobals.localize("Sorry, weights could not be computed."));
            EditorGlobals.logError("Unable to compute weights:", ex);
        }
    }

    static final class ModeContentHeightAction extends TemporalAction {
        private float startHeight;
        private float endHeight;
        private Table modeTable;
        private WeightsPanel weightsPanel;

        ModeContentHeightAction(WeightsPanel panel, float duration, float startHeight, float endHeight, Table modeTable) {
            super(duration);
            this.weightsPanel = panel;
            this.startHeight = startHeight;
            this.endHeight = endHeight;
            this.modeTable = modeTable;
        }

        @Override
        public void update(float percent) {
            this.weightsPanel.modeContentCell.height(Interpolation.pow2Out.apply(this.startHeight, this.endHeight, percent));
            this.modeTable.invalidateHierarchy();
        }
    }
}
