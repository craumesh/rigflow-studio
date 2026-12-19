package com.ownProject.rigflow.editor.properties.constraint;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.ui.Cell;
import com.badlogic.gdx.scenes.scene2d.ui.ImageButton;
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.Value;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener.ChangeEvent;
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener;
import com.badlogic.gdx.utils.Array;
import com.ownProject.rigflow.editor.app.EditorGlobals;
import com.ownProject.rigflow.editor.model.AnimationKeyStateManager;
import com.ownProject.rigflow.editor.model.AnimationModel;
import com.ownProject.rigflow.editor.model.AttachmentModel;
import com.ownProject.rigflow.editor.model.BoneModel;
import com.ownProject.rigflow.editor.model.EditorModelBase;
import com.ownProject.rigflow.editor.model.PathAttachmentModel;
import com.ownProject.rigflow.editor.model.PathConstraintModel;
import com.ownProject.rigflow.editor.model.SkinMembershipService;
import com.ownProject.rigflow.editor.model.SkinModel;
import com.ownProject.rigflow.editor.properties.PropertyGroupBox;
import com.ownProject.rigflow.editor.properties.PropertyGroupHeader;
import com.ownProject.rigflow.editor.runtime.constraint.PositionMode;
import com.ownProject.rigflow.editor.runtime.constraint.RotateMode;
import com.ownProject.rigflow.editor.runtime.constraint.SpacingMode;
import com.ownProject.rigflow.editor.tool.mode.AddPathConstraintBoneMode;
import com.ownProject.rigflow.editor.tree.ItemTreeNode;
import com.ownProject.rigflow.editor.tree.TreePanel;
import com.ownProject.rigflow.editor.ui.dialog.RenameNamedItemDialog;
import com.ownProject.rigflow.editor.ui.pane.OverlayStack;
import com.ownProject.rigflow.editor.ui.tooltip.EditorTooltip;
import com.ownProject.rigflow.editor.ui.widget.CollapsibleSection;
import com.ownProject.rigflow.editor.ui.widget.EditorCheckBox;
import com.ownProject.rigflow.editor.ui.widget.EditorSelectBox;
import com.ownProject.rigflow.editor.ui.widget.NumericSlider;
import com.ownProject.rigflow.editor.undo.UndoManager;

public final class PathConstraintEditPanel extends PathConstraintPropertyPanel {
    private PropertyGroupBox mixGroupBox = new PropertyGroupBox();
    private PropertyGroupBox settingsGroupBox = new PropertyGroupBox();
    PathConstraintModel pathConstraintModel;
    SkinModel currentSkin;
    boolean updating;
    boolean isSyncingSliders;
    final SelectBox<String> positionModeSelectBox = new EditorSelectBox(true, "hover");
    final SelectBox<String> spacingModeSelectBox = new EditorSelectBox(true, "hover");
    final SelectBox<String> rotateModeSelectBox = new EditorSelectBox(true, "hover");
    NumericSlider pathpositionSlider;
    NumericSlider pathspacingSlider;
    NumericSlider pathrotateSlider;
    NumericSlider pathtranslateSlider;
    NumericSlider pathrotateoffsetSlider;
    EditorCheckBox linkSlidersCheckBox;
    private Cell positionSliderCell;
    private Cell spacingSliderCell;
    private ImageButton positionKeyButton = new ImageButton(EditorGlobals.skin, "keyNone");
    private ImageButton spacingKeyButton = new ImageButton(EditorGlobals.skin, "keyNone");
    private ImageButton mixKeyButton = new ImageButton(EditorGlobals.skin, "keyNone");
    private InputListener inputListener = new InputListener() {
        @Override
        public boolean touchDown(InputEvent inputEvent, float x, float y, int pointer, int button) {
            EditorGlobals.viewport.isEditingPathConstraint = true;
            return true;
        }

        @Override
        public void touchUp(InputEvent inputEvent, float x, float y, int pointer, int button) {
            EditorGlobals.viewport.isEditingPathConstraint = false;
        }
    };

    public PathConstraintEditPanel() {
        this.duplicateButton.setDisabled(true);
        this.positionModeSelectBox.setItems(EditorGlobals.localize("Fixed"), EditorGlobals.localize("Percent"));
        this.spacingModeSelectBox.setItems(EditorGlobals.localize("Length"), EditorGlobals.localize("Fixed"), EditorGlobals.localize("Percent"));
        this.rotateModeSelectBox.setItems(EditorGlobals.localize("Tangent"), EditorGlobals.localize("Chain"), EditorGlobals.localize("Chain Scale"));
        this.pathrotateoffsetSlider = new NumericSlider("pathrotateoffset", -180.0f, 180.0f, 0.1f, "blank", "noTrackRound");
        this.pathrotateoffsetSlider.slider.setSnapToValues(3.0f, new float[]{0.0f});
        this.pathrotateoffsetSlider.addViewportHighlightListener();
        this.pathrotateoffsetSlider.addListener(this.inputListener);
        this.pathrotateSlider = new NumericSlider("pathrotate", 0.0f, 100.0f, 0.1f, "blank", "noTrackRoundFill");
        this.pathrotateSlider.bgSeparatorVertDrawable = null;
        this.pathrotateSlider.addViewportHighlightListener();
        this.pathrotateSlider.addListener(this.inputListener);
        this.pathtranslateSlider = new NumericSlider("pathtranslate", 0.0f, 100.0f, 0.1f, "blank", "noTrackRoundFill");
        this.pathtranslateSlider.bgSeparatorVertDrawable = null;
        this.pathtranslateSlider.addViewportHighlightListener();
        this.pathtranslateSlider.addListener(this.inputListener);
        Table positionTable = new Table();
        positionTable.pad(0.0f, 0.0f, 1.0f, -4.0f).defaults().space(1.0f);
        this.positionSliderCell = positionTable.add().growX();
        positionTable.add(this.positionKeyButton).padRight(1.0f);
        positionTable.add(new OverlayStack(this.positionModeSelectBox)).padBottom(-1.0f);
        Table spacingTable = new Table();
        spacingTable.pad(0.0f, 0.0f, 0.0f, -4.0f).defaults().space(1.0f);
        this.spacingSliderCell = spacingTable.add().growX();
        spacingTable.add(this.spacingKeyButton).padRight(1.0f);
        spacingTable.add(new OverlayStack(this.spacingModeSelectBox)).padBottom(-1.0f);
        Table rotateTable = new Table();
        rotateTable.pad(0.0f, 0.0f, 0.0f, -4.0f).defaults().space(1.0f);
        rotateTable.add(new OverlayStack(this.pathrotateSlider)).growX();
        rotateTable.add(new OverlayStack(this.rotateModeSelectBox)).padBottom(-1.0f);
        Actor[] actors = new Actor[]{spacingTable};
        PropertyGroupHeader propertyGroupHeader = new PropertyGroupHeader("icon-spacing", EditorGlobals.localize("Spacing"));
        this.mainGroupBox.addRow(false, propertyGroupHeader, actors);
        actors = new Actor[]{positionTable};
        propertyGroupHeader = new PropertyGroupHeader("icon-position", EditorGlobals.localize("Position"));
        this.mainGroupBox.addRow(true, propertyGroupHeader, actors);
        actors = new Actor[]{new OverlayStack(this.pathrotateoffsetSlider)};
        propertyGroupHeader = new PropertyGroupHeader("icon-rotate", EditorGlobals.localize("Rotate"));
        this.mixGroupBox.addRow(true, propertyGroupHeader, actors);
        actors = new Actor[]{rotateTable};
        propertyGroupHeader = new PropertyGroupHeader("icon-rotate", EditorGlobals.localize("Rotate"));
        this.settingsGroupBox.addRow(false, propertyGroupHeader, actors);
        actors = new Actor[]{new OverlayStack(this.pathtranslateSlider)};
        propertyGroupHeader = new PropertyGroupHeader("icon-translate", EditorGlobals.localize("Translate"));
        this.settingsGroupBox.addRow(true, propertyGroupHeader, actors);
        this.linkSlidersCheckBox = new EditorCheckBox(EditorGlobals.localize("Link sliders"));
        CollapsibleSection mixSection = new CollapsibleSection(EditorGlobals.localize("Mix"));
        mixSection.getCell(mixSection.collapseButton).minWidth(Value.prefWidth);
        mixSection.getCell(mixSection.headerTable).fillX();
        mixSection.headerTable.add(this.mixKeyButton).expandX().left().padBottom(-2.0f);
        mixSection.headerTable.add(this.linkSlidersCheckBox);
        mixSection.contentTable.add(this.settingsGroupBox).growX();
        CollapsibleSection offsetSection = new CollapsibleSection(EditorGlobals.localize("Offset"));
        offsetSection.collapseInAnimateMode = true;
        offsetSection.contentTable.add(this.mixGroupBox).growX();
        this.contentTable.add(offsetSection).growX().row();
        this.contentTable.add(mixSection).growX();
        new EditorTooltip(this.pathrotateSlider, EditorGlobals.localizeTooltip("The percentage of influence the constraint has on rotation"));
        new EditorTooltip(this.pathtranslateSlider, EditorGlobals.localizeTooltip("The percentage of influence the constraint has on translation"));
        new EditorTooltip(this.positionModeSelectBox, EditorGlobals.localizeTooltip("Determines how the first bone position is defined"));
        new EditorTooltip(this.spacingModeSelectBox, EditorGlobals.localizeTooltip("Determines how the spacing between bones is defined"));
        new EditorTooltip(this.rotateModeSelectBox, EditorGlobals.localizeTooltip("Determines how the bones are rotated"));
        this.slotLabelWidget.addListener(new ClickListener(-1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                EditorGlobals.editor.cancelMode();
                EditorModelBase target = pathConstraintModel.targetSlot;
                TreePanel treePanel = EditorGlobals.tree;
                if (!treePanel.selectItem(target, true)) {
                    target = pathConstraintModel.targetSlot.drawOrderPart;
                    treePanel = EditorGlobals.tree;
                    treePanel.selectItem(target, true);
                }
                EditorGlobals.tree.refreshTree();
            }
        });
        this.slotPathLabelWidget.addListener(new ClickListener(-1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                EditorGlobals.editor.cancelMode();
                AttachmentModel attachment = pathConstraintModel.targetSlot.getResolvedAttachment();
                if (!(attachment instanceof PathAttachmentModel)) {
                    attachment = null;
                }
                EditorGlobals.tree.selectItem(attachment, true);
                EditorGlobals.tree.refreshTree();
            }
        });
        this.linkSlidersCheckBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginAndRecord(pathConstraintModel);
                pathConstraintModel.linkSliders = linkSlidersCheckBox.isChecked();
                UndoManager.commitGroup();
                if (!linkSlidersCheckBox.isChecked()) {
                    return;
                }
                float mix = pathrotateSlider.value;
                mix = Math.max(mix, pathtranslateSlider.value);
                pathrotateSlider.setValue(mix);
                pathtranslateSlider.setValue(mix);
            }
        });
        this.pathrotateoffsetSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (updating) {
                    return;
                }
                if (pathrotateoffsetSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(pathConstraintModel);
                }
                pathConstraintModel.offsetRotation = pathrotateoffsetSlider.value;
            }
        });
        this.pathrotateSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (updating) {
                    return;
                }
                if (!isSyncingSliders && pathrotateSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(pathConstraintModel);
                }
                pathConstraintModel.setRotateMix(pathrotateSlider.value / 100.0f);
                if (!isSyncingSliders) {
                    if (linkSlidersCheckBox.isChecked()) {
                        isSyncingSliders = true;
                        pathtranslateSlider.setValue(pathrotateSlider.value);
                        isSyncingSliders = false;
                    }
                    AnimationKeyStateManager.scheduleAutoKey(false);
                    AnimationKeyStateManager.refreshKeyState(pathConstraintModel);
                    updateKeyButtons();
                }
            }
        });
        this.pathtranslateSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (updating) {
                    return;
                }
                if (!isSyncingSliders && pathtranslateSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(pathConstraintModel);
                }
                pathConstraintModel.setTranslateMix(pathtranslateSlider.value / 100.0f);
                if (!isSyncingSliders) {
                    if (linkSlidersCheckBox.isChecked()) {
                        isSyncingSliders = true;
                        pathrotateSlider.setValue(pathtranslateSlider.value);
                        isSyncingSliders = false;
                    }
                    AnimationKeyStateManager.scheduleAutoKey(false);
                    AnimationKeyStateManager.refreshKeyState(pathConstraintModel);
                    updateKeyButtons();
                }
            }
        });
        this.positionModeSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginAndRecord(pathConstraintModel);
                if (pathConstraintModel.positionMode == PositionMode.percent) {
                    pathConstraintModel.setupPosition *= 100.0f;
                }
                pathConstraintModel.positionMode = PositionMode.positionModeArray[positionModeSelectBox.getSelectedIndex()];
                if (pathConstraintModel.positionMode == PositionMode.percent) {
                    pathConstraintModel.setupPosition /= 100.0f;
                }
                rebuildPositionSlider();
            }
        });
        this.spacingModeSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginAndRecord(pathConstraintModel);
                if (pathConstraintModel.spacingMode == SpacingMode.percent) {
                    pathConstraintModel.setupSpacing *= 100.0f;
                }
                pathConstraintModel.spacingMode = SpacingMode.spacingModeArray[spacingModeSelectBox.getSelectedIndex()];
                if (pathConstraintModel.spacingMode == SpacingMode.percent) {
                    pathConstraintModel.setupSpacing /= 100.0f;
                }
                rebuildSpacingSlider();
            }
        });
        this.rotateModeSelectBox.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                UndoManager.beginAndRecord(pathConstraintModel);
                pathConstraintModel.rotateMode = RotateMode.rotateModeArray[rotateModeSelectBox.getSelectedIndex()];
            }
        });
        this.positionKeyButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                AnimationKeyStateManager.keyPathPosition(pathConstraintModel);
            }
        });
        this.spacingKeyButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                AnimationKeyStateManager.keyPathSpacing(pathConstraintModel);
            }
        });
        this.mixKeyButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                AnimationKeyStateManager.keyPathMix(pathConstraintModel);
            }
        });
        this.boneLabelWidget.addListener(new ClickListener(-1) {
            @Override
            public void clicked(InputEvent inputEvent, float x, float y) {
                EditorGlobals.editor.cancelMode();
                EditorGlobals.tree.selectItem(pathConstraintModel.bones.first(), true);
                EditorGlobals.editor.selectionMgr.selectOnly(pathConstraintModel.bones.first());
            }
        });
        this.editBonesButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!editBonesButton.isChecked()) {
                    EditorGlobals.editor.cancelMode();
                    return;
                }
                EditorGlobals.editor.setMode(new AddPathConstraintBoneMode(pathConstraintModel));
            }
        });
        this.editTargetButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (!editTargetButton.isChecked()) {
                    EditorGlobals.editor.cancelMode();
                    return;
                }
                EditorGlobals.editor.setMode(new ChangePathConstraintTargetMode(pathConstraintModel));
            }
        });
        this.skinRemoveButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                SkinMembershipService.removeConstraintsFromSkins(Array.with(pathConstraintModel), Array.with(currentSkin));
            }
        });
    }

     void rebuildPositionSlider() {
        float position = this.pathConstraintModel.setupPosition;
        switch (this.pathConstraintModel.positionMode) {
            case percent:
                this.pathpositionSlider = new NumericSlider("pathposition", 0.0f, 100.0f, 0.01f, "blank", "noTrackRoundFill") {
                    @Override
                    public float getSnapValue(float value) {
                        if (value > -15.0f && value < 0.0f) {
                            return 0.0f;
                        }
                        if (value < 115.0f && value > 100.0f) {
                            return 100.0f;
                        }
                        return super.getSnapValue(value);
                    }
                };
                this.pathpositionSlider.slider.setSnapToValues(3.0f, new float[]{0.0f, 100.0f});
                this.pathpositionSlider.bgSeparatorVertDrawable = null;
                this.pathpositionSlider.decimals = 2;
                position *= 100.0f;
                break;
            case fixed:
                this.pathpositionSlider = new NumericSlider("pathposition", -300.0f, 300.0f, 0.1f, "blank", "noTrackRound");
                this.pathpositionSlider.slider.setSnapToValues(3.0f, new float[]{0.0f});
        }
        this.pathpositionSlider.minValue = Integer.MIN_VALUE;
        this.pathpositionSlider.maxValue = Integer.MAX_VALUE;
        this.pathpositionSlider.addViewportHighlightListener();
        this.pathpositionSlider.setValue(position);
        this.pathpositionSlider.addListener(this.inputListener);
        this.positionSliderCell.setActor(new OverlayStack(this.pathpositionSlider));
        new EditorTooltip(this.pathpositionSlider, EditorGlobals.localizeTooltip("The position along the path to place the first bone"));
        this.pathpositionSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (updating) {
                    return;
                }
                if (!isSyncingSliders && pathpositionSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(pathConstraintModel);
                }
                float position = pathpositionSlider.value;
                if (pathConstraintModel.positionMode == PositionMode.percent) {
                    position /= 100.0f;
                }
                pathConstraintModel.setPosition(position);
                AnimationKeyStateManager.scheduleAutoKey(false);
                AnimationKeyStateManager.refreshKeyState(pathConstraintModel);
                updateKeyButtons();
            }
        });
    }

     void rebuildSpacingSlider() {
        float spacing = this.pathConstraintModel.setupSpacing;
        switch (this.pathConstraintModel.spacingMode) {
            case length:
                this.pathspacingSlider = new NumericSlider("pathspacing", -100.0f, 100.0f, 0.1f, "blank", "noTrackRound");
                this.pathspacingSlider.slider.setSnapToValues(3.0f, new float[]{0.0f});
                this.pathspacingSlider.minValue = Integer.MIN_VALUE;
                this.pathspacingSlider.maxValue = Integer.MAX_VALUE;
                break;
            case fixed:
                this.pathspacingSlider = new NumericSlider("pathspacing", 0.0f, 200.0f, 0.1f, "blank", "noTrackRound");
                this.pathspacingSlider.maxValue = Integer.MAX_VALUE;
                this.pathspacingSlider.bgSeparatorVertDrawable = null;
                break;
            case percent:
                this.pathspacingSlider = new NumericSlider("pathspacing", 0.0f, 100.0f, 0.01f, "blank", "noTrackRoundFill");
                this.pathspacingSlider.decimals = 2;
                this.pathspacingSlider.maxValue = Integer.MAX_VALUE;
                this.pathspacingSlider.bgSeparatorVertDrawable = null;
                spacing *= 100.0f;
        }
        this.pathspacingSlider.addViewportHighlightListener();
        this.pathspacingSlider.setValue(spacing);
        this.pathspacingSlider.addListener(this.inputListener);
        this.spacingSliderCell.setActor(new OverlayStack(this.pathspacingSlider));
        new EditorTooltip(this.pathspacingSlider, EditorGlobals.localizeTooltip("The spacing between bones"));
        this.pathspacingSlider.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent changeEvent, Actor actor) {
                if (updating) {
                    return;
                }
                if (!isSyncingSliders && pathspacingSlider.shouldRecordUndo) {
                    UndoManager.beginAndRecord(pathConstraintModel);
                }
                float spacing = pathspacingSlider.value;
                if (pathConstraintModel.spacingMode == SpacingMode.percent) {
                    spacing /= 100.0f;
                }
                pathConstraintModel.setSpacing(spacing);
                AnimationKeyStateManager.scheduleAutoKey(false);
                AnimationKeyStateManager.refreshKeyState(pathConstraintModel);
                updateKeyButtons();
            }
        });
    }

    @Override
    public void act(float delta) {
        super.act(delta);
        if (EditorGlobals.editor.animateMode) {
            this.updating = true;
            float positionScale = this.pathConstraintModel.positionMode == PositionMode.percent ? 100.0f : 1.0f;
            if (!EditorGlobals.isEqual(this.pathpositionSlider.value, this.pathConstraintModel.animatePosition * positionScale, 1.0E-4f)) {
                this.pathpositionSlider.setValue(this.pathConstraintModel.animatePosition * positionScale);
            }
            float spacingScale = this.pathConstraintModel.spacingMode == SpacingMode.percent ? 100.0f : 1.0f;
            if (!EditorGlobals.isEqual(this.pathspacingSlider.value, this.pathConstraintModel.animateSpacing * spacingScale, 1.0E-4f)) {
                this.pathspacingSlider.setValue(this.pathConstraintModel.animateSpacing * spacingScale);
            }
            if (!EditorGlobals.isEqual(this.pathrotateSlider.value, this.pathConstraintModel.animateRotateMix * 100.0f, 0.01f)) {
                this.pathrotateSlider.setValue(this.pathConstraintModel.animateRotateMix * 100.0f);
            }
            if (!EditorGlobals.isEqual(this.pathtranslateSlider.value, this.pathConstraintModel.animateTranslateMix * 100.0f, 0.01f)) {
                this.pathtranslateSlider.setValue(this.pathConstraintModel.animateTranslateMix * 100.0f);
            }
            this.updating = false;
        }
    }

    @Override
    public void onFocus() {
        EditorGlobals.tree.selectItem(this.pathConstraintModel, false);
        EditorGlobals.tree.scrollToSelection(true);
    }

    @Override
    public void onDelete() {
        EditorGlobals.projectActions.confirmDeletePathConstraints();
    }

    @Override
    public void onRename() {
        RenameNamedItemDialog.forPathConstraint(this.pathConstraintModel).show(EditorGlobals.stage);
    }

    @Override
    public void setSelection(Array<ItemTreeNode> selection) {
        ItemTreeNode itemTreeNode = selection.first();
        Object parentValue = itemTreeNode.getParent().getValue();
        this.setPathConstraint((PathConstraintModel)itemTreeNode.getValue(), parentValue instanceof SkinModel ? (SkinModel)parentValue : null);
    }

    public void setPathConstraint(PathConstraintModel constraint, SkinModel skin) {
        this.pathConstraintModel = constraint;
        this.currentSkin = skin;
        this.label.setText(EditorGlobals.localize("Path Constraint") + ": " + constraint.name);
        if (constraint.bones.isEmpty()) {
            this.boneLabelWidget.setBone((BoneModel)null);
            this.container.setActor((Actor)null);
            this.container.padRight(4.0f);
        } else if (constraint.bones.size == 1) {
            this.boneLabelWidget.setBone(constraint.bones.first());
            this.container.setActor(this.boneLabelWidget);
            this.container.padRight(0.0f);
        } else {
            this.colorPickerButton.setBones(constraint.bones);
            this.container.setActor(this.colorPickerButton);
            this.container.padRight(-4.0f);
        }
        this.slotLabelWidget.setSlot(constraint.targetSlot);
        this.slotPathLabelWidget.setSlotModel(constraint.targetSlot);
        this.updating = true;
        this.positionModeSelectBox.setSelectedIndex(constraint.positionMode.ordinal());
        this.spacingModeSelectBox.setSelectedIndex(constraint.spacingMode.ordinal());
        this.rotateModeSelectBox.setSelectedIndex(constraint.rotateMode.ordinal());
        this.positionModeSelectBox.setDisabled(false);
        this.spacingModeSelectBox.setDisabled(false);
        this.rotateModeSelectBox.setDisabled(false);
        this.pathrotateoffsetSlider.setDisabled(false);
        this.pathrotateoffsetSlider.setValue(constraint.offsetRotation);
        this.pathrotateoffsetSlider.setDisabled(EditorGlobals.editor.animateMode);
        float sliderValue = constraint.getPosition();
        if (constraint.positionMode == PositionMode.percent) {
            sliderValue *= 100.0f;
        }
        this.rebuildPositionSlider();
        this.pathpositionSlider.setValue(sliderValue);
        sliderValue = constraint.getSpacing();
        if (constraint.spacingMode == SpacingMode.percent) {
            sliderValue *= 100.0f;
        }
        this.rebuildSpacingSlider();
        this.pathspacingSlider.setValue(sliderValue);
        this.pathrotateSlider.setValue(constraint.getRotateMix() * 100.0f);
        this.pathtranslateSlider.setValue(constraint.getTranslateMix() * 100.0f);
        this.pathpositionSlider.setDisabled(false);
        this.pathspacingSlider.setDisabled(false);
        this.pathrotateSlider.setDisabled(false);
        this.pathtranslateSlider.setDisabled(false);
        this.positionModeSelectBox.setDisabled(EditorGlobals.editor.animateMode);
        this.spacingModeSelectBox.setDisabled(EditorGlobals.editor.animateMode);
        this.rotateModeSelectBox.setDisabled(EditorGlobals.editor.animateMode);
        this.linkSlidersCheckBox.setChecked(constraint.linkSliders);
        this.linkSlidersCheckBox.setDisabled(false);
        this.updating = false;
        this.updateKeyButtons();
        this.setFocusButtonVisible(skin != null, false);
        Cell<Actor> cell = this.headerButtonsTable.getCell(this.deleteButton);
        if (cell == null) {
            cell = this.headerButtonsTable.getCell(this.skinRemoveButton);
        }
        cell.setActor((skin != null ? this.skinRemoveButton : this.deleteButton));
    }

    public void updateKeyButtons() {
        AnimationModel animation = this.pathConstraintModel.skeleton.getSelectedAnimation(true);
        boolean buttonDisabled = animation == null || !EditorGlobals.editor.animateMode || EditorGlobals.editor.isPlayingAnimation();
        this.positionKeyButton.setDisabled(buttonDisabled);
        this.spacingKeyButton.setDisabled(buttonDisabled);
        this.mixKeyButton.setDisabled(buttonDisabled);
        if (!buttonDisabled) {
            float frame = EditorGlobals.ui.dopesheet.dopesheet.timeline.currentFrame;
            int keyState = AnimationKeyStateManager.getPathPositionState(this.pathConstraintModel, frame);
            this.positionKeyButton.setStyle(EditorGlobals.ui.tooltipIconStyles[keyState - 1]);
            keyState = AnimationKeyStateManager.getPathSpacingState(this.pathConstraintModel, frame);
            this.spacingKeyButton.setStyle(EditorGlobals.ui.tooltipIconStyles[keyState - 1]);
            keyState = AnimationKeyStateManager.getPathMixState(this.pathConstraintModel, frame);
            this.mixKeyButton.setStyle(EditorGlobals.ui.tooltipIconStyles[keyState - 1]);
        }
    }
}

